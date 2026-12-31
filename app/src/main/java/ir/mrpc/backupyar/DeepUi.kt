package ir.mrpc.backupyar

import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Inventory2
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
            Text(shown.fa(), style = Ty.bodyM, color = if (on) p.text else p.textDim)
            Text(cat.title, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = p.textDim, maxLines = 1)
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
    onRetry: () -> Unit = {},
    onUpgrade: (() -> Unit)? = null
) {
    val p = pal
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
                DeepHint()
                if (st.limited) {
                    // no access: NO radar and NO percentage ring — only a clear permission card
                    Spacer(Modifier.height(18.dp))
                    GlowIcon(Icons.Rounded.Lock, p.warn, Color(0xFFFBBF24), 96.dp)
                    Spacer(Modifier.height(16.dp))
                    Text("برای جستجوی عمیق دسترسی لازم است", style = Ty.h2, color = p.text, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.warn.copy(alpha = 0.12f)).border(1.dp, p.warn.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "برای دیدن همه‌ی پوشه‌ها (مخفی‌ها، تلگرام، ایتا و…) اندروید باید «دسترسی به همه‌ی فایل‌ها» را به برنامه بدهد. این دسترسی فقط برای پیدا کردن فایل‌ها روی همین گوشی است و چیزی جایی ارسال نمی‌شود.",
                            style = Ty.small, color = p.text, textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("بعد از دادن دسترسی و برگشتن به برنامه، جستجو خودکار شروع می‌شود.", style = Ty.smallM, color = p.warn, textAlign = TextAlign.Center)
                        if (onAllFiles != null) {
                            Spacer(Modifier.height(10.dp))
                            GradientButton("اجازه‌ی دسترسی به همه‌ی فایل‌ها", onAllFiles, Modifier.fillMaxWidth())
                        }
                    }
                } else {
                ScanOrb(st, Modifier.size(250.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        st.running -> "در حال جستجو…"
                        st.cancel -> "متوقف شد؛ ${st.count.fa()} فایل پیدا شد"
                        else -> "تمام شد؛ ${st.count.fa()} فایل پیدا شد"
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
                        if (st.newItems.isEmpty()) "فایل جدیدی پیدا نشد؛ همه‌ی چیزهایی که بود از قبل در فهرست‌ها بود."
                        else "${st.newItems.size.fa()} فایل جدید پیدا شد",
                        style = Ty.bodyM, color = if (st.newItems.isEmpty()) p.textDim else p.success, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    // only a few rows at a time: composing hundreds of rows at once froze weak phones
                    val shownN = remember { mutableStateOf(30) }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        st.newItems.take(shownN.value).forEach { it ->
                            androidx.compose.runtime.key(it.id) { NewFoundRow(it) }
                        }
                        if (st.newItems.size > shownN.value) SoftButton(
                            "نمایش ${minOf(30, st.newItems.size - shownN.value).fa()} فایل بیشتر (${(st.newItems.size - shownN.value).fa()} باقی‌مانده)",
                            { shownN.value += 30 }, Modifier.fillMaxWidth(), compact = true
                        )
                    }
                    if (st.locked > 0 && onUpgrade != null) {
                        Spacer(Modifier.height(10.dp))
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.brush).bounceClick(onClick = onUpgrade).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.height(6.dp))
                            Text("${st.locked.fa()} فایل دیگر هم پیدا شد!", style = Ty.h2, color = Color.White, textAlign = TextAlign.Center)
                            Text("در نسخه‌ی رایگان فقط چند فایل اول نمایش داده می‌شود. با پریمیوم همه‌ی فایل‌های پنهان، تلگرام و ایتا را ببینید و انتخاب کنید.", style = Ty.small, color = Color.White.copy(alpha = 0.92f), textAlign = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                            Text("باز کردن همه‌ی فایل‌ها", style = Ty.bodyM, color = p.g1, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 22.dp, vertical = 9.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            if (st.running) SoftButton("توقف", onCancel, Modifier.fillMaxWidth())
            else if (st.limited) SoftButton("فعلاً نه", onClose, Modifier.fillMaxWidth())
            else GradientButton("نمایش نتایج", onClose, Modifier.fillMaxWidth())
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
        started = true; showing = true
        val items = withContext(Dispatchers.IO) {
            Library.walk(ctx, state) { f, _ ->
                val ext = f.name.substringAfterLast('.', "").lowercase()
                if (ext != "json" && ext != "vcf" && ext != "pbpenc" && ext != "zip") return@walk null
                if (ext != "zip" && f.length() > 400L * 1024 * 1024) return@walk null
                val h = try { f.inputStream().use { s -> val b = ByteArray(4096); val k = s.read(b); if (k <= 0) ByteArray(0) else b.copyOf(k) } } catch (_: Exception) { ByteArray(0) }
                if (h.isEmpty()) return@walk null
                val text = String(h, Charsets.UTF_8)
                val kind: String? = when {
                    ext == "zip" -> if (text.startsWith("PK") && text.contains("_restore/")) "zip" else null
                    BackupCrypto.isEncrypted(h) -> "data*"
                    ext == "vcf" && text.trimStart('﻿', ' ', '\n', '\r', '\t').startsWith("BEGIN:VCARD", true) -> "data"
                    ext == "json" && text.contains("BackupYarFiles") -> "files"
                    ext == "json" && text.contains(Codec.FORMAT) -> "data"
                    else -> null
                }
                if (kind == null) null else PickItem(f.absolutePath, f.name, f.length(), f.lastModified(), PCat.FILES, kind, f.absolutePath, f, null)
            }
        }
        // one entry per path (the walk already guarantees it) — newest first
        hits = items.distinctBy { it.id }.sortedByDescending { it.date }.map {
            BackupHit(it.path, it.name, it.size, it.date, it.folder.removeSuffix("*"), it.folder.endsWith("*"))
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
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            HeroHeader("ورود فایل پشتیبان", "بعد از ریست فکتوری", onBack) {
                TourHelp("restore", { listOf(
                    TourStep(null, "جستجوی خودکار پشتیبان", "برنامه همه‌ی پوشه‌های گوشی را می‌گردد و فایل‌های پشتیبان را پیدا می‌کند."),
                    TourStep(null, "انتخاب و بازیابی", "روی فایل پیدا‌شده بزنید و بازیابی را شروع کنید؛ اگر فایل جای دیگری است، آن را دستی انتخاب کنید.")
                ) })
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                DeepHint()
                // hero: a radar pulsing around the search icon
                Reveal(0) { RestoreHero(rs.started) { scope.launch { rs.run(ctx) } } }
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
                            Icon(chevronForward(), null, tint = p.textDim, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                ReadyAppsCard()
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
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rs.hits.forEachIndexed { i, h ->
                                Reveal(i.coerceAtMost(8)) {
                                    BackupCard(h, newest = i == 0) { if (h.kind == "files") onRestoreFiles(h) else onOpenData(h) }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        if (rs.showing) DeepSearchOverlay(
            rs.state, "جستجوی عمیق فایل پشتیبان", "همه‌ی پوشه‌ها بررسی می‌شود و فقط فایل‌های پشتیبان‌یار نگه داشته می‌شود",
            onCancel = { rs.state.cancel = true }, onClose = { rs.showing = false }, onAllFiles = onAllFiles,
            onRetry = { scope.launch { rs.run(ctx) } }
        )
    }
}

@Composable
private fun RestoreHero(started: Boolean, onSearch: () -> Unit) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val pulse = rememberLoop(2400, enabled = anim)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(p.brush).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val k = if (anim) pulse.value else 0.5f
                for (i in 0 until 3) {
                    val t = (k + i / 3f) % 1f
                    drawCircle(Color.White.copy(alpha = 0.30f * (1f - t)), radius = size.minDimension / 2f * (0.45f + 0.55f * t))
                }
            }
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Search, null, tint = p.g1, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("پشتیبان را خودکار پیدا کنید", style = Ty.h2.copy(fontSize = 19.sp), color = Color.White, textAlign = TextAlign.Center)
        Text("جستجوی عمیق همه‌ی پوشه‌های گوشی را می‌گردد؛ حتی اگر نام فایل عوض شده باشد.", style = Ty.small, color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).bounceClick(onClick = onSearch).padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (started) "جستجوی دوباره" else "شروع جستجوی عمیق", style = Ty.bodyM.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = p.g1)
        }
    }
}

/** One found backup: a coloured tile for its kind, the date first (that is how people choose), then the details. */
@Composable
private fun BackupCard(h: BackupHit, newest: Boolean, onClick: () -> Unit) {
    val p = pal
    val (color, kind, icon) = when (h.kind) {
        "zip" -> Triple(Color(0xFF8B5CF6), "پشتیبان کامل (ZIP)", Icons.Rounded.Inventory2)
        "files" -> Triple(Color(0xFF14B8A6), "پشتیبان فایل‌ها", Icons.Rounded.Folder)
        else -> Triple(Color(0xFF3B82F6), "مخاطبین / تماس / پیامک", Icons.Rounded.Contacts)
    }
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(p.card)
            .border(if (newest) 1.5.dp else 1.dp, if (newest) color else p.stroke, shape)
            .bounceClick(onClick = onClick)
    ) {
        Row(Modifier.fillMaxWidth().background(color.copy(alpha = 0.10f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(color), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(formatDateTime(h.date), style = Ty.bodyM, color = p.text)
                Text(kind, style = Ty.small, color = color)
            }
            if (newest) MiniTag("جدیدترین", color)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(h.name, style = Ty.small, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(h.path, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            if (h.encrypted) { MiniTag("رمزدار", p.warn); Spacer(Modifier.width(6.dp)) }
            MiniTag(formatSize(h.size), p.textDim)
            Icon(chevronForward(), null, tint = p.textDim, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun MiniTag(text: String, color: Color) {
    Text(
        text, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = color, maxLines = 1, softWrap = false,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.13f)).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}


/**
 * "What is deep search?": a small card that slides in the first time deep search is opened, stays a few seconds and fades out.
 * It is shown ONE time only (never again, on any screen).
 */
@Composable
internal fun DeepHint() {
    val p = pal
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("hints", android.content.Context.MODE_PRIVATE) }
    val show = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!prefs.getBoolean("deepHint", false)) {
            kotlinx.coroutines.delay(450)
            show.value = true
            prefs.edit().putBoolean("deepHint", true).apply()   // marked at once: even if the app is closed now it will not repeat
            kotlinx.coroutines.delay(9000)
            show.value = false
        }
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = show.value,
        enter = androidx.compose.animation.fadeIn(tween(420)) + androidx.compose.animation.scaleIn(tween(420), initialScale = 0.86f) + androidx.compose.animation.expandVertically(tween(420)),
        exit = androidx.compose.animation.fadeOut(tween(1100)) + androidx.compose.animation.shrinkVertically(tween(1100))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(22.dp)).background(p.g1.copy(alpha = 0.13f))
                .border(1.dp, p.g1.copy(alpha = 0.55f), RoundedCornerShape(22.dp)).padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(p.brush), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("جستجوی عمیق چیست؟", style = Ty.bodyM, color = p.text)
                Text(
                    "برنامه همه‌ی پوشه‌های گوشی را یکی‌یکی می‌گردد؛ حتی پوشه‌های مخفی، فایل‌های تلگرام و ایتا و فایل‌هایی که پسوندشان پاک شده. چند دقیقه طول می‌کشد و هیچ فایلی جایی ارسال نمی‌شود.",
                    style = Ty.small, color = p.textDim
                )
            }
        }
    }
}
