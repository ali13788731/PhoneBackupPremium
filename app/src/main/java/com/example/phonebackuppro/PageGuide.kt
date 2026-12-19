package com.example.phonebackuppro

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

data class GuideStep(val title: String, val description: String, val anchor: String = "")

@OptIn(ExperimentalFoundationApi::class)
private class GuideAnchors {
    val areas = mutableStateMapOf<String, Rect>()
    val requests = mutableStateMapOf<String, BringIntoViewRequester>()
    var origin by mutableStateOf(Offset.Zero)
}

private val LocalAnchors = staticCompositionLocalOf<GuideAnchors?> { null }
val LocalGuideAction = staticCompositionLocalOf<(() -> Unit)?> { null }
val LocalGuideVisible = staticCompositionLocalOf { false }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.guideAnchor(id: String): Modifier {
    val anchors = LocalAnchors.current ?: return this
    val request = remember(id) { BringIntoViewRequester() }
    DisposableEffect(anchors, id) {
        anchors.requests[id] = request
        onDispose { anchors.requests.remove(id); anchors.areas.remove(id) }
    }
    return bringIntoViewRequester(request).onGloballyPositioned { anchors.areas[id] = it.boundsInRoot() }
}

@Composable
fun GuideButton(onClick: (() -> Unit)? = LocalGuideAction.current) {
    if (onClick != null) IconButton(onClick = onClick, modifier = Modifier.size(42.dp)) {
        Icon(Icons.Rounded.HelpOutline, LocalLanguage.current.text("راهنمای این صفحه", "Page guide"), tint = pal.textDim)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PageGuide(page: String, steps: List<GuideStep>, active: Boolean, animate: Boolean, content: @Composable (() -> Unit) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("page_guides", Context.MODE_PRIVATE) }
    val anchors = remember { GuideAnchors() }
    var index by rememberSaveable(page) { mutableStateOf<Int?>(null) }
    val language = LocalLanguage.current
    fun start() { index = 0 }
    fun dismiss() { index = null; prefs.edit().putBoolean(page, true).apply() }
    fun next() { val current = index ?: return; if (current == steps.lastIndex) dismiss() else index = current + 1 }
    LaunchedEffect(active, page) {
        if (active && steps.isNotEmpty() && !prefs.getBoolean(page, false)) {
            delay(450)
            if (index == null) start()
        }
    }
    val step = index?.let { steps.getOrNull(it) }
    val request = step?.let { anchors.requests[it.anchor] }
    LaunchedEffect(step, request, active) { if (active && request != null) request.bringIntoView() }
    val colors = pal
    Box(Modifier.fillMaxSize().onGloballyPositioned { anchors.origin = it.boundsInRoot().topLeft }) {
        val openGuide: (() -> Unit)? = if (steps.isEmpty()) null else ({ start() })
        CompositionLocalProvider(LocalAnchors provides anchors, LocalGuideAction provides openGuide, LocalGuideVisible provides (step != null && active)) {
            content { if (steps.isNotEmpty()) start() }
        }
        BackHandler(enabled = step != null && active) { dismiss() }
        AnimatedVisibility(step != null && active, enter = fadeIn(), exit = fadeOut()) {
            val cutout = step?.let { anchors.areas[it.anchor] }?.translate(-anchors.origin)
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                Canvas(Modifier.fillMaxSize()) {
                    val shade = Path().apply { addRect(Rect(Offset.Zero, size)) }
                    if (cutout != null && cutout.width > 0 && cutout.height > 0) {
                        val area = cutout.inflate(4.dp.toPx())
                        val round = androidx.compose.ui.geometry.RoundRect(area, CornerRadius(16.dp.toPx()))
                        val hole = Path().apply { addRoundRect(round) }
                        drawPath(Path.combine(PathOperation.Difference, shade, hole), Color.Black.copy(alpha = .72f))
                        drawRoundRect(colors.g1, area.topLeft, Size(area.width, area.height), CornerRadius(16.dp.toPx()), style = Stroke(2.dp.toPx()))
                    } else drawPath(shade, Color.Black.copy(alpha = .72f))
                }
                val threshold = with(LocalDensity.current) { 370.dp.toPx() }
                val cardAlignment = if (cutout != null && cutout.center.y > threshold) Alignment.TopCenter else Alignment.BottomCenter
                Column(Modifier.align(cardAlignment).fillMaxWidth().statusBarsPadding().navigationBarsPadding().padding(16.dp)
                    .clip(RoundedCornerShape(28.dp)).background(colors.card).border(1.dp, colors.stroke, RoundedCornerShape(28.dp))
                    .padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(language.text("راهنمای گام‌به‌گام", "QUICK GUIDE") + " · ${language.number((index ?: 0) + 1)} / ${language.number(steps.size)}", style = Ty.smallM, color = colors.g1)
                        TextButton(onClick = { dismiss() }) { Text(language.text("بستن", "Close")) }
                    }
                    StepTrack(index ?: 0, steps.size, colors.g1, animate)
                    AnimatedContent(step, transitionSpec = {
                        if (animate) fadeIn() togetherWith fadeOut() else androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                    }, label = "guide-step") { entry ->
                        if (entry != null) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(entry.title, style = Ty.h2, color = colors.text)
                            Text(entry.description, style = Ty.body, color = colors.textDim)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if ((index ?: 0) > 0) SoftButton(language.text("قبلی", "Back"), { index = (index ?: 1) - 1 }, Modifier.weight(1f), compact = true)
                        GradientButton(if (index == steps.lastIndex) language.text("پایان", "Done") else language.text("بعدی", "Next"), { next() }, Modifier.weight(1f), compact = true)
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiveSearchTip(active: Boolean) {
    val context = LocalContext.current
    val language = LocalLanguage.current
    val prefs = remember { context.getSharedPreferences("page_guides", Context.MODE_PRIVATE) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active && !prefs.getBoolean("receive_deep_tip", false)) {
            delay(1100)
            prefs.edit().putBoolean("receive_deep_tip", true).apply()
            shown = true
            delay(6200)
            shown = false
        } else shown = false
    }
    AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
        Text(language.text("فایلی در فهرست فرستنده نیست؟ جستجوی عمیق در پلن پیشرفته، پوشه‌های بیشتری را در گوشی فرستنده می‌گردد.", "Missing a file? Deep search in Pro looks in more folders on the sending phone."),
            style = Ty.smallM, color = pal.text, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.cardHigh).padding(14.dp))
    }
}
