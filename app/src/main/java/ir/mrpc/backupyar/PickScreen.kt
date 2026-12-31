package ir.mrpc.backupyar

import android.content.Context
import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

private enum class PTab(val title: String, val cat: PCat?, val sec: Section?, val icon: ImageVector, val color: Color) {
    PHOTOS("تصاویر", PCat.PHOTOS, null, Icons.Rounded.Image, Color(0xFFFF5C8A)),
    VIDEOS("ویدیوها", PCat.VIDEOS, null, Icons.Rounded.Videocam, Color(0xFF8B5CF6)),
    MUSIC("موسیقی", PCat.MUSIC, null, Icons.Rounded.MusicNote, Color(0xFFF59E0B)),
    DOCS("اسناد", PCat.DOCS, null, Icons.Rounded.Description, Color(0xFF3B82F6)),
    APPS("برنامه‌ها", PCat.APPS, null, Icons.Rounded.Android, Color(0xFF22C55E)),
    FILES("فایل‌ها", PCat.FILES, null, Icons.Rounded.InsertDriveFile, Color(0xFF14B8A6)),
    CONTACTS("مخاطبین", null, Section.CONTACTS, Icons.Rounded.Contacts, Color(0xFF38BDF8)),
    CALLS("تماس‌ها", null, Section.CALLS, Icons.Rounded.Call, Color(0xFF34D399)),
    SMS("پیامک‌ها", null, Section.SMS, Icons.Rounded.Sms, Color(0xFFA78BFA))
}

private fun subTabs(t: PTab, bigMb: Int): List<String> = when (t) {
    PTab.PHOTOS, PTab.VIDEOS -> listOf("اخیر", "پوشه‌ها")
    PTab.MUSIC -> listOf("آهنگ‌ها", "هنرمندان", "آلبوم‌ها", "پوشه‌ها")
    PTab.DOCS -> listOf("اخیر", "پوشه‌ها")
    PTab.APPS -> listOf("نصب‌شده", "نصب‌نشده (APK)")
    PTab.FILES -> listOf("همه", "فشرده", "بزرگ‌تر از ${bigMb.fa()} مگابایت", "پوشه‌ها")
    else -> emptyList()
}

// ------------------------------------------------------------------------------------------ paths

/** "DCIM/Camera": the last two folders of a file's address (short form shown under the name). */
internal fun shortPath(path: String): String {
    val parts = path.trimEnd('/').substringBeforeLast('/', "").split('/').filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "/"
        parts.size == 1 -> parts[0]
        else -> parts.takeLast(2).joinToString("/")
    }
}

/** The address of a file as readable steps: «حافظه داخلی › DCIM › Camera › IMG_1.jpg». */
internal fun crumbsOf(path: String): List<String> {
    val name = path.substringAfterLast('/')
    val parts = path.trimEnd('/').substringBeforeLast('/', "").split('/').filter { it.isNotEmpty() }.toMutableList()
    if (parts.size >= 3 && parts[0] == "storage" && parts[1] == "emulated") {
        repeat(3) { parts.removeAt(0) }; parts.add(0, "حافظه داخلی")
    } else if (parts.size >= 2 && parts[0] == "storage" && parts[1] != "self") {
        parts.removeAt(0); parts[0] = "کارت حافظه"
    } else if (parts.isNotEmpty() && parts[0] == "sdcard") {
        parts[0] = "حافظه داخلی"
    }
    return parts + name
}

/** The full address, drawn as steps that appear one after another (always left-to-right, like a path). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PathCrumbs(path: String, accent: Color, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val p = pal
    val parts = remember(path) { crumbsOf(path) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            parts.forEachIndexed { i, t ->
                key(path, i) {
                    val a = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { delay(i * 70L); a.animateTo(1f, tween(240)) }
                    val last = i == parts.lastIndex
                    Row(
                        Modifier.graphicsLayer { alpha = a.value; translationX = (1f - a.value) * -12f },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (i > 0) Text("›", style = Ty.small, color = if (onDark) Color.White.copy(alpha = 0.7f) else p.textDim, modifier = Modifier.padding(horizontal = 2.dp))
                        Text(
                            t, style = Ty.small.copy(fontSize = 11.sp, lineHeight = 15.sp),
                            color = if (onDark) Color.White else if (last) accent else p.text,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (onDark) Color.White.copy(alpha = if (last) 0.26f else 0.14f) else accent.copy(alpha = if (last) 0.16f else 0.08f))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Short folder under a name; tapping it opens the full address with a small animation. */
@Composable
private fun PathLine(item: PickItem, accent: Color, modifier: Modifier = Modifier) {
    val p = pal
    var open by remember { mutableStateOf(false) }
    val rot by animateFloatAsState(if (open) 180f else 0f, tween(220), label = "pathRot")
    Column(modifier.animateContentSize(tween(240))) {
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable { open = !open }.padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.LocationOn, null, tint = accent, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text(
                shortPath(item.path), style = Ty.small.copy(fontSize = 11.sp, lineHeight = 15.sp, textDirection = TextDirection.Ltr),
                color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
            )
            Icon(Icons.Rounded.ExpandMore, null, tint = p.textDim, modifier = Modifier.size(15.dp).rotate(rot))
        }
        AnimatedVisibility(open, enter = expandVertically(tween(260)) + fadeIn(tween(260)), exit = shrinkVertically(tween(200)) + fadeOut(tween(120))) {
            PathCrumbs(item.path, accent, Modifier.padding(top = 3.dp))
        }
    }
}

// ------------------------------------------------------------------------------------------ thumbnails

internal object ThumbCache {
    val cache = object : LruCache<String, Bitmap>(((Runtime.getRuntime().maxMemory() / 6).coerceAtMost(128L * 1024 * 1024)).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Pictures are decoded by a few low-priority threads only, so scrolling a big gallery never chokes the phone. */
    val dispatcher = Executors.newFixedThreadPool(3) { r -> Thread(r, "thumbs").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
        .asCoroutineDispatcher()

    /** Size (px) of grid pictures for the quality chosen in the settings. */
    fun gridPx(ctx: Context): Int = when (ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getInt("thumbQ", 1)) {
        0 -> 160; 2 -> 384; else -> 256
    }

    fun peek(it: PickItem, px: Int): Bitmap? = cache.get(it.id + "@" + px)

    /** Any already-decoded size of this item (used as an instant blurry preview while the big one loads). */
    fun peekAny(it: PickItem): Bitmap? = peek(it, 256) ?: peek(it, 384) ?: peek(it, 160) ?: peek(it, 128) ?: peek(it, 96)

    fun load(ctx: Context, it: PickItem, px: Int): Bitmap? {
        val key = it.id + "@" + px
        cache.get(key)?.let { b -> return b }
        val sz = Size(px, px)
        val bmp: Bitmap? = try {
            when (it.cat) {
                PCat.PHOTOS ->
                    if (it.uri != null) ctx.contentResolver.loadThumbnail(it.uri, sz, null)
                    else if (it.file != null) ThumbnailUtils.createImageThumbnail(it.file, sz, null) else null
                PCat.VIDEOS ->
                    if (it.uri != null) ctx.contentResolver.loadThumbnail(it.uri, sz, null)
                    else if (it.file != null) ThumbnailUtils.createVideoThumbnail(it.file, sz, null) else null
                PCat.MUSIC -> if (it.uri != null) ctx.contentResolver.loadThumbnail(it.uri, sz, null) else null
                PCat.APPS -> if (it.pkg.isNotEmpty()) ctx.packageManager.getApplicationIcon(it.pkg).toBitmap(px, px) else null
                else -> null
            }
        } catch (_: Throwable) { null }
        if (bmp != null) cache.put(key, bmp)
        return bmp
    }
}

private fun hasThumb(it: PickItem) = it.cat == PCat.PHOTOS || it.cat == PCat.VIDEOS || it.cat == PCat.MUSIC || it.cat == PCat.APPS

/**
 * Thumbnail with a shimmering skeleton while it loads and a soft fade-in when it arrives.
 * A blurry copy of another size is shown at once when there is one; a failed decode is retried before the
 * fallback icon is ever drawn (no icon "blinks" any more while the phone is busy).
 */
@Composable
fun Thumb(item: PickItem, modifier: Modifier = Modifier, px: Int = 256, gray: Boolean = false) {
    val ctx = LocalContext.current
    val p = pal
    val phase = LocalShimmerPhase.current
    val thumbable = hasThumb(item)
    val exact = remember(item.id, px) { if (thumbable) ThumbCache.peek(item, px) else null }
    val start = remember(item.id, px) { if (thumbable) (exact ?: ThumbCache.peekAny(item))?.asImageBitmap() else null }
    var failed by remember(item.id, px) { mutableStateOf(false) }
    val bmp by produceState<ImageBitmap?>(start, item.id, px) {
        if (thumbable && exact == null) {
            var b: ImageBitmap? = null
            var tries = 0
            while (b == null && tries < 3) {
                b = withContext(ThumbCache.dispatcher) { ThumbCache.load(ctx, item, px)?.asImageBitmap() }
                if (b == null) { tries++; delay(160L * tries) }
            }
            if (b != null) value = b else if (value == null) failed = true
        }
    }
    val alpha by animateFloatAsState(if (bmp != null) 1f else 0f, tween(if (start != null) 0 else 260), label = "thumbAlpha")
    val b = bmp
    val tint = extColor(item.ext, catColor(item.cat))
    val filter = if (gray) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            b != null -> Image(
                b, null, Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha },
                contentScale = if (item.cat == PCat.APPS) ContentScale.Fit else ContentScale.Crop, colorFilter = filter
            )
            thumbable && !failed -> Box(Modifier.fillMaxSize().skeleton(phase, 0.dp))
            thumbable -> Box(Modifier.fillMaxSize().background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(extIcon(item.ext), null, tint = if (gray) p.textDim else tint, modifier = Modifier.size(26.dp))
            }
            else -> FileBadge(item, Modifier.fillMaxSize(), gray)
        }
    }
}

/** Coloured tile with the extension (PDF, ZIP...) for files that have no picture. */
@Composable
private fun FileBadge(item: PickItem, modifier: Modifier = Modifier, gray: Boolean = false) {
    val c = if (gray) pal.textDim else extColor(item.ext, catColor(item.cat))
    Box(modifier.background(Brush.linearGradient(listOf(c.copy(alpha = 0.30f), c.copy(alpha = 0.12f)))), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(extIcon(item.ext), null, tint = c, modifier = Modifier.size(20.dp))
            if (item.ext.isNotEmpty() && item.ext.length <= 5)
                Text(item.ext.uppercase(), style = Ty.small.copy(fontSize = 9.sp, lineHeight = 11.sp), color = c, maxLines = 1)
        }
    }
}

// -------------------------------------------------------------------------------------------- row model

private sealed interface RM { val k: String }
private class RGroup(val key: String, val title: String, val items: List<PickItem>, val collapsible: Boolean, val open: Boolean) : RM { override val k get() = "g:$key" }
private class RCell(val item: PickItem) : RM { override val k get() = "c:${item.id}" }
private class RLine(val item: PickItem) : RM { override val k get() = "l:${item.id}" }

private fun isGridTab(tab: PTab, sub: Int) = tab == PTab.PHOTOS || tab == PTab.VIDEOS || (tab == PTab.APPS && sub == 0)

private fun build(tab: PTab, sub: Int, all: List<PickItem>, expanded: Map<String, Boolean>, bigMb: Int): List<RM> {
    val grid = isGridTab(tab, sub)
    fun body(l: List<PickItem>): List<RM> = if (grid) l.map { RCell(it) } else l.map { RLine(it) }
    val out = ArrayList<RM>()
    fun folders(list: List<PickItem>) {
        for ((f, l) in list.groupBy { it.folder }.entries.sortedByDescending { it.value.size }) {
            val key = "${tab.name}/f/$f"
            val open = expanded[key] ?: out.none { it is RGroup }
            out.add(RGroup(key, f, l, true, open))
            if (open) out.addAll(body(l.sortedByDescending { it.date }))
        }
    }
    fun byDay(list: List<PickItem>) {
        val zone = java.util.TimeZone.getDefault() // once: getDefault() makes a new copy on every call
        for ((day, l) in list.sortedByDescending { it.date }.groupBy { if (it.date <= 0L) -1L else (it.date + zone.getOffset(it.date)) / 86_400_000L }) {
            val d = formatDate(l.first().date)
            val key = "${tab.name}/d/$day"
            val open = expanded[key] ?: out.none { it is RGroup }
            out.add(RGroup(key, d, l, true, open))
            if (open) out.addAll(body(l))
        }
    }
    fun byKey(list: List<PickItem>, name: (PickItem) -> String) {
        for ((k, l) in list.groupBy { name(it).ifEmpty { "نامشخص" } }.entries.sortedBy { it.key.lowercase() }) {
            val key = "${tab.name}/k/$sub/$k"
            val open = expanded[key] ?: out.none { it is RGroup }
            out.add(RGroup(key, k, l, true, open))
            if (open) out.addAll(l.map { RLine(it) })
        }
    }
    when (tab) {
        PTab.PHOTOS, PTab.VIDEOS, PTab.DOCS -> if (sub == 0) byDay(all) else folders(all)
        PTab.MUSIC -> when (sub) {
            0 -> for ((c, l) in all.sortedBy { it.name.lowercase() }.groupBy { it.name.firstOrNull()?.uppercaseChar()?.toString() ?: "#" }) {
                out.add(RGroup("m/$c", c, l, false, true)); out.addAll(l.map { RLine(it) })
            }
            1 -> byKey(all) { it.artist }
            2 -> byKey(all) { it.album }
            else -> folders(all)
        }
        PTab.APPS -> if (sub == 0) all.filter { it.id.startsWith("app:") }.forEach { out.add(RCell(it)) }
        else all.filter { !it.id.startsWith("app:") }.sortedByDescending { it.date }.forEach { out.add(RLine(it)) }
        PTab.FILES -> when (sub) {
            0 -> all.sortedByDescending { it.date }.forEach { out.add(RLine(it)) }
            1 -> all.filter { Library.isZip(it) }.sortedByDescending { it.date }.forEach { out.add(RLine(it)) }
            2 -> all.filter { it.size > bigMb * 1024L * 1024L }.sortedByDescending { it.size }.forEach { out.add(RLine(it)) }
            else -> folders(all)
        }
        else -> Unit
    }
    return out
}

// ------------------------------------------------------------------------------- selection numbers

/** What the user chose in the data tabs (contacts / calls / SMS). */
class DataChoice(val sections: Set<Section>, val keys: Set<String>?)

fun dataChoice(vm: MainViewModel): DataChoice {
    val secs = Section.values().filter {
        !vm.selection[it].isNullOrEmpty() && vm.rowsOf(it).isNotEmpty() && (vm.plan.isPaid)
    }.toSet()
    // free users always move ALL contacts; paid users move exactly the rows they ticked
    val keys = if (vm.plan.canSelect) secs.flatMap { vm.selection[it].orEmpty() }.toSet() else null
    return DataChoice(secs, keys)
}

/** People chosen in a data tab (rows), their history records (calls / messages) and a rough size of the export. */
internal class DataStat(val rows: Int, val history: Int, val bytes: Long)

private fun estBytes(sec: Section, r: ItemRow): Long = when (sec) {
    Section.CONTACTS -> 300L
    Section.CALLS -> 90L * r.count
    Section.SMS -> 180L * r.count
}

@Composable
private fun rememberDataStat(vm: MainViewModel, sec: Section, active: Boolean): DataStat {
    val keys = vm.selection[sec]
    val rows = vm.rowsOf(sec)
    return remember(keys, rows, vm.plan.canSelect, active) {
        if (!active) DataStat(0, 0, 0L) else {
            val ks = vm.selectedKeys(sec)
            var n = 0; var h = 0; var b = 0L
            for (r in rows) if (r.key in ks) { n++; h += if (sec == Section.CONTACTS) 1 else r.count; b += estBytes(sec, r) }
            DataStat(n, h, b)
        }
    }
}


private fun secColor(s: Section) = when (s) { Section.CONTACTS -> Color(0xFF38BDF8); Section.CALLS -> Color(0xFF34D399); Section.SMS -> Color(0xFFA78BFA) }
private fun secIcon(s: Section) = when (s) { Section.CONTACTS -> Icons.Rounded.Contacts; Section.CALLS -> Icons.Rounded.Call; Section.SMS -> Icons.Rounded.Sms }
private fun histWord(s: Section) = when (s) { Section.CONTACTS -> "شماره"; Section.CALLS -> "تماس"; Section.SMS -> "پیامک" }

// ----------------------------------------------------------------------------------- fly to the bar

internal class FlyChip(val id: Long, val from: Offset, val color: Color, val icon: ImageVector, val item: PickItem?)

/** The little pictures that fly from a ticked item down into the selection bar. */
internal class FlyHost {
    val chips = mutableStateListOf<FlyChip>()
    var target by mutableStateOf(Offset.Zero)
    var bump by mutableIntStateOf(0)
    private var seq = 0L
    fun launch(from: Offset, color: Color, icon: ImageVector, item: PickItem? = null) {
        if (chips.size >= 6) { bump++; return }
        chips.add(FlyChip(seq++, from, color, icon, item))
    }
    fun landed(c: FlyChip) { chips.remove(c); bump++ }
}

internal val LocalFly = compositionLocalOf<FlyHost?> { null }

@Composable
private fun FlyLayer(host: FlyHost) {
    val cfg = LocalConfiguration.current
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val fallback = remember(cfg) { with(dens) { Offset(cfg.screenWidthDp.dp.toPx() / 2f, cfg.screenHeightDp.dp.toPx() - 84.dp.toPx()) } }
    // positions are measured from the root, so take away this layer's own position
    var origin by remember { mutableStateOf(Offset.Zero) }
    // The chips must be children of this box: it is left-to-right, so they start at the top-left also in Persian
    // (as direct children of the right-to-left screen they started at the top-right and flew outside the screen).
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
    host.chips.toList().forEach { c ->
        key(c.id) {
            val prog = remember { Animatable(0f) }
            LaunchedEffect(Unit) { prog.animateTo(1f, tween(680, easing = FastOutSlowInEasing)); host.landed(c) }
            Box(
                Modifier.size(40.dp).graphicsLayer {
                    val t = prog.value
                    // while the bar is still sliding in, its position is below the screen
                    val raw = if (host.target == Offset.Zero) fallback else host.target
                    val to = Offset(raw.x, minOf(raw.y, fallback.y + 40.dp.toPx()))
                    val half = 20.dp.toPx()
                    val x = c.from.x + (to.x - c.from.x) * t
                    val y = c.from.y + (to.y - c.from.y) * t - sin(t * PI.toFloat()) * 90.dp.toPx()
                    translationX = x - half - origin.x; translationY = y - half - origin.y
                    rotationZ = 360f * t
                    val s = 1f - 0.55f * t + 0.5f * sin(t * PI.toFloat())
                    scaleX = s; scaleY = s; alpha = 1f - 0.3f * t * t
                }.clip(CircleShape).background(c.color).border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (c.item != null && hasThumb(c.item)) Thumb(c.item, Modifier.fillMaxSize(), px = 96)
                else Icon(c.icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
    }
}

/** Remembers where an item is on the screen, so a flying chip can start from it. */
private fun Modifier.trackCenter(holder: FloatArray): Modifier = this.onGloballyPositioned {
    val o = it.positionInRoot()
    holder[0] = o.x + it.size.width / 2f
    holder[1] = o.y + it.size.height / 2f
}

// --------------------------------------------------------------------------------------------- screen

private class ViewerRequest(val items: List<PickItem>, val index: Int)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickScreen(
    lib: LibraryViewModel,
    vm: MainViewModel,
    advanced: Boolean,
    title: String,
    nextLabel: String,
    nextIcon: ImageVector,
    mediaGranted: Boolean,
    dataGranted: (Section) -> Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onPaywall: (Boolean) -> Unit,
    onNeedMedia: () -> Unit,
    onNeedData: (Section) -> Unit,
    onAllFiles: () -> Unit
) {
    val p = pal
    val scope = rememberCoroutineScope()
    val tabs = remember(advanced) {
        if (advanced) PTab.values().toList() else listOf(PTab.CONTACTS, PTab.CALLS, PTab.SMS)
    }
    val pager = rememberPagerState(initialPage = lib.lastTab.coerceIn(0, tabs.lastIndex)) { tabs.size }
    val tab = tabs[pager.currentPage.coerceIn(0, tabs.lastIndex)]
    val subs = remember { mutableStateMapOf<PTab, Int>() }
    val fmts = remember { mutableStateMapOf<PTab, String>() }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    var showSel by remember { mutableStateOf(false) }
    var showDup by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    var dupItem by remember { mutableStateOf<PickItem?>(null) }
    var viewer by remember { mutableStateOf<ViewerRequest?>(null) }
    var detailRow by remember { mutableStateOf<Pair<Section, ItemRow>?>(null) }
    val phase = rememberShimmerPhase()
    val fly = remember { FlyHost() }

    // built again only when the ticks or the lists change (not on every redraw: thousands of contacts)
    val choice = remember(vm.selection.toMap(), vm.rowsOf(Section.CONTACTS), vm.rowsOf(Section.CALLS), vm.rowsOf(Section.SMS), vm.plan.tier) { dataChoice(vm) }
    val statC = rememberDataStat(vm, Section.CONTACTS, Section.CONTACTS in choice.sections)
    val statK = rememberDataStat(vm, Section.CALLS, Section.CALLS in choice.sections)
    val statS = rememberDataStat(vm, Section.SMS, Section.SMS in choice.sections)
    val stats = mapOf(Section.CONTACTS to statC, Section.CALLS to statK, Section.SMS to statS)
    // one "item" = one file or one person (a person with 10 calls is ONE item; the 10 is shown in brackets)
    val count = lib.selected.size + stats.values.sumOf { it.rows }
    val bytes = lib.selectedBytes + stats.values.sumOf { it.bytes }
    val historyNote = buildString {
        if (statK.history > 0 && Section.CALLS in choice.sections) append("${statK.history.fa()} تماس")
        if (statS.history > 0 && Section.SMS in choice.sections) { if (isNotEmpty()) append("، "); append("${statS.history.fa()} پیامک") }
    }

    LaunchedEffect(vm.plan.tier) { lib.pro = vm.plan.isPro }
    LaunchedEffect(lib.wantsPlan) { if (lib.wantsPlan) { lib.wantsPlan = false; onPaywall(true) } }
    LaunchedEffect(pager.currentPage) { lib.lastTab = pager.currentPage }
    // load the list of the tab that is open (and the next one, so a swipe never meets an empty page)
    LaunchedEffect(pager.settledPage, mediaGranted, lib.version) {
        for (i in intArrayOf(0, 1, -1)) tabs.getOrNull(pager.settledPage + i)?.cat?.let { lib.load(it) }
    }
    LaunchedEffect(mediaGranted) { if (mediaGranted) lib.reloadMedia() }
    // coming back from the system settings (all-files access): index quietly right away
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { lib.preloadAll() }

    val guardLeave = vm.settings.confirmLeave && count > 0
    val tryBack = { if (guardLeave) askLeave = true else onBack() }
    BackHandler(enabled = guardLeave) { askLeave = true }
    // Back closes the top-most thing first (drawer, duplicate list, deep search) — it never leaves the screen
    BackHandler(enabled = dupItem != null) { dupItem = null }
    BackHandler(enabled = showDup) { showDup = false }
    BackHandler(enabled = showSel) { showSel = false }
    BackHandler(enabled = lib.showDeep) { if (lib.deep.running) lib.deep.cancel = true; lib.showDeep = false }

    CompositionLocalProvider(LocalShimmerPhase provides phase, LocalFly provides fly) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                PickHeader(title, count, bytes, historyNote, tryBack, onDeepAll = { lib.runDeepSearch(null) })
                if (!vm.plan.isPro) FreeBanner { onPaywall(true) }
                Box(Modifier.tourTarget("pick_tabs")) {
                    CategoryRail(tabs, pager.currentPage, lib, vm) { i -> scope.launch { pager.animateScrollToPage(i) } }
                }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    beyondViewportPageCount = 1,
                    key = { tabs[it].name }
                ) { page ->
                    val t = tabs[page]
                    CompositionLocalProvider(LocalPalette provides p.tinted(t.color)) {
                    TabPage(
                        tab = t, sub = subs[t] ?: 0, fmt = fmts[t].orEmpty(),
                        lib = lib, vm = vm, mediaGranted = mediaGranted, dataGranted = dataGranted, expanded = expanded,
                        onSub = { subs[t] = it }, onFmt = { fmts[t] = it },
                        onView = { list, idx -> viewer = ViewerRequest(list, idx) },
                        onDetail = { sec, r -> detailRow = sec to r },
                        onPaywall = onPaywall, onNeedMedia = onNeedMedia, onNeedData = onNeedData,
                        onDup = { dupItem = it }, onDupList = { showDup = true }
                    )
                    }
                }
            }

            // floating selection bar
            AnimatedVisibility(
                visible = count > 0,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(320)) { it } + fadeIn(tween(220)),
                exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(160))
            ) {
                Box(Modifier.tourTarget("pick_bar")) {
                    SelectionBar(count, bytes, historyNote, kindBadges(lib, choice), nextLabel, nextIcon, onOpen = { showSel = true }, onNext = onNext)
                }
            }

            // the sliding drawer with everything that is selected
            AnimatedVisibility(visible = showSel, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showSel = false }
                )
            }
            AnimatedVisibility(
                visible = showSel,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(0.85f, 380f)) { it } + fadeIn(tween(160)),
                exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(160))
            ) {
                SelectedSheet(
                    lib, vm, choice, stats, count, bytes, historyNote,
                    onPreviewFile = { viewer = ViewerRequest(listOf(it), 0) },
                    onPreviewRow = { s, r -> detailRow = s to r },
                    onClose = { showSel = false }
                )
            }

            // list of all identical files: original + every copy
            AnimatedVisibility(
                visible = showDup,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(300)) { it } + fadeIn(),
                exit = slideOutVertically(tween(240)) { it } + fadeOut()
            ) { DuplicatesSheet(lib, onClose = { showDup = false }) }

            // the flight uses absolute screen coordinates, so this layer must be left-to-right in Persian too
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { FlyLayer(fly) }
        }
    }

    if (askLeave) AppDialog({ askLeave = false }) {
        Column(Modifier.padding(22.dp)) {
            Text("خروج از انتخاب؟", style = Ty.h2, color = pal.text)
            Spacer(Modifier.height(6.dp))
            Text("${count.fa()} مورد انتخاب کرده‌اید؛ با خروج، انتخاب‌ها پاک نمی‌شوند ولی به صفحه‌ی قبل می‌روید.", style = Ty.small, color = pal.textDim)
            Spacer(Modifier.height(14.dp))
            GradientButton("ماندن و ادامه", { askLeave = false }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            SoftButton("خروج", { askLeave = false; onBack() }, Modifier.fillMaxWidth())
        }
    }
    viewer?.let { v ->
        ItemViewerDialog(
            items = v.items, startIndex = v.index,
            isSelected = { lib.isSelected(it.id) }, onToggle = { lib.toggle(it) },
            onClose = { viewer = null }
        )
    }
    detailRow?.let { (sec, r) -> RowDetailDialog(vm, sec, r) { detailRow = null } }
    dupItem?.let { d -> DuplicateInfoDialog(lib, d, onClose = { dupItem = null }, onShowAll = { dupItem = null; showDup = true }) }

    if (lib.showDeep) {
        DeepSearchOverlay(
            lib.deep,
            if (lib.deep.scope == null) "جستجوی عمیق کلی" else "جستجوی عمیق ${tabs.firstOrNull { it.cat == lib.deep.scope }?.title ?: ""}",
            if (lib.deep.scope == null) "همه‌ی پوشه‌ها، پوشه‌های مخفی و پیام‌رسان‌ها (تلگرام، ایتا، واتساپ…) بررسی می‌شود"
            else "فقط فایل‌های همین بخش پیدا می‌شود؛ بخش‌های دیگر دست نمی‌خورد",
            onCancel = { lib.deep.cancel = true },
            onClose = { lib.showDeep = false },
            onAllFiles = onAllFiles,
            onRetry = { lib.runDeepSearch(lib.deep.scope) },
            onUpgrade = { lib.showDeep = false; onPaywall(true) }
        )
    }
}

/** One round badge per KIND of thing selected (files by category, and contacts / calls / messages). */
private class KindBadge(val icon: ImageVector, val color: Color, val sample: PickItem?)

private fun kindBadges(lib: LibraryViewModel, choice: DataChoice): List<KindBadge> = buildList {
    choice.sections.forEach { add(KindBadge(secIcon(it), secColor(it), null)) }
    lib.selected.groupBy { it.cat }.forEach { (cat, l) -> add(KindBadge(catIcon(cat), catColor(cat), l.last())) }
}

// ------------------------------------------------------------------------------------------ header + rail

@Composable
private fun PickHeader(title: String, count: Int, bytes: Long, historyNote: String, onBack: () -> Unit, onDeepAll: () -> Unit) {
    val p = pal
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BackButton(onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.title, color = p.text, maxLines = 1)
            Text(
                if (count == 0) "موارد دلخواه را لمس کنید"
                else "${count.fa()} مورد انتخاب‌شده" + (if (bytes > 0) " • ${formatSize(bytes)}" else "") + (if (historyNote.isNotEmpty()) " (${historyNote})" else ""),
                style = Ty.small, color = if (count == 0) p.textDim else p.g1, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(p.g1.copy(alpha = 0.14f)).border(1.dp, p.g1.copy(alpha = 0.5f), RoundedCornerShape(50))
                .bounceClick(onClick = onDeepAll).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, null, tint = p.g1, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
            Text("جستجوی عمیق کلی", style = Ty.smallM, color = p.g1, maxLines = 1, softWrap = false)
        }
        Spacer(Modifier.width(8.dp))
        TourHelp("pick", { pickSteps() })
    }
}

/** Slim strip for the free plan: what is limited, one tap to the plans. */
@Composable
private fun FreeBanner(onClick: () -> Unit) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val k = rememberLoop(2600, reverse = true, enabled = anim, from = 0f, to = 1f)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(p.g1.copy(alpha = 0.16f + 0.10f * k.value), p.g2.copy(alpha = 0.10f))))
            .border(1.dp, p.g1.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .bounceClick(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Lock, null, tint = p.g1, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("نسخه‌ی رایگان: تا ${Config.FREE_SEND_FILES.fa()} فایل در هر ارسال؛ با پریمیوم همه‌چیز باز می‌شود", style = Ty.small, color = p.text, modifier = Modifier.weight(1f), maxLines = 2)
        Text("نامحدود شو", style = Ty.smallM, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(50)).background(p.brush).padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

internal fun pickSteps() = listOf(
    TourStep("pick_tabs", "دسته‌ها", "عکس‌ها، ویدیوها، موزیک، اسناد، برنامه‌ها، فایل‌ها و مخاطبین هر کدام یک دسته‌اند. روی دسته بزنید یا صفحه را به چپ و راست بکشید.", Icons.Rounded.Folder),
    TourStep("pick_all", "انتخاب همه", "این کارت همیشه بالای لیست می‌ماند، حتی وقتی پایین می‌روید. با یک لمس همه‌ی این دسته انتخاب می‌شود؛ هر عکس یا فایل را هم می‌توانید جدا لمس کنید.", Icons.Rounded.Check),
    TourStep("pick_tools", "جستجوی عمیق و تکراری‌ها", "جستجوی عمیق فایل‌های پنهان و تلگرام و ایتا را پیدا می‌کند. تشخیص تکراری‌ها فایل‌های هم‌شکل را نشان می‌دهد تا یک نسخه‌شان را بفرستید.", Icons.Rounded.Search),
    TourStep("pick_bar", "نوار انتخاب", "بعد از انتخاب، نوار پایین تعداد و حجم را نشان می‌دهد. آن را بزنید تا فهرست انتخاب‌ها را ببینید و ارسال را شروع کنید.", Icons.Rounded.Backup)
)

@Composable
private fun CategoryRail(tabs: List<PTab>, current: Int, lib: LibraryViewModel, vm: MainViewModel, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(current) { state.animateScrollToItem((current - 1).coerceAtLeast(0)) }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(tabs.size) { i ->
            val t = tabs[i]
            val n = if (t.cat != null) lib.selected.count { it.cat == t.cat } else t.sec?.let { (vm.selection[it]?.size ?: 0) } ?: 0
            CategoryTile(t, on = i == current, selectedCount = n) { onSelect(i) }
        }
    }
}

@Composable
private fun CategoryTile(t: PTab, on: Boolean, selectedCount: Int, onClick: () -> Unit) {
    val p = pal
    val scale by animateFloatAsState(if (on) 1f else 0.94f, spring(0.7f, 420f), label = "tileScale")
    val fill by animateFloatAsState(if (on) 1f else 0f, tween(260), label = "tileFill")
    val shape = RoundedCornerShape(22.dp)
    Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) {
        Column(
            Modifier.width(78.dp).clip(shape)
                .background(p.card)
                .background(Brush.linearGradient(listOf(t.color.copy(alpha = 0.95f * fill), t.color.copy(alpha = 0.62f * fill))))
                .border(1.dp, if (on) Color.Transparent else p.stroke, shape)
                .bounceClick(onClick = onClick)
                .padding(vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(if (on) Color.White.copy(alpha = 0.22f) else t.color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Icon(t.icon, null, tint = if (on) Color.White else t.color, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.height(6.dp))
            Text(t.title, style = Ty.smallM, color = if (on) Color.White else p.text, maxLines = 1)
        }
        if (selectedCount > 0) {
            Text(
                selectedCount.fa(), style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = Color.White,
                modifier = Modifier.align(Alignment.TopStart).offset(x = (-2).dp, y = (-2).dp)
                    .clip(RoundedCornerShape(50)).background(p.success).padding(horizontal = 7.dp, vertical = 1.dp)
            )
        }
    }
}

// --------------------------------------------------------------------------------------------- select all card

/** The big "select everything of this tab" card — at the TOP of every tab (files and data alike). */
@Composable
private fun SelectAllCard(icon: ImageVector, title: String, sub: String, on: Boolean, accent: Color, locked: Boolean = false, onClick: () -> Unit) {
    val p = pal
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(p.card)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = if (on) 0.40f else 0.26f), accent.copy(alpha = 0.10f))))
            .border(1.dp, if (on) accent else accent.copy(alpha = 0.35f), shape)
            .bounceClick(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlowIcon(icon, accent, accent.copy(alpha = 0.65f), 42.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, style = Ty.small, color = p.textDim)
        }
        FancyCheck(on && !locked, onClick, locked = locked)
    }
}

// --------------------------------------------------------------------------------------------- one page

@Composable
private fun TabPage(
    tab: PTab, sub: Int, fmt: String,
    lib: LibraryViewModel, vm: MainViewModel,
    mediaGranted: Boolean, dataGranted: (Section) -> Boolean,
    expanded: MutableMap<String, Boolean>,
    onSub: (Int) -> Unit, onFmt: (String) -> Unit,
    onView: (List<PickItem>, Int) -> Unit,
    onDetail: (Section, ItemRow) -> Unit,
    onPaywall: (Boolean) -> Unit, onNeedMedia: () -> Unit, onNeedData: (Section) -> Unit,
    onDup: (PickItem) -> Unit, onDupList: () -> Unit
) {
    val p = pal
    val ctx = LocalContext.current
    val fly = LocalFly.current
    val st = vm.settings
    val sec = tab.sec
    if (sec != null) {
        DataTab(vm, sec, dataGranted(sec), { onNeedData(sec) }, onPaywall, tab.color, onDetail = { r -> onDetail(sec, r) }, onPicked = { lib.lastPicked = "sec:${sec.name}" })
        return
    }
    val cat = tab.cat!!
    val tabItems = lib.itemsOf(cat)
    val shown = remember(tab, fmt, lib.version, st.showHidden) {
        val set = Library.FORMAT_GROUPS[cat]?.firstOrNull { it.first == fmt }?.second
        val a = if (set == null) tabItems else tabItems.filter { it.ext in set }
        (if (st.showHidden) a else a.filter { !it.hidden }).distinctBy { it.id }
    }
    val loading = lib.isLoading(cat)
    var showFmt by remember { mutableStateOf(false) }
    val gridPx = remember(st.thumbQuality) { ThumbCache.gridPx(ctx) }

    Column(Modifier.fillMaxSize()) {
        // ---- sub tabs
        val subList = subTabs(tab, st.largeFileMb)
        if (subList.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                subList.forEachIndexed { i, s ->
                    val lk = i > 0 && !vm.plan.isPro
                    SubTab(if (lk) "🔒 " + tr(s) else s, i == sub, tab.color) { if (lk) onPaywall(true) else onSub(i) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        // ---- tools: deep search of THIS section, duplicates, format
        val groups = Library.FORMAT_GROUPS[cat]
        val target = remember(shown, tab, sub, st.largeFileMb) { when {
            tab == PTab.APPS -> shown.filter { (sub == 0) == it.id.startsWith("app:") }
            tab == PTab.FILES && sub == 1 -> shown.filter { Library.isZip(it) }
            tab == PTab.FILES && sub == 2 -> shown.filter { it.size > st.largeFileMb * 1024L * 1024L }
            else -> shown
        } }
        // extra copies cannot be ticked while "one copy" is on, so they do not count for "select all"
        val pickable = remember(target, lib.uniqueOnly, lib.version, lib.hiddenCount) { target.filter { !lib.isDuplicate(it.id) } }
        val allOn = remember(pickable, lib.selectedIds) { pickable.isNotEmpty() && pickable.all { lib.isSelected(it.id) } }
        val pickableSize = remember(pickable) { pickable.sumOf { it.size } }
        Row(
            Modifier.fillMaxWidth().tourTarget("pick_tools").horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            ToolButton(Icons.Rounded.Search, if (lib.deepDone) "جستجوی عمیق این بخش (دوباره)" else "جستجوی عمیق این بخش", false, tab.color, locked = !vm.plan.isPro) { lib.runDeepSearch(cat) }
            ToolButton(
                Icons.Rounded.ContentCopy,
                if (lib.uniqueOnly) "فقط یک نسخه از تکراری‌ها (${lib.hiddenCount.fa()})" else "تشخیص فایل‌های تکراری",
                lib.uniqueOnly, tab.color, locked = !vm.plan.isPro
            ) { if (!vm.plan.isPro) onPaywall(true) else lib.changeUniqueOnly(!lib.uniqueOnly) }
            if (lib.uniqueOnly && lib.hiddenCount > 0) ToolButton(Icons.Rounded.DeleteSweep, "فهرست تکراری‌ها", false, tab.color) { onDupList() }
            if (groups != null) ToolButton(Icons.Rounded.Tune, if (fmt.isEmpty()) "فرمت" else fmt, fmt.isNotEmpty() || showFmt, tab.color, locked = !vm.plan.isPro) { if (vm.plan.isPro) showFmt = !showFmt else onPaywall(true) }
        }
        AnimatedVisibility(visible = showFmt && groups != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SelectChip("همه‌ی فرمت‌ها", fmt.isEmpty()) { onFmt("") }
                groups?.forEach { (label, _) -> SelectChip(label, fmt == label) { onFmt(label) } }
            }
        }
        if (lib.dupBusy) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("بررسی فایل‌های تکراری…", style = Ty.small, color = p.textDim)
                Spacer(Modifier.width(10.dp))
                ShimmerBar(lib.dupProgress, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(8.dp))

        // ---- body
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val needMedia = !mediaGranted && (tab == PTab.PHOTOS || tab == PTab.VIDEOS || tab == PTab.MUSIC)
            if (needMedia && shown.isEmpty()) {
                EmptyBlock(tab.icon, tab.color, "دسترسی به ${tab.title} لازم است",
                    "برنامه فقط فهرست و پیش‌نمایش را روی همین گوشی می‌خواند و چیزی را بدون انتخاب شما جایی نمی‌فرستد.",
                    "اعطای دسترسی", onNeedMedia)
            } else if (loading && shown.isEmpty()) {
                if (isGridTab(tab, sub)) SkeletonGrid() else SkeletonList()
            } else {
                val rows = remember(tab, sub, fmt, lib.version, expanded.toMap(), st.largeFileMb, st.showHidden) { build(tab, sub, shown, expanded, st.largeFileMb) }
                if (rows.isEmpty()) {
                    EmptyBlock(tab.icon, tab.color, "چیزی پیدا نشد",
                        "اگر انتظار داشتید فایل‌هایی (مثلاً از تلگرام یا ایتا) اینجا باشد، «جستجوی عمیق این بخش» را بزنید.",
                        "شروع جستجوی عمیق این بخش") { lib.runDeepSearch(cat) }
                } else {
                    val flat = remember(rows) { rows.mapNotNull { (it as? RCell)?.item ?: (it as? RLine)?.item } }
                    fun open(item: PickItem) {
                        if (!vm.plan.isPro) { onPaywall(true); return }   // preview is premium
                        if (item.cat == PCat.PHOTOS || item.cat == PCat.VIDEOS || item.cat == PCat.MUSIC) {
                            val i = flat.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                            onView(flat, i)
                        } else onView(listOf(item), 0)
                    }
                    /** ticks / unticks an item; a ticked one flies down into the selection bar */
                    fun pick(item: PickItem, from: Offset) {
                        val wasOn = lib.isSelected(item.id)
                        lib.toggle(item)
                        if (!wasOn && lib.isSelected(item.id)) fly?.launch(from, tab.color, tab.icon, item)
                    }
                    val selectAll: @Composable () -> Unit = {
                        SelectAllCard(
                            tab.icon, "همه‌ی ${tab.title} (${pickable.size.fa()})",
                            if (pickable.isEmpty()) "" else formatSize(pickableSize),
                            allOn, tab.color, locked = !vm.plan.isPro
                        ) { lib.setGroup(pickable, !allOn) }
                    }
                    val gridState = rememberLazyGridState()
                    val listState = rememberLazyListState()
                    val isGrid = isGridTab(tab, sub)
                    Box(Modifier.fillMaxSize()) {
                    if (isGrid) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 76.dp, bottom = 130.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(
                                rows, key = { it.k },
                                span = { r -> if (r is RGroup) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                                contentType = { if (it is RGroup) 0 else 1 }
                            ) { r ->
                                when (r) {
                                    is RGroup -> GroupHeader(r, lib, tab.color) { rows.filterIsInstance<RGroup>().forEach { expanded[it.key] = false }; expanded[r.key] = !r.open }
                                    is RCell ->
                                        if (r.item.cat == PCat.APPS) AppTile(r.item, lib.isSelected(r.item.id), lib.isDuplicate(r.item.id), tab.color,
                                            onToggle = { o -> pick(r.item, o) }, onDup = { onDup(r.item) })
                                        else MediaCell(
                                            r.item, lib.isSelected(r.item.id), lib.isDuplicate(r.item.id), tab.color, gridPx, (st.showPaths && vm.plan.isPro),
                                            onToggle = { o -> pick(r.item, o) }, onView = { open(r.item) }, onDup = { onDup(r.item) }
                                        )
                                    else -> Unit
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize(), state = listState,
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 76.dp, bottom = 130.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(rows, key = { it.k }, contentType = { if (it is RGroup) 0 else 1 }) { r ->
                                when (r) {
                                    is RGroup -> GroupHeader(r, lib, tab.color) { rows.filterIsInstance<RGroup>().forEach { expanded[it.key] = false }; expanded[r.key] = !r.open }
                                    is RLine -> LineRow(
                                        r.item, lib.isSelected(r.item.id), lib.isDuplicate(r.item.id), tab.color, (st.showPaths && vm.plan.isPro),
                                        onToggle = { o -> pick(r.item, o) }, onView = { open(r.item) }, onDup = { onDup(r.item) }
                                    )
                                    else -> Unit
                                }
                            }
                        }
                    }
                    // pinned on top while scrolling: the "all photos / videos / music..." card, and under it the current group
                    Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(p.bg)
                        .padding(horizontal = 14.dp).tourTarget("pick_all").padding(bottom = 6.dp)) {
                        selectAll()
                    }
                    }
                }
            }
        }
    }
}

/** Shows the header of the group the list is scrolled into, so the person always knows where they are (and can tick it). */
@Composable
private fun StickyGroup(rows: List<RM>, first: () -> Int, offset: () -> Int, lib: LibraryViewModel, accent: Color, onToggle: (RGroup) -> Unit) {
    val g by remember(rows) {
        derivedStateOf {
            val f = first()
            if (f <= 0 && offset() <= 0) null
            else (rows.subList(0, (f + 1).coerceAtMost(rows.size)).lastOrNull { it is RGroup } as? RGroup)
        }
    }
    g?.let { GroupHeader(it, lib, accent) { onToggle(it) } }
}

@Composable
private fun SubTab(text: String, on: Boolean, accent: Color, onClick: () -> Unit) {
    val p = pal
    val a by animateFloatAsState(if (on) 1f else 0f, tween(240), label = "subTab")
    Text(
        text, style = Ty.smallM, color = if (on) Color.White else p.textDim, maxLines = 1, softWrap = false,
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(p.card)
            .background(accent.copy(alpha = a))
            .bounceClick(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

/** The row buttons of a tab (deep search, duplicates, format): icon medallion + label, glowing gradient when switched on, lock when Pro. */
@Composable
private fun ToolButton(icon: ImageVector, text: String, on: Boolean, accent: Color, locked: Boolean = false, onClick: () -> Unit) {
    val p = pal
    val a by animateFloatAsState(if (on) 1f else 0f, tween(260), label = "toolOn")
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.clip(shape).background(p.card)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.07f + 0.26f * a), accent.copy(alpha = 0.02f + 0.10f * a))))
            .border(1.dp, accent.copy(alpha = 0.28f + 0.6f * a), shape)
            .bounceClick(onClick = onClick).padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.20f + 0.8f * a), accent.copy(alpha = 0.14f + 0.55f * a)))),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = if (on) Color.White else accent, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.width(9.dp))
        Text(text, style = Ty.smallM, color = p.text, maxLines = 1, softWrap = false)
        if (locked) { Spacer(Modifier.width(7.dp)); Icon(Icons.Rounded.Lock, null, tint = accent, modifier = Modifier.size(14.dp)) }
    }
}

@Composable
private fun ToolChip(icon: ImageVector, text: String, on: Boolean, accent: Color, onClick: () -> Unit) {
    val p = pal
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(if (on) accent.copy(alpha = 0.20f) else p.card)
            .border(1.dp, if (on) accent else p.stroke, shape)
            .bounceClick(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (on) accent else p.textDim, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = Ty.smallM, color = if (on) accent else p.text, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun EmptyBlock(icon: ImageVector, color: Color, title: String, text: String, button: String, onClick: () -> Unit) {
    val p = pal
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        GlowIcon(icon, color, color.copy(alpha = 0.6f), 84.dp)
        Spacer(Modifier.height(16.dp))
        Text(title, style = Ty.h2, color = p.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(text, style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        GradientButton(button, onClick, Modifier.fillMaxWidth(0.8f))
    }
}

// ------------------------------------------------------------------------------------------ data tabs

@Composable
private fun DataTab(vm: MainViewModel, sec: Section, granted: Boolean, onNeed: () -> Unit, onPaywall: (Boolean) -> Unit, accent: Color, onDetail: (ItemRow) -> Unit, onPicked: () -> Unit) {
    val p = pal
    val fly = LocalFly.current
    val name = sec.title
    val icon = secIcon(sec)
    if (!vm.plan.isPaid) {
        EmptyBlock(icon, accent, "انتقال $name",
            "انتقال $name ویژه‌ی پریمیوم است. مخاطبین، تماس‌ها و پیامک‌ها ویژه‌ی پریمیوم است.",
            "مشاهده‌ی پلن‌ها") { onPaywall(false) }
        return
    }
    if (!granted) {
        EmptyBlock(icon, accent, "دسترسی به $name لازم است",
            "اطلاعات فقط روی همین گوشی خوانده می‌شود و فقط وقتی «ادامه» را بزنید، رمزنگاری‌شده منتقل می‌شود.",
            "اعطای دسترسی", onNeed)
        return
    }
    val rows = vm.rowsOf(sec)
    if (vm.loading && rows.isEmpty()) { SkeletonList(); return }
    val keys = vm.selection[sec].orEmpty()
    val allOn = remember(rows, keys) { rows.isNotEmpty() && rows.all { it.key in keys } }
    val totalHist = remember(rows) { rows.sumOf { if (sec == Section.CONTACTS) 1 else it.count } }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            val toggleAll = { if (!allOn) onPicked(); vm.setSelection(sec, if (allOn) emptySet() else rows.map { it.key }.toSet()) }
            SelectAllCard(
                icon, "همه‌ی $name (${rows.size.fa()})",
                if (sec == Section.CONTACTS) "" else "${totalHist.fa()} ${histWord(sec)} در تاریخچه‌ی این افراد",
                allOn, accent, onClick = toggleAll
            )
            if (!vm.plan.canSelect) Text("در پلن رایگان همه‌ی مخاطبین با هم منتقل می‌شوند؛ انتخاب تکی با پریمیوم.", style = Ty.small, color = p.textDim, modifier = Modifier.padding(top = 6.dp, start = 6.dp))
        }
        if (vm.plan.canSelect) items(rows, key = { it.key }) { r ->
            val on = r.key in keys
            val pos = remember { FloatArray(2) }
            val tap = {
                vm.toggle(sec, r.key)
                if (!on) { onPicked(); fly?.launch(Offset(pos[0], pos[1]), accent, icon) }
            }
            Row(
                Modifier.fillMaxWidth().trackCenter(pos).clip(RoundedCornerShape(18.dp))
                    .background(if (on) accent.copy(alpha = 0.14f) else p.card)
                    .border(1.dp, if (on) accent.copy(alpha = 0.6f) else p.stroke, RoundedCornerShape(18.dp))
                    .clickable { tap() }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(r.title, 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    // ONE row = one person; the history count is written in brackets: «علی (۱۰ تماس)»
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserText(r.title, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (sec != Section.CONTACTS && r.count > 0) Text(
                            "  (${r.count.fa()} ${histWord(sec)})", style = Ty.small, color = accent, maxLines = 1, softWrap = false
                        )
                    }
                    Text(
                        r.subtitle, style = Ty.small.copy(textDirection = TextDirection.Content), color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                RoundIconButton(Icons.Rounded.Visibility, { onDetail(r) }, 36.dp)
                FancyCheck(on, { tap() })
            }
        }
    }
}

// -------------------------------------------------------------------------------------------- cells

@Composable
private fun GroupHeader(g: RGroup, lib: LibraryViewModel, accent: Color, onToggleOpen: () -> Unit) {
    val p = pal
    val pickable = g.items.filter { !lib.isDuplicate(it.id) }
    val all = pickable.isNotEmpty() && pickable.all { lib.isSelected(it.id) }
    val rot by animateFloatAsState(if (g.open) 0f else -90f, tween(220), label = "groupRot")
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).background(p.card)
            .border(1.dp, p.stroke, RoundedCornerShape(16.dp))
            .clickable(enabled = g.collapsible) { onToggleOpen() }.padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (g.collapsible) {
            Icon(Icons.Rounded.ExpandMore, null, tint = accent, modifier = Modifier.size(22.dp).rotate(rot))
            Spacer(Modifier.width(6.dp))
        }
        Text(g.title, style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(g.items.size.fa(), style = Ty.smallM, color = accent, modifier = Modifier.clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.15f)).padding(horizontal = 9.dp, vertical = 2.dp))
        Spacer(Modifier.width(8.dp))
        FancyCheck(all, { lib.setGroup(pickable, !all) }, locked = !lib.pro)
    }
}

@Composable
private fun MediaCell(
    item: PickItem, selected: Boolean, dup: Boolean, accent: Color, px: Int, showPath: Boolean,
    onToggle: (Offset) -> Unit, onView: () -> Unit, onDup: () -> Unit
) {
    val p = pal
    val pos = remember { FloatArray(2) }
    var pathOpen by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (selected) 0.88f else 1f, spring(0.65f, 520f), label = "cellScale")
    val corner by animateDpAsState(if (selected) 20.dp else 14.dp, tween(200), label = "cellCorner")
    val shape = RoundedCornerShape(corner)
    // the picture, its tick, eye and labels shrink together when selected
    Box(Modifier.fillMaxWidth().aspectRatio(1f).trackCenter(pos).graphicsLayer { scaleX = scale; scaleY = scale }) {
        Box(
            Modifier.fillMaxSize().clip(shape)
                .then(if (selected) Modifier.border(2.5.dp, p.brush, shape) else Modifier)
                .alpha(if (dup) 0.42f else 1f)
                .pointerInput(item.id, dup) {
                    detectTapGestures(
                        onTap = { if (dup) onDup() else onToggle(Offset(pos[0], pos[1])) },
                        onLongPress = { if (!dup) onView() }
                    )
                }
        ) {
            Thumb(item, Modifier.fillMaxSize(), px = px, gray = dup)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), startY = 120f)))
            if (selected) Box(Modifier.fillMaxSize().background(p.g1.copy(alpha = 0.22f)))
        }
        if (dup) {
            // greyed duplicate: cannot be ticked; tap shows which file it copies
            Row(
                Modifier.align(Alignment.Center).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ContentCopy, null, tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text("تکراری", style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = Color.White)
            }
        } else {
            Box(Modifier.align(Alignment.TopEnd).padding(7.dp)) { SelectBadge(selected) }
            Box(
                Modifier.align(Alignment.TopStart).padding(6.dp).size(26.dp).clip(CircleShape).clickable { onView() },
                contentAlignment = Alignment.Center
            ) {
                // no background: a thin dark copy under the white eye keeps it visible on bright pictures
                Icon(Icons.Rounded.Visibility, null, tint = Color.Black.copy(alpha = 0.55f), modifier = Modifier.offset(y = 1.dp).size(19.dp))
                Icon(Icons.Rounded.Visibility, null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }
        if (item.cat == PCat.VIDEOS && !dup) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
        }
        // the folder under the picture; tap = the full address opens inside the cell
        if (showPath && !dup) {
            Row(
                Modifier.align(Alignment.BottomStart).padding(start = 5.dp, bottom = 5.dp, end = if (item.cat == PCat.VIDEOS) 30.dp else 5.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).clickable { pathOpen = !pathOpen }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.LocationOn, null, tint = Color.White, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(2.dp))
                Text(
                    item.folder, style = Ty.small.copy(fontSize = 9.sp, lineHeight = 12.sp, textDirection = TextDirection.Ltr), color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        AnimatedVisibility(
            pathOpen && !dup, modifier = Modifier.align(Alignment.BottomCenter),
            enter = expandVertically(tween(260), expandFrom = Alignment.Bottom) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(200), shrinkTowards = Alignment.Bottom) + fadeOut(tween(140))
        ) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.78f)).clickable { pathOpen = false }.padding(6.dp)
            ) { PathCrumbs(item.path, accent, onDark = true) }
        }
    }
}

@Composable
private fun SelectBadge(on: Boolean) {
    val p = pal
    val s by animateFloatAsState(if (on) 1f else 0f, spring(0.5f, 460f), label = "badge")
    Box(
        Modifier.size(24.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
            .border(1.8.dp, Color.White.copy(alpha = 0.9f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { scaleX = s; scaleY = s; alpha = s.coerceIn(0f, 1f) }.background(p.brush), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun AppTile(item: PickItem, selected: Boolean, dup: Boolean, accent: Color, onToggle: (Offset) -> Unit, onDup: () -> Unit) {
    val p = pal
    val pos = remember { FloatArray(2) }
    val scale by animateFloatAsState(if (selected) 0.94f else 1f, spring(0.65f, 520f), label = "appScale")
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().trackCenter(pos).graphicsLayer { scaleX = scale; scaleY = scale }.alpha(if (dup) 0.42f else 1f)) {
        Column(
            Modifier.fillMaxWidth().clip(shape)
                .background(if (selected) p.g1.copy(alpha = 0.16f) else p.card)
                .border(if (selected) 2.dp else 1.dp, if (selected) p.g1 else p.stroke, shape)
                .bounceClick { if (dup) onDup() else onToggle(Offset(pos[0], pos[1])) }.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Thumb(item, Modifier.size(54.dp).clip(RoundedCornerShape(15.dp)), px = 128, gray = dup)
            Spacer(Modifier.height(8.dp))
            UserText(item.name.removeSuffix(".apk"), style = Ty.smallM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatSize(item.size), style = Ty.small.copy(fontSize = 10.sp), color = p.textDim, maxLines = 1)
        }
        if (!dup) Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { SelectBadge(selected) }
    }
}

@Composable
private fun LineRow(
    item: PickItem, selected: Boolean, dup: Boolean, accent: Color, showPath: Boolean,
    onToggle: (Offset) -> Unit, onView: () -> Unit, onDup: () -> Unit
) {
    val p = pal
    val pos = remember { FloatArray(2) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().trackCenter(pos).clip(shape).alpha(if (dup) 0.45f else 1f)
            .background(if (selected) accent.copy(alpha = 0.13f) else p.card)
            .border(1.dp, if (selected) accent.copy(alpha = 0.6f) else p.stroke, shape)
            .clickable { if (dup) onDup() else onToggle(Offset(pos[0], pos[1])) }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumb(item, Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)), px = 128, gray = dup)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            UserText(item.name, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = buildString {
                if (item.artist.isNotEmpty()) append(item.artist).append(" • ")
                append(formatSize(item.size))
                if (!showPath || item.id.startsWith("app:")) append(" • ").append(item.folder)
            }
            Text(sub, style = Ty.small, color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (showPath && !item.id.startsWith("app:")) PathLine(item, if (dup) p.textDim else accent)
        }
        if (dup) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(p.textDim.copy(alpha = 0.2f)).padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ContentCopy, null, tint = p.textDim, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text("تکراری", style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = p.textDim)
            }
        } else {
            RoundIconButton(Icons.Rounded.Visibility, { onView() }, 36.dp)
            FancyCheck(selected, { onToggle(Offset(pos[0], pos[1])) })
        }
    }
}

// ------------------------------------------------------------------------------- floating bar + drawer

@Composable
private fun SelectionBar(
    count: Int, bytes: Long, historyNote: String, kinds: List<KindBadge>,
    label: String, icon: ImageVector, onOpen: () -> Unit, onNext: () -> Unit
) {
    val p = pal
    val fly = LocalFly.current
    val shape = RoundedCornerShape(30.dp)
    val pulse = remember { Animatable(1f) }
    // every time a picture lands in the bar, the bar "swallows" it with a little bump
    LaunchedEffect(fly?.bump) {
        if ((fly?.bump ?: 0) > 0) { pulse.animateTo(1.06f, tween(90)); pulse.animateTo(1f, spring(0.45f, 500f)) }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = navBottom() + 12.dp)
            .graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape).background(p.card).border(1.dp, p.stroke, shape)
            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).clickable { onOpen() }.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val shownKinds = kinds.take(4)
            if (shownKinds.isNotEmpty()) {
                Box(
                    Modifier.width((34 + 20 * (shownKinds.size - 1) + if (kinds.size > 4) 22 else 0).dp).height(34.dp)
                        .onGloballyPositioned { c ->
                            val o = c.positionInRoot()
                            fly?.target = Offset(o.x + c.size.width / 2f, o.y + c.size.height / 2f)
                        }
                ) {
                    shownKinds.forEachIndexed { i, k ->
                        Box(
                            Modifier.offset(x = (20 * i).dp).size(34.dp).clip(CircleShape).background(k.color).border(2.dp, p.card, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (k.sample != null && hasThumb(k.sample)) Thumb(k.sample, Modifier.fillMaxSize(), px = 96)
                            else Icon(k.icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (kinds.size > 4) Text(
                        "+${(kinds.size - 4).fa()}", style = Ty.small.copy(fontSize = 10.sp), color = p.text,
                        modifier = Modifier.offset(x = (20 * shownKinds.size + 4).dp).align(Alignment.CenterStart)
                    )
                }
                Spacer(Modifier.width(10.dp))
            }
            Column {
                AnimatedContent(
                    targetState = count,
                    transitionSpec = { (slideInVertically(tween(220)) { it } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(200)) { -it } + fadeOut(tween(140))) },
                    label = "barCount"
                ) { c -> Text("${c.fa()} مورد", style = Ty.bodyM, color = p.text, maxLines = 1) }
                val sub = buildString {
                    if (bytes > 0) append(formatSize(bytes))
                    if (historyNote.isNotEmpty()) { if (isNotEmpty()) append(" • "); append("(").append(historyNote).append(")") }
                }
                if (sub.isNotEmpty()) Text(sub, style = Ty.small, color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.KeyboardArrowUp, null, tint = p.g1)
        }
        GradientButton(label, onNext, icon = icon)
    }
}

private sealed interface SRow { val k: String }
private class SFile(val item: PickItem) : SRow { override val k get() = "f:${item.id}" }
private class SData(val sec: Section, val row: ItemRow) : SRow { override val k get() = "d:${sec.name}:${row.key}" }
private class SNote(val id: String, val text: String) : SRow { override val k get() = "n:$id" }
private class SSection(
    val key: String, val title: String, val icon: ImageVector, val color: Color,
    val count: Int, val bytes: Long, val note: String, val rows: List<SRow>, val removeAll: () -> Unit
)

/**
 * Everything that is selected, in one drawer: a section per kind (with its own icon, count and size), each one
 * foldable (and remembered folded), every file / person with its own size and a preview button. Drag it down to close.
 */
@Composable
private fun SelectedSheet(
    lib: LibraryViewModel, vm: MainViewModel, choice: DataChoice, stats: Map<Section, DataStat>,
    count: Int, totalBytes: Long, historyNote: String,
    onPreviewFile: (PickItem) -> Unit, onPreviewRow: (Section, ItemRow) -> Unit, onClose: () -> Unit
) {
    val p = pal
    val scope = rememberCoroutineScope()
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val top = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    val drag = remember { Animatable(0f) }
    val dragState = rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d).coerceAtLeast(0f)) } }

    val secs = remember(lib.selected, vm.selection[Section.CONTACTS], vm.selection[Section.CALLS], vm.selection[Section.SMS], vm.plan.canSelect) {
        buildList {
            for (s in Section.values()) {
                if (s !in choice.sections) continue
                val st = stats[s] ?: continue
                val keys = vm.selectedKeys(s)
                val rows: List<SRow> =
                    if (!vm.plan.canSelect) listOf(SNote("free", "در پلن رایگان همه‌ی مخاطبین با هم منتقل می‌شوند؛ برای انتخاب تکی پریمیوم لازم است."))
                    else vm.rowsOf(s).filter { it.key in keys }.map { SData(s, it) }
                val note = if (s == Section.CONTACTS) "${st.rows.fa()} مخاطب"
                else "${st.rows.fa()} نفر (${st.history.fa()} ${histWord(s)})"
                add(SSection("sec:${s.name}", s.title, secIcon(s), secColor(s), st.rows, st.bytes, note, rows) { vm.setSelection(s, emptySet()) })
            }
            lib.selected.groupBy { it.cat }.entries.sortedBy { it.key.ordinal }.forEach { (cat, list) ->
                add(SSection("cat:${cat.name}", cat.title, catIcon(cat), catColor(cat), list.size, list.sumOf { it.size },
                    "${list.size.fa()} فایل", list.map { SFile(it) }) { lib.removeIds(list.map { it.id }.toSet()) })
            }
        }
    }

    // every time the drawer opens, only the section picked last is open; opening another one closes it
    var openKey by remember { mutableStateOf(secs.firstOrNull { it.key == lib.lastPicked }?.key ?: secs.lastOrNull()?.key) }
    val sheetList = rememberLazyListState()
    LaunchedEffect(openKey) {
        // everything above the open section is a closed header (one row each)
        val i = secs.indexOfFirst { it.key == openKey }
        if (i >= 0) sheetList.scrollToItem(i)
    }

    Column(
        Modifier.fillMaxWidth().heightIn(max = screenH * 0.92f)
            .graphicsLayer { translationY = drag.value }
            .clip(top).background(p.card).border(1.dp, p.stroke, top)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
    ) {
        // the handle + title are the drag zone (the list below keeps its own scrolling)
        Column(
            Modifier.fillMaxWidth().draggable(
                dragState, Orientation.Vertical,
                onDragStopped = { v -> if (drag.value > 140f || v > 1600f) onClose() else drag.animateTo(0f, spring(0.7f, 400f)) }
            ).padding(top = 10.dp)
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(46.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(p.textDim.copy(alpha = 0.45f)))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${count.fa()} مورد انتخاب‌شده", style = Ty.h2, color = p.text)
                    val sub = buildString {
                        if (totalBytes > 0) append("حجم کل ").append(formatSize(totalBytes))
                        if (historyNote.isNotEmpty()) { if (isNotEmpty()) append(" • "); append("(").append(historyNote).append(")") }
                    }
                    if (sub.isNotEmpty()) Text(sub, style = Ty.small, color = p.g1)
                }
                SoftButton("لغو همه", {
                    lib.clearSelection()
                    Section.values().forEach { vm.setSelection(it, emptySet()) }
                    onClose()
                }, compact = true)
                Spacer(Modifier.width(8.dp))
                RoundIconButton(Icons.Rounded.Close, onClose, 36.dp)
            }
            Spacer(Modifier.height(8.dp))
            // overview: one pill per section (tap = fold / unfold it)
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(secs, key = { it.key }) { s ->
                    val folded = openKey != s.key
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(s.color.copy(alpha = if (folded) 0.08f else 0.18f))
                            .border(1.dp, s.color.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable { openKey = if (folded) s.key else null }.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(s.icon, null, tint = s.color, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("${s.count.fa()} • ${formatSize(s.bytes)}", style = Ty.small, color = p.text, maxLines = 1, softWrap = false)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        LazyColumn(
            Modifier.weight(1f, fill = false).padding(horizontal = 14.dp), state = sheetList,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            secs.forEach { s ->
                val folded = openKey != s.key
                item(key = "h:${s.key}") { SheetHeader(s, folded, onToggle = { openKey = if (folded) s.key else null }) }
                if (!folded) items(s.rows, key = { it.k }) { r ->
                    when (r) {
                        is SFile -> SheetFileRow(r.item, s.color, onPreview = { onPreviewFile(r.item) }, onRemove = { lib.removeIds(setOf(r.item.id)) })
                        is SData -> SheetDataRow(r.sec, r.row, s.color, onPreview = { onPreviewRow(r.sec, r.row) }, onRemove = { vm.toggle(r.sec, r.row.key) })
                        is SNote -> Text(r.text, style = Ty.small, color = p.textDim, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
            item { Spacer(Modifier.height(navBottom() + 16.dp)) }
        }
    }
}

@Composable
private fun SheetHeader(s: SSection, folded: Boolean, onToggle: () -> Unit) {
    val p = pal
    val rot by animateFloatAsState(if (folded) -90f else 0f, tween(220), label = "sheetRot")
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(shape).background(s.color.copy(alpha = 0.12f))
            .border(1.dp, s.color.copy(alpha = 0.35f), shape).clickable { onToggle() }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlowIcon(s.icon, s.color, s.color.copy(alpha = 0.65f), 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, style = Ty.bodyM, color = p.text, maxLines = 1)
            Text(s.note + " • " + (if (s.key.startsWith("sec:")) "≈ " else "") + formatSize(s.bytes), style = Ty.small, color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(34.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).clickable { s.removeAll() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.DeleteSweep, null, tint = p.danger, modifier = Modifier.size(21.dp))
        }
        Icon(Icons.Rounded.ExpandMore, null, tint = s.color, modifier = Modifier.size(24.dp).rotate(rot))
    }
}

@Composable
private fun SheetFileRow(item: PickItem, accent: Color, onPreview: () -> Unit, onRemove: () -> Unit) {
    val p = pal
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(220)) }
    Row(
        Modifier.fillMaxWidth().graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 10f }
            .clip(RoundedCornerShape(14.dp)).background(p.cardHigh.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.clip(RoundedCornerShape(11.dp)).clickable { onPreview() }) { Thumb(item, Modifier.size(46.dp), px = 96) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            UserText(item.name, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatSize(item.size) + if (item.id.startsWith("app:")) "" else " • " + shortPath(item.path), style = Ty.small.copy(textDirection = TextDirection.Content), color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        RoundIconButton(Icons.Rounded.Visibility, { onPreview() }, 36.dp)
        RemoveButton(onRemove)
    }
}

@Composable
private fun SheetDataRow(sec: Section, row: ItemRow, accent: Color, onPreview: () -> Unit, onRemove: () -> Unit) {
    val p = pal
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(220)) }
    Row(
        Modifier.fillMaxWidth().graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 10f }
            .clip(RoundedCornerShape(14.dp)).background(p.cardHigh.copy(alpha = 0.6f)).clickable { onPreview() }.padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(row.title, 42.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserText(row.title, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (sec != Section.CONTACTS && row.count > 0) Text("  (${row.count.fa()} ${histWord(sec)})", style = Ty.small, color = accent, maxLines = 1, softWrap = false)
            }
            // the exact number, and the size of this person's part of the export
            Text(
                row.subtitle + "  •  ≈ " + formatSize(estBytes(sec, row)),
                style = Ty.small.copy(textDirection = TextDirection.Content), color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        RoundIconButton(Icons.Rounded.Visibility, { onPreview() }, 36.dp)
        RemoveButton(onRemove)
    }
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    Box(Modifier.size(36.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.RemoveCircleOutline, null, tint = pal.danger, modifier = Modifier.size(24.dp))
    }
}

// ------------------------------------------------------------------------------------------ duplicates

/** One file as a card: picture, name, size, date and its full address as steps. */
@Composable
private fun DupFileCard(tag: String, tagColor: Color, item: PickItem, gray: Boolean) {
    val p = pal
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tagColor.copy(alpha = 0.08f))
            .border(1.dp, tagColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(item, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)), px = 128, gray = gray)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                UserText(item.name, style = Ty.bodyM, color = if (gray) p.textDim else p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatSize(item.size) + " • " + formatDate(item.date), style = Ty.small, color = p.textDim)
            }
            Text(
                tag, style = Ty.smallM, color = tagColor, maxLines = 1, softWrap = false,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(tagColor.copy(alpha = 0.16f)).padding(horizontal = 9.dp, vertical = 2.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        PathCrumbs(item.path, tagColor)
    }
}

@Composable
private fun DuplicatesSheet(lib: LibraryViewModel, onClose: () -> Unit) {
    val p = pal
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val top = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    val groups = lib.dupGroups()
    Column(
        Modifier.fillMaxWidth().height(screenH * 0.86f).clip(top).background(p.card).border(1.dp, p.stroke, top)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }.padding(top = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            GlowIcon(Icons.Rounded.ContentCopy, Color(0xFF64748B), Color(0xFF94A3B8), 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("فایل‌های تکراری", style = Ty.h2, color = p.text)
                Text("${groups.size.fa()} گروه • ${lib.hiddenCount.fa()} کپی اضافه", style = Ty.small, color = p.textDim)
            }
            RoundIconButton(Icons.Rounded.Close, onClose, 36.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "برای هر گروه، «اصل» همان نسخه‌ی قدیمی‌تر است و فقط آن قابل انتخاب است. کپی‌ها خاکستری و غیرفعال‌اند؛ برای انتخاب‌شان حالت «فقط یک نسخه» را خاموش کنید.",
            style = Ty.small, color = p.textDim, modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        if (groups.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(if (lib.dupBusy) "در حال بررسی…" else "فایل تکراری پیدا نشد", style = Ty.body, color = p.textDim)
            }
        } else LazyColumn(
            Modifier.weight(1f).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(groups, key = { it.original.id }) { g ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.cardHigh.copy(alpha = 0.5f)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DupFileCard("اصل", p.success, g.original, gray = false)
                    g.copies.forEachIndexed { i, c -> DupFileCard("تکراری ${(i + 1).fa()}", p.textDim, c, gray = true) }
                }
            }
            item { Spacer(Modifier.height(navBottom() + 16.dp)) }
        }
    }
}

@Composable
private fun DuplicateInfoDialog(lib: LibraryViewModel, d: PickItem, onClose: () -> Unit, onShowAll: () -> Unit) {
    val p = pal
    val orig = lib.originalOf(d.id)
    AppDialog(onClose) {
        Column(Modifier.padding(20.dp)) {
            Text("این فایل تکراری است", style = Ty.h2, color = p.text)
            Spacer(Modifier.height(4.dp))
            Text("محتوای آن دقیقاً با فایل زیر یکی است؛ برای جلوگیری از انتقال دوباره، فقط «اصل» قابل انتخاب است.", style = Ty.small, color = p.textDim)
            Spacer(Modifier.height(12.dp))
            if (orig != null) { DupFileCard("اصل", p.success, orig, gray = false); Spacer(Modifier.height(8.dp)) }
            DupFileCard("تکراری", p.textDim, d, gray = true)
            Spacer(Modifier.height(14.dp))
            GradientButton("فهرست همه‌ی تکراری‌ها", onShowAll, Modifier.fillMaxWidth(), icon = Icons.Rounded.DeleteSweep)
            Spacer(Modifier.height(8.dp))
            SoftButton("انتخاب همین کپی (خاموش کردن حالت یک‌نسخه)", { lib.changeUniqueOnly(false); onClose() }, Modifier.fillMaxWidth(), compact = true)
            Spacer(Modifier.height(6.dp))
            SoftButton("بستن", onClose, Modifier.fillMaxWidth(), compact = true)
        }
    }
}
