package com.example.phonebackuppro

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------------------------
//  Colours / icons per file kind
// ---------------------------------------------------------------------------------------------

fun catColor(c: PCat): Color = when (c) {
    PCat.PHOTOS -> Color(0xFFFF5C8A)
    PCat.VIDEOS -> Color(0xFF8B5CF6)
    PCat.MUSIC -> Color(0xFFF59E0B)
    PCat.DOCS -> Color(0xFF3B82F6)
    PCat.APPS -> Color(0xFF22C55E)
    PCat.FILES -> Color(0xFF14B8A6)
}

fun catIcon(c: PCat): ImageVector = when (c) {
    PCat.PHOTOS -> Icons.Rounded.Image
    PCat.VIDEOS -> Icons.Rounded.Videocam
    PCat.MUSIC -> Icons.Rounded.MusicNote
    PCat.DOCS -> Icons.Rounded.Description
    PCat.APPS -> Icons.Rounded.Android
    PCat.FILES -> Icons.Rounded.InsertDriveFile
}

fun extColor(ext: String, fallback: Color): Color = when (ext) {
    "pdf" -> Color(0xFFEF4444)
    "doc", "docx", "odt", "rtf" -> Color(0xFF3B82F6)
    "xls", "xlsx", "ods", "csv" -> Color(0xFF16A34A)
    "ppt", "pptx", "odp" -> Color(0xFFF97316)
    "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz" -> Color(0xFFF59E0B)
    "apk", "xapk", "apks", "apkm" -> Color(0xFF22C55E)
    "json", "xml", "html", "htm" -> Color(0xFF06B6D4)
    "vcf" -> Color(0xFFA855F7)
    "txt", "md", "log" -> Color(0xFF94A3B8)
    "jpg", "jpeg", "png", "webp", "gif", "heic", "bmp" -> catColor(PCat.PHOTOS)
    "mp4", "mkv", "avi", "mov", "3gp", "webm" -> catColor(PCat.VIDEOS)
    "mp3", "m4a", "flac", "wav", "ogg", "opus", "aac" -> catColor(PCat.MUSIC)
    else -> fallback
}

fun extIcon(ext: String): ImageVector = when (ext) {
    "jpg", "jpeg", "png", "webp", "gif", "heic", "bmp" -> Icons.Rounded.Image
    "mp4", "mkv", "avi", "mov", "3gp", "webm" -> Icons.Rounded.Videocam
    "mp3", "m4a", "flac", "wav", "ogg", "opus", "aac" -> Icons.Rounded.MusicNote
    "apk", "xapk", "apks", "apkm" -> Icons.Rounded.Android
    "pdf", "doc", "docx", "txt", "xls", "xlsx", "ppt", "pptx", "odt", "rtf", "csv" -> Icons.Rounded.Description
    else -> Icons.Rounded.InsertDriveFile
}

// ---------------------------------------------------------------------------------------------
//  Skeleton placeholders (shown while something loads, so no screen is ever just blank)
// ---------------------------------------------------------------------------------------------

/** One shared shimmer clock for a whole screen: thirty skeleton boxes need one animation, not thirty. */
val LocalShimmerPhase = compositionLocalOf<State<Float>?> { null }

@Composable
fun rememberShimmerPhase(): State<Float> {
    val t = rememberInfiniteTransition(label = "skeleton")
    return t.animateFloat(0f, 1f, infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Restart), label = "skeletonT")
}

/** Rounded placeholder with a moving highlight. The phase is read while drawing, so nothing recomposes. */
fun Modifier.skeleton(phase: State<Float>?, corner: Dp = 12.dp): Modifier = composed {
    val p = pal
    val hi = if (p.dark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.85f)
    this
        .clip(RoundedCornerShape(corner))
        .background(p.cardHigh)
        .drawWithContent {
            drawContent()
            if (phase != null) {
                val w = size.width
                val x = -w + phase.value * 3f * w
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, hi, Color.Transparent), startX = x, endX = x + w))
            }
        }
}

@Composable
fun SkeletonGrid(modifier: Modifier = Modifier, columns: Int = 3, rows: Int = 7) {
    val phase = LocalShimmerPhase.current ?: rememberShimmerPhase()
    Column(modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.width(120.dp).height(34.dp).skeleton(phase, 17.dp))
        repeat(rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(columns) { Box(Modifier.weight(1f).aspectRatio(1f).skeleton(phase, 14.dp)) }
            }
        }
    }
}

@Composable
fun SkeletonList(modifier: Modifier = Modifier, rows: Int = 8, avatar: Boolean = true) {
    val phase = LocalShimmerPhase.current ?: rememberShimmerPhase()
    Column(modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(rows) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pal.card).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (avatar) { Box(Modifier.size(46.dp).skeleton(phase, 23.dp)); Spacer(Modifier.width(12.dp)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(0.62f).height(12.dp).skeleton(phase, 6.dp))
                    Box(Modifier.fillMaxWidth(0.38f).height(10.dp).skeleton(phase, 5.dp))
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(26.dp).skeleton(phase, 13.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Headers
// ---------------------------------------------------------------------------------------------

/**
 * The ONE back button of the whole app: same size, same colours, same place (start side = right in Persian)
 * and the arrow always points the way "back" goes in RTL (towards the right).
 */
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 42.dp) {
    val p = pal
    Box(
        modifier.size(size).clip(CircleShape).background(p.card).border(1.dp, p.stroke, CircleShape).bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = p.text, modifier = Modifier.size(size * 0.5f)) }
}

/** Screen header: back button (start side) + title block. [trailing] sits at the end. */
@Composable
fun HeroHeader(title: String, sub: String? = null, onBack: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    val p = pal
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BackButton(onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.title, color = p.text, maxLines = 1)
            if (sub != null) Text(sub, style = Ty.small, color = p.textDim, maxLines = 1)
        }
        trailing()
        GuideButton()
    }
}

/** Gradient icon tile used all over the new screens. */
@Composable
fun GlowIcon(icon: ImageVector, c1: Color, c2: Color = c1, size: Dp = 52.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(Brush.linearGradient(listOf(c1, c2))),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.52f)) }
}
