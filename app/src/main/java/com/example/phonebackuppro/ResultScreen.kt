package com.example.phonebackuppro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Numbers of one folder of a restored ZIP (Images, Videos, ...). */
class FolderResult(val dir: String, val restored: Int, val skipped: Int, val failed: Int)

/** How many records of one kind the phone held before the restore and holds now. */
class PhoneChange(val section: Section, val before: Int, val after: Int)

/**
 * Full-screen report after a restore (or a backup): everything in one scrollable page, with the buttons fixed at the
 * bottom so they can never be cut off, however long the report is.
 */
@Composable
fun ResultScreen(
    job: JobState.Done, report: ResultReport, canShare: Boolean, onDismiss: () -> Unit,
    onShare: () -> Unit, onSmsSettings: () -> Unit
) {
    val p = pal
    if (AppLockState.locked) return
    val done = report.sections.sumOf { it.done }
    val skipped = report.sections.sumOf { it.skipped }
    val failed = report.sections.sumOf { it.failed }
    val added = done + (report.files?.restored ?: 0)
    val dup = skipped + (report.files?.skipped ?: 0)
    val bad = failed + (report.files?.failed ?: 0)
    val total = added + dup + bad

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().navigationBarsPadding()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // header
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(p.brush).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(104.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                        ResultMark(job.ok, Modifier.size(92.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(job.title, style = Ty.title, color = Color.White, textAlign = TextAlign.Center)
                    if (report.isImport) Text(
                        "${total.fa()} مورد بررسی شد", style = Ty.body, color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center
                    )
                    if (report.seconds > 0) Text(
                        "مدت کار: ${report.seconds.toInt().fa()} ثانیه", style = Ty.small, color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Reveal(1) {
                    if (report.isImport) SummaryRing(
                        "خلاصه‌ی بازیابی",
                        listOf(RingPart("اضافه شد", p.success, added), RingPart("از قبل بود", p.warn, dup), RingPart("ناموفق", p.danger, bad)),
                        total, "مورد"
                    ) else SummaryRing(
                        "خلاصه‌ی پشتیبان",
                        listOf(RingPart("مورد در خروجی", p.success, done), RingPart("نفر / مخاطب", p.info, report.sections.sumOf { it.people })),
                        done, "مورد"
                    )
                }

                if (report.changes.isNotEmpty()) Reveal(2) { ChangesCard(report.changes) }

                report.sections.forEachIndexed { i, s -> Reveal(3 + i) { SectionReportCard(report.isImport, s) } }

                report.files?.let { f -> Reveal(4) { FilesCard(f) } }

                if (!report.isImport && (report.location != null || report.fileName != null)) FileCard(report)

                if (report.footnotes.isNotEmpty() || job.lines.isNotEmpty()) Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.cardHigh).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (report.footnotes + job.lines).forEach { Text(it, style = Ty.small, color = p.text) }
                }
            }
            // fixed actions
            Column(Modifier.fillMaxWidth().background(p.card).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (job.switchSmsBack) SoftButton("بازگرداندن برنامه‌ی پیامک قبلی", onSmsSettings, Modifier.fillMaxWidth(), tint = p.warn)
                if (job.shareUri != null) SoftButton("اشتراک‌گذاری فایل", onShare, Modifier.fillMaxWidth(), icon = Icons.Rounded.Share, locked = !canShare)
                GradientButton("باشه", onDismiss, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ChangesCard(changes: List<PhoneChange>) {
    val p = pal
    AppCard(Modifier.fillMaxWidth(), corner = 22.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("روی گوشی چه تغییری کرد", style = Ty.bodyM, color = p.text)
            changes.forEach { c ->
                val diff = c.after - c.before
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(c.section.icon(), c.section.tint(), 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.section.title, style = Ty.bodyM, color = p.text)
                        Text("قبل: ${c.before.fa()} • بعد: ${c.after.fa()}", style = Ty.small, color = p.textDim)
                    }
                    val tint = if (diff > 0) p.success else p.textDim
                    Text(
                        if (diff > 0) "+${diff.fa()}" else if (diff < 0) "−${(-diff).fa()}" else "بدون تغییر",
                        style = Ty.smallM, color = tint,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/** Added / already there / failed as one bar that grows in. */
@Composable
fun ResultBar(added: Int, existing: Int, failed: Int) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val grow = remember { Animatable(if (anim) 0f else 1f) }
    LaunchedEffect(added, existing, failed) { grow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val total = (added + existing + failed).coerceAtLeast(1)
    Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(p.cardHigh)) {
        Row(Modifier.fillMaxWidth(grow.value).fillMaxHeight()) {
            if (added > 0) Box(Modifier.weight(added.toFloat() / total).fillMaxHeight().background(p.success))
            if (existing > 0) Box(Modifier.weight(existing.toFloat() / total).fillMaxHeight().background(p.warn))
            if (failed > 0) Box(Modifier.weight(failed.toFloat() / total).fillMaxHeight().background(p.danger))
        }
    }
}

private fun folderLook(dir: String): Triple<String, ImageVector, Color> = when (dir) {
    "Images" -> Triple("تصاویر", Icons.Rounded.Image, Color(0xFFEC4899))
    "Videos" -> Triple("ویدیوها", Icons.Rounded.Movie, Color(0xFF8B5CF6))
    "Music" -> Triple("موسیقی", Icons.Rounded.MusicNote, Color(0xFFF59E0B))
    "Documents" -> Triple("اسناد", Icons.Rounded.Description, Color(0xFF3B82F6))
    "Apps" -> Triple("برنامه‌ها", Icons.Rounded.Android, Color(0xFF10B981))
    else -> Triple("فایل‌های دیگر", Icons.Rounded.Folder, Color(0xFF64748B))
}

@Composable
private fun FilesCard(f: FileResult) {
    val p = pal
    var showFailed by remember { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth(), corner = 22.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("فایل‌ها", style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
                if (f.bytes > 0) Text("حجم بازیابی‌شده: ${formatSize(f.bytes)}", style = Ty.small, color = p.textDim)
            }
            f.folders.forEach { d ->
                val (title, icon, color) = folderLook(d.dir)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(icon, color, 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = Ty.bodyM, color = p.text)
                            Text("اضافه شد: ${d.restored.fa()} • از قبل بود: ${d.skipped.fa()} • ناموفق: ${d.failed.fa()}", style = Ty.small, color = p.textDim)
                        }
                    }
                    ResultBar(d.restored, d.skipped, d.failed)
                }
            }
            if (f.note.isNotEmpty()) Text(f.note, style = Ty.small, color = p.warn)
            if (f.folders.any { it.dir == "Apps" }) Text("برنامه‌ها را از صفحه‌ی «ورود فایل پشتیبان» نصب کنید.", style = Ty.small, color = p.textDim)
            if (f.failedNames.isNotEmpty()) {
                SoftButton("فایل‌های ناموفق (${f.failedNames.size.fa()})", { showFailed = !showFailed }, Modifier.fillMaxWidth(), compact = true)
                AnimatedVisibility(showFailed) {
                    Column { f.failedNames.take(100).forEach { UserText(it, style = Ty.small, color = p.danger, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                }
            }
        }
    }
}
