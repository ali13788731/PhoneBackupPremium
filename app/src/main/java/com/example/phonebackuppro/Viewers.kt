package com.example.phonebackuppro

import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.unit.sp
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private fun uriOf(ctx: Context, it: PickItem): Uri? =
    it.uri ?: it.file?.let { f -> runCatching { FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f) }.getOrNull() }

private fun mimeOf(it: PickItem): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.ext) ?: "*/*"

private fun openWith(ctx: Context, it: PickItem) {
    val uri = uriOf(ctx, it) ?: return
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeOf(it))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(Intent.createChooser(i, tr("باز کردن با…")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private val ViewerBg = Color(0xFF05090B)

/**
 * Full-screen viewer. Photos, videos and songs are a PAGER: swipe with a finger to go to the next / previous file
 * (like turning pages). Photos zoom with two fingers or a double tap; only the page you are on plays.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemViewerDialog(
    items: List<PickItem>,
    startIndex: Int,
    isSelected: (PickItem) -> Boolean,
    onToggle: (PickItem) -> Unit,
    onClose: () -> Unit
) {
    if (items.isEmpty()) { onClose(); return }
    val p = pal
    val ctx = LocalContext.current
    val phase = rememberShimmerPhase()
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, items.lastIndex)) { items.size }
    var zoomed by remember { mutableStateOf(false) }
    var chrome by remember { mutableStateOf(true) }
    val item = items[pager.currentPage.coerceIn(0, items.lastIndex)]
    val on = isSelected(item)
    val chromeAlpha by animateFloatAsState(if (chrome) 1f else 0f, tween(200), label = "chrome")

    if (AppLockState.locked) return
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalShimmerPhase provides phase) {
            Box(Modifier.fillMaxSize().background(ViewerBg)) {
                HorizontalPager(
                    state = pager, modifier = Modifier.fillMaxSize(), userScrollEnabled = !zoomed,
                    beyondViewportPageCount = 1, pageSpacing = 12.dp, key = { items[it].id }
                ) { page ->
                    val it = items[page]
                    val settled = pager.settledPage == page
                    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { chrome = !chrome }, contentAlignment = Alignment.Center) {
                        when (it.cat) {
                            PCat.PHOTOS -> PhotoPage(it, onZoom = { z -> if (settled) zoomed = z })
                            PCat.VIDEOS -> if (settled) VideoPage(it) else StillPage(it, true)
                            PCat.MUSIC -> AudioPage(it, active = settled)
                            else -> InfoPage(it)
                        }
                    }
                }

                // top bar
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().graphicsLayer { alpha = chromeAlpha }
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundIconButton(Icons.Rounded.Close, onClose, 42.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        UserText(item.name, style = Ty.bodyM, color = Color.White, maxLines = 1)
                        Text("${formatSize(item.size)} • ${formatDate(item.date)}", style = Ty.small, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                    }
                    if (items.size > 1) Text(
                        "${(pager.currentPage + 1).fa()} از ${items.size.fa()}", style = Ty.smallM, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                // bottom bar
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer { alpha = chromeAlpha }
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                        .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (items.size > 1) Text(
                        "برای دیدن بعدی انگشت را بکشید", style = Ty.small, color = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(50.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).bounceClick { openWith(ctx, item) },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.OpenInNew, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                        Row(
                            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp))
                                .background(if (on) Brush.linearGradient(listOf(p.success, p.success)) else p.brush)
                                .bounceClick { onToggle(item) },
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (on) "انتخاب شد • لمس برای حذف" else "افزودن به انتخاب‌ها", style = Ty.bodyM, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailLine(label: String, value: String) {
    val p = pal
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = Ty.small, color = p.textDim, modifier = Modifier.width(64.dp))
        Text(value, style = Ty.smallM, color = p.text, modifier = Modifier.weight(1f))
    }
}

/** The small picture that is already in memory (from the grid), shown at once while the big one loads. */
@Composable
private fun StillPage(item: PickItem, playBadge: Boolean = false) {
    val low = remember(item.id) { ThumbCache.peekAny(item)?.asImageBitmap() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val b = low
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else Box(Modifier.size(180.dp).skeleton(LocalShimmerPhase.current, 24.dp))
        if (playBadge) Box(
            Modifier.size(72.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(42.dp)) }
    }
}

@Composable
private fun PhotoPage(item: PickItem, onZoom: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val low = remember(item.id) { ThumbCache.peekAny(item)?.asImageBitmap() }
    var failed by remember(item.id) { mutableStateOf(false) }
    val full by produceState<ImageBitmap?>(null, item.id) {
        val b = withContext(Dispatchers.IO) { ThumbCache.load(ctx, item, 1600)?.asImageBitmap() }
        if (b == null) failed = true else value = b
    }
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    val fade by animateFloatAsState(if (full != null) 1f else 0f, tween(260), label = "photoFade")

    Box(
        Modifier.fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1.05f) { scale = 1f; offset = Offset.Zero; onZoom(false) } else { scale = 2.6f; onZoom(true) }
                })
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1.02f) {
                            val z = event.calculateZoom()
                            val pan = event.calculatePan()
                            scale = (scale * z).coerceIn(1f, 5f)
                            offset = if (scale <= 1f) Offset.Zero else offset + pan
                            onZoom(scale > 1.02f)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (scale <= 1.02f) { scale = 1f; offset = Offset.Zero; onZoom(false) }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val lowB = low
        // blurry preview first (instant), sharp photo fades in over it
        if (lowB != null) Image(lowB, null, Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }, contentScale = ContentScale.Fit)
        val f = full
        if (f != null) Image(
            f, null,
            Modifier.fillMaxSize().graphicsLayer { alpha = fade; scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
            contentScale = ContentScale.Fit
        )
        if (f == null && lowB == null && !failed) Box(Modifier.size(200.dp).skeleton(LocalShimmerPhase.current, 28.dp))
        if (f == null && failed && lowB == null) Text("پیش‌نمایش در دسترس نیست", style = Ty.body, color = Color.White.copy(alpha = 0.7f))
    }
}

@Composable
private fun VideoPage(item: PickItem) {
    val ctx = LocalContext.current
    val uri = remember(item.id) { uriOf(ctx, item) }
    var ready by remember(item.id) { mutableStateOf(false) }
    if (uri == null) { Text("پیش‌نمایش در دسترس نیست", style = Ty.body, color = Color.White.copy(alpha = 0.7f)); return }
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                VideoView(c).apply {
                    val mc = MediaController(c); mc.setAnchorView(this); setMediaController(mc)
                    setVideoURI(uri)
                    setOnPreparedListener { ready = true; start() }
                }
            },
            onRelease = { it.stopPlayback() }
        )
        if (!ready) StillPage(item)
    }
}

@Composable
private fun AudioPage(item: PickItem, active: Boolean) {
    val ctx = LocalContext.current
    val p = pal
    var ready by remember(item.id) { mutableStateOf(false) }
    var playing by remember(item.id, active) { mutableStateOf(false) }
    var pos by remember(item.id) { mutableFloatStateOf(0f) }
    var dur by remember(item.id) { mutableFloatStateOf(1f) }
    val player = remember(item.id, active) {
        if (!active) null else MediaPlayer().apply {
            runCatching {
                val u = uriOf(ctx, item)
                if (u != null) {
                    setDataSource(ctx, u)
                    setOnPreparedListener { dur = duration.toFloat().coerceAtLeast(1f); ready = true }
                    setOnCompletionListener { playing = false; pos = 0f }
                    prepareAsync()
                }
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (playing) { runCatching { player?.pause() }; playing = false } }
    DisposableEffect(player) { onDispose { player?.let { runCatching { it.stop() }; it.release() } } }
    LaunchedEffect(playing, player) {
        while (playing && player != null) {
            pos = runCatching { player.currentPosition.toFloat() }.getOrDefault(0f)
            delay(250)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
        Thumb(item, Modifier.size(240.dp).clip(RoundedCornerShape(36.dp)), px = 384)
        Spacer(Modifier.height(18.dp))
        UserText(item.name, style = Ty.h2, color = Color.White, maxLines = 2, textAlign = TextAlign.Center)
        if (item.artist.isNotEmpty()) Text(item.artist, style = Ty.small, color = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(18.dp))
        if (!active || !ready) {
            val phase = LocalShimmerPhase.current
            if (active) { Box(Modifier.fillMaxWidth().height(14.dp).skeleton(phase, 7.dp)); Spacer(Modifier.height(24.dp)); Box(Modifier.size(68.dp).skeleton(phase, 34.dp)) }
        } else {
            Slider(value = pos.coerceIn(0f, dur), onValueChange = { pos = it; runCatching { player?.seekTo(it.toInt()) } }, valueRange = 0f..dur)
            Row(Modifier.fillMaxWidth()) {
                Text(formatDuration((pos / 1000).toLong()), style = Ty.small, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.weight(1f))
                Text(formatDuration((dur / 1000).toLong()), style = Ty.small, color = Color.White.copy(alpha = 0.7f))
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.size(68.dp).clip(CircleShape).background(p.brush).bounceClick {
                    if (playing) { runCatching { player?.pause() }; playing = false } else { runCatching { player?.start() }; playing = true }
                },
                contentAlignment = Alignment.Center
            ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(38.dp)) }
        }
    }
}

@Composable
private fun InfoPage(item: PickItem) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
        Thumb(item, Modifier.size(150.dp).clip(RoundedCornerShape(36.dp)), px = 256)
        Spacer(Modifier.height(20.dp))
        UserText(item.name, style = Ty.h2, color = Color.White, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        UserText(item.path, style = Ty.small, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center)
    }
}

// ----------------------------------------------------------------------------------- contacts / calls / SMS

private fun callTypeName(t: Int) = when (t) {
    1 -> "ورودی"; 2 -> "خروجی"; 3 -> "بی‌پاسخ"; 4 -> "پیام صوتی"; 5 -> "رد شده"; 6 -> "مسدود"; else -> "تماس"
}

/** Full detail of one person: the contact card, the whole call history, or the whole message conversation. */
@Composable
fun RowDetailDialog(vm: MainViewModel, sec: Section, row: ItemRow, onClose: () -> Unit) {
    val p = pal
    val d = vm.data
    val accent = when (sec) { Section.CONTACTS -> Color(0xFF38BDF8); Section.CALLS -> Color(0xFF34D399); Section.SMS -> Color(0xFFA78BFA) }
    if (AppLockState.locked) return
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val appear = remember { androidx.compose.animation.core.Animatable(0f) }
        androidx.compose.runtime.LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.tween(280)) }
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 80f }.background(p.bg).statusBarsPadding().navigationBarsPadding()) {
            // header card: avatar, name and the EXACT number
            Row(
                Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.10f))))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(row.title, 52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    UserText(row.title, style = Ty.h2, color = p.text, maxLines = 1)
                    Text(row.subtitle, style = Ty.bodyM.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), color = p.textDim, maxLines = 1)
                }
                RoundIconButton(Icons.Rounded.Close, onClose, 40.dp)
            }
            if (d == null) { Text("داده‌ای نیست", style = Ty.body, color = p.textDim, modifier = Modifier.padding(16.dp)); return@Column }
            when (sec) {
                Section.CONTACTS -> {
                    // the contact itself, with a fallback to what the list row already knows
                    val c = vm.contactOf(row) ?: d.contacts.firstOrNull { "c${it.id}" == row.key }
                    val phones = c?.phones?.ifEmpty { null } ?: listOfNotNull(row.subtitle.takeIf { it.isNotBlank() })
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // name and family name apart, then the phone numbers; "not saved" when empty
                        val full = (c?.name ?: row.title).trim()
                        val parts = full.split(Regex("\\s+")).filter { it.isNotEmpty() }
                        val hasName = parts.isNotEmpty() && full != row.subtitle
                        DetailCard("نام", listOf(if (hasName) parts.first() else "ثبت نشده"), accent)
                        DetailCard("نام خانوادگی", listOf(if (hasName && parts.size > 1) parts.drop(1).joinToString(" ") else "ثبت نشده"), accent)
                        DetailCard("شماره تلفن", phones.ifEmpty { listOf("ثبت نشده") }, accent)
                        DetailCard("ایمیل‌ها", c?.emails.orEmpty(), accent)
                        DetailCard("آدرس‌ها", c?.addresses.orEmpty(), accent)
                        DetailCard("گروه‌ها", c?.groups.orEmpty(), accent)
                        Spacer(Modifier.height(16.dp))
                    }
                }
                Section.CALLS -> {
                    val list = d.calls.filter { personKey(it.number) in row.norms }.sortedByDescending { it.date }
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            // summary chips: how many of each kind + total talk time
                            val total = list.sumOf { it.duration }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatPill("${list.size.fa()} تماس", accent)
                                list.groupBy { it.type }.forEach { (t, l) -> StatPill("${l.size.fa()} ${callTypeName(t)}", callColor(t)) }
                                if (total > 0) StatPill("مجموع " + formatDuration(total), p.textDim)
                            }
                        }
                        items(list) { c ->
                            val col = callColor(c.type)
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(col.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                    Icon(callIcon(c.type), null, tint = col, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(callTypeName(c.type), style = Ty.bodyM, color = col)
                                    Text(formatDateTime(c.date), style = Ty.small, color = p.textDim)
                                }
                                Text(if (c.duration > 0) formatDuration(c.duration) else "—", style = Ty.bodyM, color = p.textDim)
                            }
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
                Section.SMS -> {
                    val list = d.sms.filter { personKey(it.address) in row.norms }.sortedBy { it.date }
                    val byDay = list.groupBy { formatDate(it.date) }
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        item {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatPill("${list.size.fa()} پیام", accent)
                                StatPill("${list.count { it.type == 2 }.fa()} ارسالی", p.g1)
                                StatPill("${list.count { it.type != 2 }.fa()} دریافتی", p.textDim)
                            }
                        }
                        byDay.forEach { (day, msgs) ->
                            item(key = "day:$day") {
                                Text(
                                    day, style = Ty.small, color = p.textDim,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            items(msgs) { m ->
                                val sent = m.type == 2
                                val bubble = if (sent) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (sent) Arrangement.End else Arrangement.Start) {
                                    Column(
                                        Modifier.fillMaxWidth(0.82f).clip(bubble)
                                            .background(if (sent) Brush.linearGradient(listOf(p.g1.copy(alpha = 0.55f), p.g2.copy(alpha = 0.45f))) else Brush.linearGradient(listOf(p.card, p.card)))
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        UserText(m.body, style = Ty.body, color = p.text)
                                        Text(
                                            formatDateTime(m.date).substringAfterLast(' ').ifEmpty { formatDateTime(m.date) },
                                            style = Ty.small.copy(fontSize = 10.sp), color = p.textDim,
                                            modifier = Modifier.align(Alignment.End)
                                        )
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }
}

private fun callColor(type: Int): Color = when (type) {
    1 -> Color(0xFF34D399); 2 -> Color(0xFF38BDF8); 3 -> Color(0xFFEF4444); 5 -> Color(0xFFF59E0B); else -> Color(0xFF94A3B8)
}

private fun callIcon(type: Int) = when (type) {
    1 -> Icons.Rounded.CallReceived; 2 -> Icons.Rounded.CallMade; 3 -> Icons.Rounded.CallMissed; 5 -> Icons.Rounded.Block; else -> Icons.Rounded.Call
}

@Composable
private fun StatPill(text: String, color: Color) {
    Text(
        text, style = Ty.smallM, color = color, maxLines = 1, softWrap = false,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 5.dp)
    )
}

@Composable
private fun DetailCard(title: String, lines: List<String>, accent: Color) {
    if (lines.isEmpty()) return
    val p = pal
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).padding(14.dp)) {
        Text(title, style = Ty.smallM, color = accent)
        Spacer(Modifier.height(4.dp))
        lines.forEach { Text(it, style = Ty.bodyM.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), color = p.text, modifier = Modifier.padding(vertical = 2.dp)) }
    }
}
