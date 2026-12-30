package com.example.phonebackuppro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

class RingPart(val label: String, val color: Color, val count: Int)

/**
 * The one "summary" look of the app, used before a restore (already there / new), after it (added / duplicate / failed)
 * and for a finished backup: an animated ring, a counter in its middle and a legend beside it.
 */
@Composable
fun SummaryRing(title: String, parts: List<RingPart>, center: Int, centerLabel: String, footer: String = "") {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val sweep = remember { Animatable(if (anim) 0f else 1f) }
    LaunchedEffect(parts.map { it.count }) {
        if (anim) { sweep.snapTo(0f); sweep.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    }
    val total = parts.sumOf { it.count }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(24.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val st = 14.dp.toPx()
                val tl = Offset(st / 2, st / 2)
                val sz = Size(size.width - st, size.height - st)
                drawArc(p.cardHigh, 0f, 360f, false, tl, sz, style = Stroke(st))
                if (total > 0) {
                    val visible = parts.filter { it.count > 0 }
                    val gap = if (visible.size > 1) 5f else 0f
                    var start = -90f
                    visible.forEach { part ->
                        val angle = 360f * part.count / total
                        drawArc(part.color, start, (angle - gap).coerceAtLeast(1f) * sweep.value, false, tl, sz, style = Stroke(st, cap = StrokeCap.Butt))
                        start += angle
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text((center * sweep.value).toInt().fa(), style = Ty.title, color = p.text)
                Text(centerLabel, style = Ty.small, color = p.textDim)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = Ty.bodyM, color = p.text)
            parts.forEach { part ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(part.color))
                    Spacer(Modifier.width(8.dp))
                    Text(part.label, style = Ty.small, color = p.textDim, modifier = Modifier.weight(1f))
                    Text(part.count.fa(), style = Ty.bodyM, color = part.color)
                }
            }
            if (footer.isNotEmpty()) Text(footer, style = Ty.small, color = p.textDim)
        }
    }
}
