package com.example.phonebackuppro

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** What a ZIP backup really holds: the contacts / calls / messages in it and the number of files per folder. */
class ZipPlan(val uri: Uri, val data: ParsedBackup?, val folders: Map<String, Int>)

private class ZipRow(val key: String, val title: String, val count: Int, val section: Section?, val locked: Boolean)

private val folderTitles = linkedMapOf(
    "Images" to "تصاویر", "Videos" to "ویدیوها", "Music" to "موسیقی", "Documents" to "اسناد", "Apps" to "برنامه‌ها", "Other" to "فایل‌های دیگر"
)

/** One checklist, everything ticked: the person removes what they do not want and presses restore. */
@Composable
fun ZipRestoreDialog(
    plan: ZipPlan, isPaid: Boolean, isPro: Boolean,
    onRestore: (Set<Section>, Set<String>) -> Unit, onUpgrade: (Boolean) -> Unit, onCancel: () -> Unit
) {
    val p = pal
    val rows = remember(plan, isPaid, isPro) {
        val out = ArrayList<ZipRow>()
        plan.data?.let { d ->
            fun add(s: Section, title: String, n: Int) {
                if (s in d.present && n > 0) out += ZipRow(s.name, title, n, s, !isPaid && s != Section.CONTACTS)
            }
            add(Section.CONTACTS, "مخاطبین", d.data.contacts.size)
            add(Section.CALLS, "تاریخچه‌ی تماس‌ها", d.data.calls.size)
            add(Section.SMS, "پیامک‌ها", d.data.sms.size)
        }
        folderTitles.forEach { (dir, title) -> plan.folders[dir]?.let { out += ZipRow(dir, title, it, null, !isPro) } }
        out.toList()
    }
    val open = rows.filter { !it.locked }.map { it.key }.toSet()
    var picked by remember(rows) { mutableStateOf(open) }
    val all = open.isNotEmpty() && picked.containsAll(open)

    @Composable
    fun line(title: String, note: String, checked: Boolean, locked: Boolean, onClick: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().bounceClick(onClick = onClick).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FancyCheck(checked, onClick, locked = locked)
            Text(title, style = Ty.bodyM, color = if (locked) p.textDim else p.text, modifier = Modifier.weight(1f))
            Text(note, style = Ty.small, color = p.textDim)
        }
    }

    AppDialog(onDismiss = onCancel) {
        Column(Modifier.padding(20.dp)) {
            Text("موارد بازیابی", style = Ty.h2, color = p.text)
            Spacer(Modifier.height(8.dp))
            if (rows.isEmpty()) Text("این فایل داده‌ای برای بازیابی ندارد.", style = Ty.small, color = p.textDim)
            else line("انتخاب همه", "", all, false) { picked = if (all) emptySet() else open }
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                rows.forEach { r ->
                    line(r.title, r.count.fa(), r.key in picked, r.locked) {
                        if (r.locked) onUpgrade(r.section == null)
                        else picked = if (r.key in picked) picked - r.key else picked + r.key
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            GradientButton("بازیابی", {
                val chosen = rows.filter { it.key in picked }
                if (chosen.isNotEmpty()) onRestore(chosen.mapNotNull { it.section }.toSet(), chosen.filter { it.section == null }.map { it.key }.toSet())
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            SoftButton("بستن", onCancel, Modifier.fillMaxWidth())
        }
    }
}
