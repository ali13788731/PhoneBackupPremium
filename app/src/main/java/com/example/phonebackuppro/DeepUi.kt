package com.example.phonebackuppro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material.icons.rounded.LocationOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.drawscope.rotate as rotateDraw
import java.io.File

/** Radar: expanding rings + a rotating sweep while searching, with the progress ring and percentage in the middle. */
@Composable
private fun ScanOrb(st: DeepState, modifier: Modifier = Modifier) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val inf = rememberInfiniteTransition(label = "orb")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "orbT")
    val sweep by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "orbSweep")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2
            val c = Offset(size.width / 2, size.height / 2)
            for (k in 1..3) drawCircle(p.g1.copy(alpha = 0.10f), radius = maxR * k / 3f, center = c, style = Stroke(2f))
            if (st.running && anim) {
                for (i in 0..2) {
                    val f = (t + i / 3f) % 1f
                    drawCircle(p.g1.copy(alpha = (1f - f) * 0.45f), radius = maxR * (0.55f + 0.45f * f), center = c, style = Stroke(3f))
                }
                rotateDraw(sweep, c) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Color.Transparent, p.g1.copy(alpha = 0.45f)), c),
                        startAngle = -80f, sweepAngle = 80f, useCenter = true,
                        topLeft = Offset(c.x - maxR, c.y - maxR), size = androidx.compose.ui.geometry.Size(maxR * 2, maxR * 2)
                    )
                }
            }
        }
        RingProgress(if (st.done) 1f else st.progress, Modifier.size(176.dp)) {
            if (st.done && !st.limited) ResultMark(true, Modifier.size(70.dp))
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${(st.progress * 100).toInt().fa()}٪", style = Ty.big, color = p.text)
                Text("${st.count.fa()} فایل", style = Ty.small, color = p.textDim)
            }
        }
    }
}

@Composable
private fun CatCountTile(cat: PCat, count: Int, modifier: Modifier = Modifier) {
    val p = pal
    val language = LocalLanguage.current
    val shown by animateIntAsState(count, tween(380), label = "catCount")
    val c = catColor(cat)
    val on = count > 0
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(if (on) c.copy(alpha = 0.14f) else p.card)
            .border(1.dp, if (on) c.copy(alpha = 0.5f) else p.stroke, RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(catIcon(cat), null, tint = if (on) c else p.textDim.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(language.number(shown), style = Ty.bodyM, color = if (on) p.text else p.textDim)
            Text(language.text(cat.title, cat.name.lowercase().replaceFirstChar { it.uppercase() }), style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = p.textDim, maxLines = 1)
        }
    }
}

/** One found file: coloured type icon, its name, and its folder. Slides in when found. */
@Composable
private fun FoundRow(l: FoundLine) {
    val p = pal
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(320)) }
    val ext = l.name.substringAfterLast('.', "").lowercase()
    val c = extColor(ext, p.g1)
    Row(
        Modifier.fillMaxWidth().graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 18f }
            .clip(RoundedCornerShape(14.dp)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(extIcon(ext), null, tint = c, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(l.name, style = Ty.smallM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(l.dir, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A newly found file: icon, name, size and its FULL address (steps, left to right). */
@Composable
private fun NewFoundRow(item: PickItem) {
    val p = pal
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(260)) }
    val c = extColor(item.ext, catColor(item.cat))
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 14f }
            .clip(RoundedCornerShape(14.dp)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(14.dp)).padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(extIcon(item.ext), null, tint = c, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = Ty.smallM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.cat.title + " • " + formatSize(item.size), style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = p.textDim)
            }
        }
        Spacer(Modifier.height(6.dp))
        PathCrumbs(item.path, c)
    }
}

/**
 * Full-screen animated deep search: a radar with a progress ring, live counters per file kind, the folder being
 * searched and a feed of the files found. A file reached by two routes is listed once (by its path).
 */
@Composable
fun DeepSearchOverlay(
    st: DeepState,
    title: String,
    hint: String,
    onCancel: () -> Unit,
    onClose: () -> Unit,
    onAllFiles: (() -> Unit)? = null,
    onRetry: () -> Unit = {}
) {
    val p = pal
    val language = LocalLanguage.current
    // the person comes back from the system settings with the access granted: the search starts at that moment
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (st.limited && !st.running && FileScanner.hasAllFiles()) onRetry()
    }
    Box(
        Modifier.fillMaxSize().background(p.bg)
            .drawBehind {
                drawCircle(Brush.radialGradient(listOf(p.g1.copy(alpha = 0.22f), Color.Transparent), Offset(size.width / 2, size.height * 0.2f), size.width), radius = size.width, center = Offset(size.width / 2, size.height * 0.2f))
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = Ty.title, color = p.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(2.dp))
                Text(hint, style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                if (st.limited) {
                    // no access: NO radar and NO percentage ring — only a clear permission card
                    Spacer(Modifier.height(18.dp))
                    GlowIcon(Icons.Rounded.Lock, p.warn, Color(0xFFFBBF24), 96.dp)
                    Spacer(Modifier.height(16.dp))
                    Text(language.text("برای جستجوی عمیق دسترسی لازم است", "Deep search needs file access"), style = Ty.h2, color = p.text, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.warn.copy(alpha = 0.12f)).border(1.dp, p.warn.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            language.text("اندروید برای جستجوی پوشه‌های بیشتر به «دسترسی به همهٔ فایل‌ها» نیاز دارد. این جستجو چیزی را ارسال نمی‌کند.",
                                "Android requires all files access to scan more folders. The scan does not send anything off this phone."),
                            style = Ty.small, color = p.text, textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(language.text("با دادن دسترسی و بازگشت به برنامه، جستجو شروع می‌شود.", "After granting access, return here to start the scan."), style = Ty.smallM, color = p.warn, textAlign = TextAlign.Center)
                        if (onAllFiles != null) {
                            Spacer(Modifier.height(10.dp))
                            GradientButton(language.text("باز کردن تنظیمات فایل‌ها", "Open file access settings"), onAllFiles, Modifier.fillMaxWidth(), icon = Icons.Rounded.Folder)
                        }
                    }
                } else {
                ScanOrb(st, Modifier.size(250.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        st.running -> language.text("در حال جستجو…", "Scanning…")
                        st.cancel -> language.text("متوقف شد؛ ${st.count.fa()} فایل پیدا شد", "Stopped · ${st.count} files found")
                        else -> language.text("تمام شد؛ ${st.count.fa()} فایل پیدا شد", "Finished · ${st.count} files found")
                    },
                    style = Ty.h2, color = p.text
                )
                }
                if (st.running && st.currentDir.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Folder, null, tint = p.g1, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(st.currentDir, style = Ty.small, color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(12.dp))
                // all six kinds for the whole phone, only the one kind for a single section
                if (!st.limited) (if (st.scope == null) PCat.values().toList() else listOf(st.scope!!)).chunked(3).forEach { rowKinds ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowKinds.forEach { k -> CatCountTile(k, st.cats[k] ?: 0, Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (st.running) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    st.lines.forEach { l -> androidx.compose.runtime.key(l.dir + "/" + l.name) { FoundRow(l) } }
                }
                // finished: every NEW file with its complete address
                if (st.done && !st.limited) {
                    Text(
                        if (st.newItems.isEmpty()) language.text("فایل جدیدی پیدا نشد.", "No new files found.")
                        else language.text("${st.newItems.size.fa()} فایل جدید پیدا شد", "${st.newItems.size} new files found"),
                        style = Ty.bodyM, color = if (st.newItems.isEmpty()) p.textDim else p.success, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        st.newItems.take(18).forEach { it ->
                            androidx.compose.runtime.key(it.id) { NewFoundRow(it) }
                        }
                        if (st.newItems.size > 18) Text(language.text("و ${(st.newItems.size - 18).fa()} فایل دیگر در فهرست دسته‌ها", "${st.newItems.size - 18} more in the category lists"), style = Ty.small, color = p.textDim)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            if (st.running) SoftButton(language.text("توقف جستجو", "Stop scan"), onCancel, Modifier.fillMaxWidth())
            else if (st.limited) SoftButton(language.text("فعلاً نه", "Not now"), onClose, Modifier.fillMaxWidth())
            else GradientButton(language.text("نمایش نتایج", "View results"), onClose, Modifier.fillMaxWidth(), icon = Icons.Rounded.Search)
        }
    }
}

// =================================================================================== backup file finder

/** A backup file found on the phone. [kind]: "data" (contacts / calls / SMS file), "files" (a file-backup folder). */
class BackupHit(val path: String, val name: String, val size: Long, val date: Long, val kind: String, val encrypted: Boolean)

/** Result list + the search itself for "I factory-reset this phone, find my backup". */
class RestoreSearch {
    val state = DeepState()
    var hits by mutableStateOf<List<BackupHit>>(emptyList())
    var started by mutableStateOf(false)
    var showing by mutableStateOf(false)

    suspend fun run(ctx: android.content.Context) {
        if (state.running) return
        started = true; showing = true
        state.reset()
        try {
        hits = withContext(Dispatchers.IO) {
            val items = Library.walk(ctx, state, sniffUnknown = false) { f, _ ->
                val ext = f.name.substringAfterLast('.', "").lowercase()
                if (ext != "json" && ext != "vcf" && ext != "pbpenc") return@walk null
                if (f.length() > 400L * 1024 * 1024) return@walk null
                val h = try { f.inputStream().use { s -> val b = ByteArray(4096); val k = s.read(b); if (k <= 0) ByteArray(0) else b.copyOf(k) } } catch (_: Exception) { ByteArray(0) }
                if (h.isEmpty()) return@walk null
                val text = String(h, Charsets.UTF_8)
                val kind: String? = when {
                    BackupCrypto.isEncrypted(h) -> "data*"
                    ext == "vcf" && text.trimStart('﻿', ' ', '\n', '\r', '\t').startsWith("BEGIN:VCARD", true) -> "data"
                    ext == "json" && text.contains("PhoneBackupFiles") -> "files"
                    ext == "json" && text.contains(Codec.FORMAT) -> "data"
                    else -> null
                }
                if (kind == null) null else PickItem(f.absolutePath, f.name, f.length(), f.lastModified(), PCat.FILES, kind, f.absolutePath, f, null)
            }
            if (state.cancel) emptyList() else items.distinctBy { it.id }.sortedByDescending { it.date }.map {
                BackupHit(it.path, it.name, it.size, it.date, it.folder.removeSuffix("*"), it.folder.endsWith("*"))
            }
        }
        } finally {
            state.running = false
            state.done = !state.cancel && !state.limited
        }
    }
}

@Composable
fun RestoreSearchScreen(
    rs: RestoreSearch,
    onBack: () -> Unit,
    onOpenData: (BackupHit) -> Unit,
    onRestoreFiles: (BackupHit) -> Unit,
    onPickManual: () -> Unit,
    onAllFiles: () -> Unit
) {
    val p = pal
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var visibleResults by remember(rs.hits) { androidx.compose.runtime.mutableIntStateOf(40) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            HeroHeader("ورود فایل پشتیبان", "بعد از ریست فکتوری", onBack)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                // hero
                Reveal(0) {
                    val shape = RoundedCornerShape(30.dp)
                    Column(Modifier.fillMaxWidth().clip(shape).background(p.brush).padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(60.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("پشتیبان را خودکار پیدا کنید", style = Ty.h2.copy(fontSize = 18.sp), color = Color.White)
                                Text("جستجوی عمیق همه‌ی پوشه‌های گوشی را می‌گردد؛ حتی اگر نام فایل عوض شده باشد.", style = Ty.small, color = Color.White.copy(alpha = 0.9f))
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).bounceClick { scope.launch { rs.run(ctx) } }.padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = p.g1, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (rs.started) "جستجوی دوباره" else "شروع جستجوی عمیق", style = Ty.bodyM.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = p.g1)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Reveal(1) {
                    AppCard(Modifier.fillMaxWidth(), onClick = onPickManual) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            GlowIcon(Icons.Rounded.Storage, Color(0xFF64748B), Color(0xFF94A3B8), 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("انتخاب دستی فایل", style = Ty.bodyM, color = p.text)
                                Text("فایل را از ایمیل یا پیام‌رسان گرفته‌اید؟ خودتان انتخابش کنید.", style = Ty.small, color = p.textDim)
                            }
                            Icon(Icons.Rounded.ChevronLeft, null, tint = p.textDim, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (rs.started && !rs.state.running) {
                    if (rs.hits.isEmpty()) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            GlowIcon(Icons.Rounded.Folder, Color(0xFFF59E0B), Color(0xFFFBBF24), 72.dp)
                            Spacer(Modifier.height(12.dp))
                            Text("فایل پشتیبانی پیدا نشد", style = Ty.h2, color = p.text)
                            Text("فایل را به گوشی منتقل کنید یا «انتخاب دستی فایل» را بزنید.", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                        }
                    } else {
                        Text("${rs.hits.size.fa()} پشتیبان پیدا شد", style = Ty.h2, color = p.text)
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rs.hits.take(visibleResults).forEach { h ->
                                val files = h.kind == "files"
                                val c = if (files) Color(0xFF14B8A6) else Color(0xFF3B82F6)
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(20.dp))
                                        .bounceClick { if (files) onRestoreFiles(h) else onOpenData(h) }.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GlowIcon(if (files) Icons.Rounded.Folder else Icons.Rounded.Description, c, c.copy(alpha = 0.65f), 46.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(h.name, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(h.path, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MiniTag(if (files) "پشتیبان فایل‌ها" else "مخاطبین / تماس / پیامک", c)
                                            if (h.encrypted) MiniTag("رمزدار", p.warn)
                                            MiniTag(formatSize(h.size), p.textDim)
                                            MiniTag(formatDate(h.date), p.textDim)
                                        }
                                    }
                                    Icon(Icons.Rounded.ChevronLeft, null, tint = p.textDim, modifier = Modifier.size(22.dp))
                                }
                            }
                            if (rs.hits.size > visibleResults) SoftButton("نمایش موارد بیشتر", { visibleResults += 40 }, Modifier.fillMaxWidth())
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        if (rs.showing) DeepSearchOverlay(
            rs.state, "جستجوی عمیق فایل پشتیبان", "همه‌ی پوشه‌ها بررسی می‌شود و فقط فایل‌های Phone Backup نگه داشته می‌شود",
            onCancel = { rs.state.cancel = true }, onClose = { rs.showing = false }, onAllFiles = onAllFiles,
            onRetry = { scope.launch { rs.run(ctx) } }
        )
    }
}

@Composable
private fun MiniTag(text: String, color: Color) {
    Text(
        text, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = color, maxLines = 1, softWrap = false,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.13f)).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}
