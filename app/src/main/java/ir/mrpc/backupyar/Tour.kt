@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package ir.mrpc.backupyar

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** One step of a guided tour: [target] = id given with [tourTarget] (null = a centred card), [before] runs when the step starts (auto scroll...). */
class TourStep(
    val target: String?, val title: String, val text: String,
    val icon: ImageVector = Icons.Rounded.TipsAndUpdates,
    val before: (suspend () -> Unit)? = null,
    /** Scroll far enough that the card does not cover the marked part (false: only bring it into view, for small panels). */
    val keepClear: Boolean = true
)

/**
 * The animated guide. Every screen has its own tour: it plays by itself the FIRST time the screen is opened (steps advance
 * on their own, with a finger tapping the highlighted part), the "?" button replays it, "رد کردن" closes it and "رد کردن همه"
 * stops the automatic ones for good. The guide never navigates for the person: the next screen explains itself when they open it.
 */
class TourState(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("tour", Context.MODE_PRIVATE)
    /** Layout of the marked parts (plain map: no redraw while no tour runs). */
    val targets = HashMap<String, androidx.compose.ui.layout.LayoutCoordinates>()
    val requesters = HashMap<String, androidx.compose.foundation.relocation.BringIntoViewRequester>()
    var steps by mutableStateOf<List<TourStep>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    var screen by mutableStateOf(""); private set
    var auto by mutableStateOf(true)
    var frame by mutableIntStateOf(0)
    /** Screens whose guide is about to start: touches are blocked meanwhile. */
    var pending by mutableIntStateOf(0)
    var owner: Any? = null
    var allOff by mutableStateOf(prefs.getBoolean("allOff", false)); private set
    /** The steps stay after closing, so the guide can fade out with its last content. */
    var active by mutableStateOf(false); private set

    fun seen(id: String) = prefs.getBoolean("seen_$id", false)
    fun play(id: String, list: List<TourStep>, autoPlay: Boolean = true) {
        if (list.isEmpty()) return
        screen = id; index = 0; auto = autoPlay; steps = list; active = true
    }
    fun next() { if (index < steps.lastIndex) index++ else finish() }
    fun dismiss() { active = false }
    fun back() { if (index > 0) index-- }
    fun finish() { if (screen.isNotEmpty()) prefs.edit().putBoolean("seen_$screen", true).apply(); active = false }
    fun skipAll() { allOff = true; prefs.edit().putBoolean("allOff", true).apply(); finish() }
    /** Settings: show every guide again, one per screen, the first time that screen is opened. */
    fun resetAll() { prefs.edit().clear().apply(); allOff = false }
}

val LocalTour = compositionLocalOf<TourState?> { null }

private fun onScreenX(c: androidx.compose.ui.layout.LayoutCoordinates): Boolean {
    var root = c
    while (true) { root = root.parentLayoutCoordinates ?: break }
    val x = c.positionInWindow().x + c.size.width / 2f
    return x >= 0f && x <= root.size.width
}

/** Marks a composable so a tour step can highlight it. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.tourTarget(id: String): Modifier = composed {
    val t = LocalTour.current
    val req = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    bringIntoViewRequester(req).onGloballyPositioned { c ->
        // a pager also lays out the neighbouring pages: only the copy that is on the screen counts
        if (t != null && onScreenX(c)) { t.targets[id] = c; t.requesters[id] = req }
    }
}

private val TOUR_ROOM = 380.dp

/**
 * Put at the end of a scrolling screen that has a tour: while the guide runs there is extra room, so even the last parts can
 * scroll above the card. It is removed later, only when that does not move what is on the screen.
 */
@Composable
fun TourScrollRoom(id: String, scroll: ScrollState) {
    val t = LocalTour.current ?: return
    var room by remember { mutableStateOf(false) }
    val px = with(LocalDensity.current) { TOUR_ROOM.toPx() }
    val unused by remember(scroll, px) { derivedStateOf { scroll.value <= scroll.maxValue - px } }
    if (t.active && t.screen == id) room = true
    else if (room && unused) room = false
    if (room) Spacer(Modifier.height(TOUR_ROOM))
}

/** "?" button of a screen; it also starts that screen's tour by itself the first time (unless the person turned the automatic guides off). */
@Composable
fun TourHelp(id: String, steps: () -> List<TourStep>, modifier: Modifier = Modifier) {
    val t = LocalTour.current ?: return
    val p = pal
    // leaving the screen closes its guide (without marking it as seen)
    val me = remember { Any() }
    androidx.compose.runtime.DisposableEffect(id) { onDispose { if (t.owner === me) t.dismiss() } }
    LaunchedEffect(id) {
        if (!t.allOff && !t.seen(id)) {
            t.pending++
            try {
                delay(600)
                while (t.active) delay(200)
                if (!t.allOff && !t.seen(id)) { t.owner = me; t.play(id, steps()) }
            } finally { t.pending-- }
        }
    }
    Box(
        modifier.size(40.dp).clip(CircleShape).background(p.cardHigh).border(1.dp, p.stroke, CircleShape)
            .bounceClick { t.owner = me; t.play(id, steps()) },
        contentAlignment = Alignment.Center
    ) { Text("?", style = Ty.title, color = p.g1) }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TourOverlay(t: TourState) {
    if (t.pending > 0 && !t.active) {
        androidx.activity.compose.BackHandler { }
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        })
    }
    // closing is a plain fade: nothing moves
    androidx.compose.animation.AnimatedVisibility(t.active, enter = fadeIn(tween(220)), exit = fadeOut(tween(280))) {
        if (t.steps.isNotEmpty()) TourContent(t)
    }
}

@Composable
private fun TourContent(t: TourState) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val density = LocalDensity.current.density
    // the real height of the overlay: screenHeightDp leaves out the system bars on many phones
    val configH = LocalConfiguration.current.screenHeightDp * density
    var areaH by remember { mutableIntStateOf(0) }
    val screenH = if (areaH > 0) areaH.toFloat() else configH
    var cardH by remember { mutableIntStateOf(0) }
    var atBottom by remember { mutableStateOf(true) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val step = t.steps[t.index.coerceIn(0, t.steps.lastIndex)]
    androidx.activity.compose.BackHandler(enabled = t.active) { if (t.index > 0) t.back() else t.finish() }

    // the marked parts move while the screen scrolls / animates: look at them a few times a second
    LaunchedEffect(Unit) { while (true) { delay(90); t.frame++ } }
    LaunchedEffect(t.index, t.screen) {
        runCatching { step.before?.invoke() }
        delay(120)
        val id = step.target
        if (id == null) { atBottom = true; return@LaunchedEffect }
        val height = if (areaH > 0) areaH.toFloat() else configH
        // scroll the marked part onto the screen, with room for the card under it (the same result going forward and back)
        runCatching {
            val c = t.targets[id]?.takeIf { it.isAttached }
            val req = t.requesters[id]
            withTimeoutOrNull(1200) {
                if (c == null || !step.keepClear) req?.bringIntoView()
                else {
                    val h = c.size.height.toFloat()
                    val most = height * 0.72f
                    val bottom = minOf(h + cardH, most)
                    req?.bringIntoView(Rect(0f, -10f * density, c.size.width.toFloat(), bottom))
                }
            }
        }
        delay(60)
        // the card goes to the side where it fits (decided after scrolling, so it does not jump on the way)
        t.targets[id]?.takeIf { it.isAttached }?.let {
            val top = it.positionInWindow().y - origin.y
            val below = height - (top + it.size.height)
            atBottom = below >= cardH || below >= top
        }
    }
    val prog = remember(t.index, t.screen) { Animatable(0f) }
    LaunchedEffect(t.index, t.screen, t.auto) {
        // pause keeps the bar where it is; play continues from there
        if (t.auto && t.active) { if (prog.value == 0f) delay(500); prog.animateTo(1f, tween((6500 * (1f - prog.value)).toInt(), easing = LinearEasing)); t.next() }
    }

    // measured live on every tick, so entrance animations and scrolling never leave a stale frame
    val raw = run {
        t.frame.hashCode()
        step.target?.let { t.targets[it] }?.takeIf { it.isAttached && onScreenX(it) }?.let {
            val o = it.positionInWindow(); Rect(o.x, o.y, o.x + it.size.width, o.y + it.size.height)
        }
    }
    val target = raw?.let { Rect(it.left - origin.x, it.top - origin.y, it.right - origin.x, it.bottom - origin.y) }
        // a target that is not measured yet, or is scrolled off the screen, is not highlighted (no wrong frame)
        ?.takeIf { it.width > 8f && it.height > 8f && it.bottom > 0f && it.top < screenH }
    val spec = tween<Float>(if (anim) 460 else 0, easing = FastOutSlowInEasing)
    val hole by animateFloatAsState(if (target != null) 1f else 0f, spec, label = "tourHole")
    // a step without a highlighted part keeps the hole where it was and only fades it out (it used to shrink into a corner)
    val last = remember { arrayOf(Rect.Zero) }
    if (target != null) last[0] = target
    val box = target ?: last[0]
    val l by animateFloatAsState(box.left, spec, label = "tl")
    val tp by animateFloatAsState(box.top, spec, label = "tt")
    val r by animateFloatAsState(box.right, spec, label = "tr")
    val b by animateFloatAsState(box.bottom, spec, label = "tb")
    val loop = rememberLoop(1500, enabled = anim)

    Box(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow(); areaH = it.size.height }
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.76f))
            if (hole > 0.01f) {
                val pad = 8.dp.toPx()
                val tl = Offset(l - pad, tp - pad)
                val sz = Size((r - l) + pad * 2, (b - tp) + pad * 2)
                val cr = CornerRadius(22.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = hole), tl, sz, cr, blendMode = BlendMode.DstOut)
                drawRoundRect(p.g1.copy(alpha = (0.55f + 0.4f * (1f - loop.value)) * hole), tl, sz, cr, style = Stroke(2.5.dp.toPx()))
                // a finger taps the highlighted part
                if (anim && target != null) {
                    val c = Offset((l + r) / 2f, (tp + b) / 2f)
                    val k = loop.value
                    drawCircle(Color.White.copy(alpha = (1f - k) * 0.55f), radius = 14.dp.toPx() + 34.dp.toPx() * k, center = c, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.95f), radius = (13.dp.toPx() * (if (k < 0.18f) 0.8f else 1f)), center = c)
                    drawCircle(p.g1.copy(alpha = 0.9f), radius = 6.dp.toPx(), center = c)
                }
            }
        }
        Box(
            Modifier.align(if (atBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .onSizeChanged { cardH = it.height }
                .statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            AnimatedContent(
                targetState = t.index,
                transitionSpec = { (slideInVertically(tween(360)) { if (atBottom) it / 4 else -it / 4 } + fadeIn(tween(320))) togetherWith fadeOut(tween(140)) },
                label = "tourCard"
            ) { i ->
                val s = t.steps[i.coerceIn(0, t.steps.lastIndex)]
                val pop = remember { Animatable(0.4f) }
                LaunchedEffect(Unit) { pop.animateTo(1f, androidx.compose.animation.core.spring(0.45f, 320f)) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(p.card)
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to p.g1.copy(alpha = 0.22f), 0.45f to Color.Transparent))
                        .border(1.5.dp, p.brush, RoundedCornerShape(30.dp)).padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(52.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = (1f - pop.value) * -40f }
                                .clip(RoundedCornerShape(18.dp)).background(p.brush),
                            contentAlignment = Alignment.Center
                        ) { Icon(s.icon, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Text(s.title, style = Ty.h2, color = p.text, modifier = Modifier.weight(1f))
                        Text("${(i + 1).fa()}/${t.steps.size.fa()}", style = Ty.smallM, color = p.g1,
                            modifier = Modifier.clip(CircleShape).background(p.g1.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(s.text, style = Ty.body, color = p.text, textAlign = TextAlign.Start)
                    Spacer(Modifier.height(10.dp))
                    // one segment per step; the current one fills as time passes
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(t.steps.size) { n ->
                            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(p.cardHigh)) {
                                val fill = if (n < i) 1f else if (n > i) 0f else maxOf(prog.value, 0.08f)
                                Box(Modifier.fillMaxWidth(fill).height(5.dp).background(p.brush))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SoftButton("رد کردن", { t.finish() }, Modifier.weight(1f), compact = true)
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(p.cardHigh).bounceClick { t.auto = !t.auto },
                            contentAlignment = Alignment.Center
                        ) { Icon(if (t.auto) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = p.g1, modifier = Modifier.size(20.dp)) }
                        if (i > 0) SoftButton("قبلی", { t.back() }, Modifier.weight(1f), compact = true)
                        GradientButton(if (i == t.steps.lastIndex) "فهمیدم" else "بعدی", { t.next() }, Modifier.weight(1.3f), compact = true)
                    }
                    if (!t.allOff && i == 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "دیگر نمایش خودکار آموزش‌ها را نمی‌خواهم", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).bounceClick { t.skipAll() }.padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}
