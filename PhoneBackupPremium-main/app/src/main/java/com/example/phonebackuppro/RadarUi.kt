package com.example.phonebackuppro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class RadarDev(val key: String, val name: String, val paired: Boolean)

/** Fixed spots (angle in degrees, share of the radius) so the phones never sit on top of each other or on the logo. */
private val SPOTS = listOf(
    -90f to 0.72f, 30f to 0.78f, 150f to 0.74f, -30f to 0.46f, 210f to 0.5f, 90f to 0.52f,
    -150f to 0.82f, -60f to 0.88f, 20f to 0.40f, 120f to 0.9f
)

/**
 * A real radar: range rings, a rotating sweep, expanding pulses and every phone found drawn on it with its NAME.
 * A phone pops in with a spring the moment it is found, flashes when the sweep passes it and can be tapped to connect.
 */
@Composable
fun RadarView(devices: List<RadarDev>, size: androidx.compose.ui.unit.Dp, onPick: (RadarDev) -> Unit, modifier: Modifier = Modifier, center: @Composable () -> Unit = {}) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val pulse = rememberLoop(2800, enabled = anim)
    val sweepDeg = rememberLoop(3600, enabled = anim, from = 0f, to = 360f)
    // stable spot per phone: its own hash first, the next free one when taken
    val placed = remember(devices.map { it.key }) {
        val used = HashSet<Int>()
        devices.take(SPOTS.size).associate { d ->
            var i = (d.key.hashCode() and 0x7fffffff) % SPOTS.size
            while (i in used) i = (i + 1) % SPOTS.size
            used.add(i); d.key to SPOTS[i]
        }
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val c = Offset(this.size.width / 2, this.size.height / 2)
            val maxR = this.size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(p.g1.copy(alpha = 0.16f), Color.Transparent), c, maxR), radius = maxR, center = c)
            for (k in 1..4) drawCircle(p.g1.copy(alpha = 0.10f + 0.04f * (4 - k)), radius = maxR * k / 4f, center = c, style = Stroke(1.5f))
            // cross hairs
            drawLine(p.g1.copy(alpha = 0.10f), Offset(c.x - maxR, c.y), Offset(c.x + maxR, c.y), 1.5f)
            drawLine(p.g1.copy(alpha = 0.10f), Offset(c.x, c.y - maxR), Offset(c.x, c.y + maxR), 1.5f)
            rotate(sweepDeg.value, c) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, p.g1.copy(alpha = 0.55f)), c),
                    startAngle = -80f, sweepAngle = 80f, useCenter = true,
                    topLeft = Offset(c.x - maxR, c.y - maxR), size = Size(maxR * 2, maxR * 2)
                )
                drawLine(p.g1.copy(alpha = 0.9f), c, Offset(c.x + maxR, c.y), 3f)
            }
            for (i in 0..2) {
                val f = (pulse.value + i / 3f) % 1f
                drawCircle(p.g1.copy(alpha = (1f - f) * 0.4f), radius = maxR * (0.2f + 0.8f * f), center = c, style = Stroke(3f))
            }
        }
        center()
        devices.take(SPOTS.size).forEach { d ->
            val (ang, share) = placed[d.key] ?: return@forEach
            androidx.compose.runtime.key(d.key) {
                val rad = Math.toRadians(ang.toDouble())
                val r = (size.value / 2f) * share
                val dx = (cos(rad) * r).toFloat().dp
                val dy = (sin(rad) * r).toFloat().dp
                val pop = remember { Animatable(0f) }
                LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.45f, 320f)) }
                // 0..1: how close the sweep line is to this phone right now
                val a = ((ang % 360f) + 360f) % 360f
                val diff = abs((((sweepDeg.value - a) % 360f) + 540f) % 360f - 180f)
                val flash = (1f - diff / 40f).coerceIn(0f, 1f)
                Column(
                    Modifier.offset(dx, dy).graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value }
                        .clip(RoundedCornerShape(18.dp)).bounceClick { onPick(d) }.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size((46 + 8 * flash).dp).clip(CircleShape).background(p.success.copy(alpha = 0.18f + 0.25f * flash)))
                        Box(Modifier.size(46.dp).clip(CircleShape).border(2.dp, if (d.paired) p.g1 else p.success, CircleShape)) { Avatar(d.name, 46.dp) }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        d.name, style = Ty.small.copy(fontSize = 10.5.sp), color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 86.dp).clip(RoundedCornerShape(50)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
