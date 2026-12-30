package com.example.phonebackuppro

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a ZIP backup really holds: the contacts / calls / messages in it and the number of files per folder. */
class ZipPlan(val uri: Uri, val data: ParsedBackup?, val folders: Map<String, Int>)

private class ZipRow(
    val key: String, val title: String, val count: Int, val unit: String, val icon: ImageVector, val color: Color,
    val section: Section?, val locked: Boolean
)

/** Summary ring, a separate "select all" bar, one animated card per kind, and the restore button fixed at the bottom. */
@Composable
fun ZipRestoreDialog(
    plan: ZipPlan, isPaid: Boolean, isPro: Boolean,
    onRestore: (Set<Section>, Set<String>) -> Unit, onUpgrade: (Boolean) -> Unit, onCancel: () -> Unit
) {
    val p = pal
    val ctx = LocalContext.current
    val rows = remember(plan, isPaid, isPro) {
        val out = ArrayList<ZipRow>()
        plan.data?.let { d ->
            fun add(s: Section, title: String, n: Int, unit: String, icon: ImageVector, color: Color) {
                if (s in d.present && n > 0) out += ZipRow(s.name, title, n, unit, icon, color, s, !isPaid && s != Section.CONTACTS)
            }
            add(Section.CONTACTS, "مخاطبین", d.data.contacts.size, "مخاطب", Icons.Rounded.Contacts, Color(0xFF14B8A6))
            add(Section.CALLS, "تماس‌ها", d.data.calls.size, "تماس", Icons.Rounded.Call, Color(0xFF38BDF8))
            add(Section.SMS, "پیامک‌ها", d.data.sms.size, "پیامک", Icons.Rounded.Sms, Color(0xFF22C55E))
        }
        fun folder(dir: String, title: String, icon: ImageVector, color: Color) {
            plan.folders[dir]?.let { out += ZipRow(dir, title, it, "فایل", icon, color, null, !isPro) }
        }
        folder("Images", "تصاویر", Icons.Rounded.Image, Color(0xFFEC4899))
        folder("Videos", "ویدیوها", Icons.Rounded.Movie, Color(0xFF8B5CF6))
        folder("Music", "موسیقی", Icons.Rounded.MusicNote, Color(0xFFF59E0B))
        folder("Documents", "اسناد", Icons.Rounded.Description, Color(0xFF3B82F6))
        folder("Apps", "برنامه‌ها", Icons.Rounded.Android, Color(0xFF10B981))
        folder("Other", "فایل‌های دیگر", Icons.Rounded.Folder, Color(0xFF64748B))
        out.toList()
    }
    // what of the file's records the phone already has (same check as for the other backup files)
    val scan by produceState<ImportScan?>(null, plan) {
        value = plan.data?.let { d -> withContext(Dispatchers.IO) { runCatching { BackupEngine.scan(ctx, d.data) }.getOrNull() } }
    }
    val open = rows.filter { !it.locked }.map { it.key }.toSet()
    var picked by remember(rows) { mutableStateOf(open) }
    val all = open.isNotEmpty() && picked.containsAll(open)
    val listMax = (LocalConfiguration.current.screenHeightDp * 0.42f).dp

    AppDialog(onDismiss = onCancel) {
        Column(Modifier.padding(18.dp)) {
            Text("بازیابی از فایل پشتیبان", style = Ty.h2, color = p.text)
            plan.data?.let { if (it.createdAt > 0) Text("ساخته‌شده در ${formatDateTime(it.createdAt)}", style = Ty.small, color = p.textDim) }
            Spacer(Modifier.height(12.dp))
            if (rows.isEmpty()) Text("این فایل داده‌ای برای بازیابی ندارد.", style = Ty.small, color = p.textDim)
            else {
                // select all: its own bar, apart from the items
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.cardHigh)
                        .bounceClick { picked = if (all) emptySet() else open }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("انتخاب همه", style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
                    Text("${picked.size.fa()} از ${rows.size.fa()}", style = Ty.small, color = p.textDim)
                    Spacer(Modifier.width(10.dp))
                    Tick(all, p.g1)
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier.heightIn(max = listMax).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    scan?.let { s ->
                        val readable = s.sections.values.filter { !it.unreadable }
                        val have = readable.sumOf { it.existing }
                        val fresh = readable.sumOf { it.fresh }
                        if (readable.isNotEmpty()) SummaryRing(
                            "نتیجه‌ی بررسی گوشی",
                            listOf(RingPart("از قبل در گوشی هست", p.warn, have), RingPart("جدید (روی گوشی نیست)", p.success, fresh)),
                            fresh, "جدید"
                        )
                    }
                    rows.forEachIndexed { i, r ->
                        Reveal(i) {
                            val on = r.key in picked
                            val edge by animateColorAsState(if (on) r.color else p.stroke, tween(250), label = "edge")
                            val fill by animateColorAsState(if (on) r.color.copy(alpha = 0.10f) else p.card, tween(250), label = "fill")
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(fill)
                                    .border(1.5.dp, edge, RoundedCornerShape(20.dp))
                                    .bounceClick {
                                        if (r.locked) onUpgrade(r.section == null)
                                        else picked = if (on) picked - r.key else picked + r.key
                                    }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(r.color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                    Icon(r.icon, null, tint = r.color, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(r.title, style = Ty.bodyM, color = p.text)
                                    Text("${r.count.fa()} ${tr(r.unit)}", style = Ty.small, color = p.textDim)
                                }
                                if (r.locked) Icon(Icons.Rounded.Lock, null, tint = p.warn, modifier = Modifier.size(22.dp))
                                else Tick(on, r.color)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                GradientButton("بازیابی", {
                    val chosen = rows.filter { it.key in picked }
                    if (chosen.isNotEmpty()) onRestore(chosen.mapNotNull { it.section }.toSet(), chosen.filter { it.section == null }.map { it.key }.toSet())
                }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Restore, enabled = picked.isNotEmpty())
            }
            Spacer(Modifier.height(8.dp))
            SoftButton("بستن", onCancel, Modifier.fillMaxWidth())
        }
    }
}

/** Round check mark that pops when it is switched on. */
@Composable
private fun Tick(on: Boolean, color: Color) {
    val p = pal
    val k by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 420f), label = "tick")
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(if (on) color else Color.Transparent)
            .border(2.dp, if (on) color else p.textDim, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(17.dp).graphicsLayer { scaleX = k; scaleY = k; alpha = k.coerceIn(0f, 1f) })
    }
}
