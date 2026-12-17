package com.example.phonebackuppro

import android.content.Context
import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.util.LruCache
import android.util.Size
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

private fun subTabs(t: PTab): List<String> = when (t) {
    PTab.PHOTOS, PTab.VIDEOS -> listOf("اخیر", "پوشه‌ها")
    PTab.MUSIC -> listOf("آهنگ‌ها", "هنرمندان", "آلبوم‌ها", "پوشه‌ها")
    PTab.DOCS -> listOf("اخیر", "پوشه‌ها")
    PTab.APPS -> listOf("نصب‌شده", "نصب‌نشده (APK)")
    PTab.FILES -> listOf("همه", "فشرده", "بزرگ‌تر از ۵۰ مگابایت", "پوشه‌ها")
    else -> emptyList()
}

// ------------------------------------------------------------------------------------------ thumbnails

internal object ThumbCache {
    val cache = object : LruCache<String, Bitmap>(((Runtime.getRuntime().maxMemory() / 8).coerceAtMost(96L * 1024 * 1024)).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun peek(it: PickItem, px: Int): Bitmap? = cache.get(it.id + "@" + px)

    /** Any already-decoded size of this item (used as an instant blurry preview while the big one loads). */
    fun peekAny(it: PickItem): Bitmap? = peek(it, 256) ?: peek(it, 384) ?: peek(it, 128) ?: peek(it, 96)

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

/** Thumbnail with a shimmering skeleton while it loads and a soft fade-in when it arrives. */
@Composable
fun Thumb(item: PickItem, modifier: Modifier = Modifier, px: Int = 256) {
    val ctx = LocalContext.current
    val p = pal
    val phase = LocalShimmerPhase.current
    val thumbable = hasThumb(item)
    val cached = remember(item.id, px) { if (thumbable) ThumbCache.peek(item, px)?.asImageBitmap() else null }
    var failed by remember(item.id, px) { mutableStateOf(false) }
    val bmp by produceState<ImageBitmap?>(cached, item.id, px) {
        if (thumbable && value == null) {
            val b = withContext(Dispatchers.IO) { ThumbCache.load(ctx, item, px)?.asImageBitmap() }
            if (b == null) failed = true else value = b
        }
    }
    val alpha by animateFloatAsState(if (bmp != null) 1f else 0f, tween(if (cached != null) 0 else 260), label = "thumbAlpha")
    val b = bmp
    val tint = extColor(item.ext, catColor(item.cat))
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            b != null -> Image(b, null, Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }, contentScale = if (item.cat == PCat.APPS) ContentScale.Fit else ContentScale.Crop)
            thumbable && !failed -> Box(Modifier.fillMaxSize().skeleton(phase, 0.dp))
            thumbable -> Box(Modifier.fillMaxSize().background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(extIcon(item.ext), null, tint = tint, modifier = Modifier.size(26.dp))
            }
            else -> FileBadge(item, Modifier.fillMaxSize())
        }
    }
}

/** Coloured tile with the extension (PDF, ZIP...) for files that have no picture. */
@Composable
private fun FileBadge(item: PickItem, modifier: Modifier = Modifier) {
    val c = extColor(item.ext, catColor(item.cat))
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

private fun build(tab: PTab, sub: Int, all: List<PickItem>, expanded: Map<String, Boolean>): List<RM> {
    val grid = isGridTab(tab, sub)
    fun body(l: List<PickItem>): List<RM> = if (grid) l.map { RCell(it) } else l.map { RLine(it) }
    val out = ArrayList<RM>()
    fun folders(list: List<PickItem>) {
        for ((f, l) in list.groupBy { it.folder }.entries.sortedByDescending { it.value.size }) {
            val key = "${tab.name}/f/$f"
            val open = expanded[key] == true
            out.add(RGroup(key, f, l, true, open))
            if (open) out.addAll(body(l.sortedByDescending { it.date }))
        }
    }
    fun byDay(list: List<PickItem>) {
        for ((d, l) in list.sortedByDescending { it.date }.groupBy { formatDate(it.date) }) {
            val key = "${tab.name}/d/$d"
            val open = expanded[key] != false
            out.add(RGroup(key, d, l, true, open))
            if (open) out.addAll(body(l))
        }
    }
    fun byKey(list: List<PickItem>, name: (PickItem) -> String) {
        for ((k, l) in list.groupBy { name(it).ifEmpty { "نامشخص" } }.entries.sortedBy { it.key.lowercase() }) {
            val key = "${tab.name}/k/$sub/$k"
            val open = expanded[key] == true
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
            2 -> all.filter { it.size > 50L * 1024 * 1024 }.sortedByDescending { it.size }.forEach { out.add(RLine(it)) }
            else -> folders(all)
        }
        else -> Unit
    }
    return out
}

// --------------------------------------------------------------------------------------------- screen

/** What the user chose in the data tabs (contacts / calls / SMS). */
class DataChoice(val sections: Set<Section>, val keys: Set<String>?)

fun dataChoice(vm: MainViewModel): DataChoice {
    val secs = Section.values().filter {
        !vm.selection[it].isNullOrEmpty() && vm.rowsOf(it).isNotEmpty() && (it == Section.CONTACTS || vm.plan.isPaid)
    }.toSet()
    // free users always move ALL contacts; paid users move exactly the rows they ticked
    val keys = if (vm.plan.canSelect) secs.flatMap { vm.selection[it].orEmpty() }.toSet() else null
    return DataChoice(secs, keys)
}

private class ViewerRequest(val items: List<PickItem>, val index: Int)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickScreen(
    lib: LibraryViewModel,
    vm: MainViewModel,
    advanced: Boolean,
    title: String,
    nextLabel: String,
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
    val pager = rememberPagerState { tabs.size }
    val tab = tabs[pager.currentPage.coerceIn(0, tabs.lastIndex)]
    val subs = remember { mutableStateMapOf<PTab, Int>() }
    val fmts = remember { mutableStateMapOf<PTab, String>() }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    var showSel by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<ViewerRequest?>(null) }
    var detailRow by remember { mutableStateOf<Pair<Section, ItemRow>?>(null) }
    val phase = rememberShimmerPhase()

    val choice = dataChoice(vm)
    val dataCount = choice.sections.sumOf { vm.exportCount(it) }
    val count = lib.selected.size + dataCount
    val bytes = lib.selectedBytes

    // load the list of the tab that is open (and the next one, so a swipe never meets an empty page)
    LaunchedEffect(pager.currentPage, mediaGranted, lib.version) {
        tab.cat?.let { lib.load(it) }
        tabs.getOrNull(pager.currentPage + 1)?.cat?.let { lib.load(it) }
    }
    LaunchedEffect(mediaGranted) { if (mediaGranted) lib.reloadMedia() }

    CompositionLocalProvider(LocalShimmerPhase provides phase) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                PickHeader(title, count, bytes, onBack)
                CategoryRail(tabs, pager.currentPage, lib, vm) { i -> scope.launch { pager.animateScrollToPage(i) } }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    beyondViewportPageCount = 0,
                    key = { tabs[it].name }
                ) { page ->
                    val t = tabs[page]
                    TabPage(
                        tab = t, sub = subs[t] ?: 0, fmt = fmts[t].orEmpty(),
                        lib = lib, vm = vm, mediaGranted = mediaGranted, dataGranted = dataGranted, expanded = expanded,
                        onSub = { subs[t] = it }, onFmt = { fmts[t] = it },
                        onView = { list, idx -> viewer = ViewerRequest(list, idx) },
                        onDetail = { sec, r -> detailRow = sec to r },
                        onPaywall = onPaywall, onNeedMedia = onNeedMedia, onNeedData = onNeedData
                    )
                }
            }

            // floating selection bar
            AnimatedVisibility(
                visible = count > 0,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(320)) { it } + fadeIn(tween(220)),
                exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(160))
            ) {
                SelectionBar(count, bytes, lib.selected, nextLabel, onOpen = { showSel = true }, onNext = onNext)
            }

            // the sliding list of everything that is selected
            AnimatedVisibility(visible = showSel, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showSel = false }
                )
            }
            AnimatedVisibility(
                visible = showSel,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(300)) { it } + fadeIn(),
                exit = slideOutVertically(tween(240)) { it } + fadeOut()
            ) {
                SelectedSheet(lib, vm, choice, count, onClose = { showSel = false })
            }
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

    if (lib.showDeep) {
        DeepSearchOverlay(
            lib.deep, "جستجوی عمیق در گوشی",
            "همه‌ی پوشه‌ها، پوشه‌های مخفی و پیام‌رسان‌ها (تلگرام، ایتا، واتساپ…) بررسی می‌شود",
            onCancel = { lib.deep.cancel = true },
            onClose = { lib.showDeep = false },
            onAllFiles = onAllFiles
        )
    }
}

// ------------------------------------------------------------------------------------------ header + rail

@Composable
private fun PickHeader(title: String, count: Int, bytes: Long, onBack: () -> Unit) {
    val p = pal
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.title, color = p.text, maxLines = 1)
            Text(
                if (count == 0) "موارد دلخواه را لمس کنید" else "${count.fa()} مورد انتخاب‌شده" + (if (bytes > 0) " • ${formatSize(bytes)}" else ""),
                style = Ty.small, color = if (count == 0) p.textDim else p.g1, maxLines = 1
            )
        }
        RoundIconButton(Icons.Rounded.ArrowBack, onBack)
    }
}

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
    onPaywall: (Boolean) -> Unit, onNeedMedia: () -> Unit, onNeedData: (Section) -> Unit
) {
    val p = pal
    val sec = tab.sec
    if (sec != null) {
        DataTab(vm, sec, dataGranted(sec), { onNeedData(sec) }, onPaywall, tab.color) { r -> onDetail(sec, r) }
        return
    }
    val cat = tab.cat!!
    val tabItems = lib.itemsOf(cat)
    val shown = remember(tab, fmt, lib.version, lib.uniqueOnly) {
        val set = Library.FORMAT_GROUPS[cat]?.firstOrNull { it.first == fmt }?.second
        (if (set == null) tabItems else tabItems.filter { it.ext in set }).distinctBy { it.id }
    }
    val loading = lib.isLoading(cat)
    var showFmt by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        // ---- sub tabs
        val subList = subTabs(tab)
        if (subList.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                subList.forEachIndexed { i, s -> SubTab(s, i == sub, tab.color) { onSub(i) } }
            }
            Spacer(Modifier.height(8.dp))
        }
        // ---- tools: deep search, duplicates, format, select all
        val groups = Library.FORMAT_GROUPS[cat]
        val target = when {
            tab == PTab.APPS -> shown.filter { (sub == 0) == it.id.startsWith("app:") }
            tab == PTab.FILES && sub == 1 -> shown.filter { Library.isZip(it) }
            tab == PTab.FILES && sub == 2 -> shown.filter { it.size > 50L * 1024 * 1024 }
            else -> shown
        }
        val allOn = target.isNotEmpty() && target.all { lib.isSelected(it.id) }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            ToolChip(Icons.Rounded.Search, if (lib.deepDone) "جستجوی عمیق دوباره" else "جستجوی عمیق", false, tab.color) { lib.runDeepSearch() }
            ToolChip(
                Icons.Rounded.ContentCopy,
                if (lib.uniqueOnly) "تکراری‌ها پنهان (${lib.hiddenCount.fa()})" else "پنهان کردن تکراری‌ها",
                lib.uniqueOnly, tab.color
            ) { lib.changeUniqueOnly(!lib.uniqueOnly) }
            if (groups != null) ToolChip(Icons.Rounded.Tune, if (fmt.isEmpty()) "فرمت" else fmt, fmt.isNotEmpty() || showFmt, tab.color) { showFmt = !showFmt }
            if (target.isNotEmpty()) ToolChip(Icons.Rounded.DoneAll, if (allOn) "لغو انتخاب همه (${target.size.fa()})" else "انتخاب همه (${target.size.fa()})", allOn, tab.color) { lib.setGroup(target, !allOn) }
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
                val rows = remember(tab, sub, fmt, lib.version, lib.uniqueOnly, expanded.toMap()) { build(tab, sub, shown, expanded) }
                if (rows.isEmpty()) {
                    EmptyBlock(tab.icon, tab.color, "چیزی پیدا نشد",
                        "اگر انتظار داشتید فایل‌هایی (مثلاً از تلگرام یا ایتا) اینجا باشد، «جستجوی عمیق» را بزنید.",
                        "شروع جستجوی عمیق") { lib.runDeepSearch() }
                } else {
                    val flat = remember(rows) { rows.mapNotNull { (it as? RCell)?.item ?: (it as? RLine)?.item } }
                    fun open(item: PickItem) {
                        if (item.cat == PCat.PHOTOS || item.cat == PCat.VIDEOS || item.cat == PCat.MUSIC) {
                            val i = flat.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                            onView(flat, i)
                        } else onView(listOf(item), 0)
                    }
                    if (isGridTab(tab, sub)) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 130.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(
                                rows, key = { it.k },
                                span = { r -> if (r is RGroup) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                                contentType = { if (it is RGroup) 0 else 1 }
                            ) { r ->
                                when (r) {
                                    is RGroup -> GroupHeader(r, lib, tab.color) { expanded[r.key] = !r.open }
                                    is RCell ->
                                        if (r.item.cat == PCat.APPS) AppTile(r.item, lib.isSelected(r.item.id)) { lib.toggle(r.item) }
                                        else MediaCell(r.item, lib.isSelected(r.item.id), onToggle = { lib.toggle(r.item) }, onView = { open(r.item) })
                                    else -> Unit
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 130.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(rows, key = { it.k }, contentType = { if (it is RGroup) 0 else 1 }) { r ->
                                when (r) {
                                    is RGroup -> GroupHeader(r, lib, tab.color) { expanded[r.key] = !r.open }
                                    is RLine -> LineRow(r.item, lib.isSelected(r.item.id), tab.color, onToggle = { lib.toggle(r.item) }, onView = { open(r.item) })
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
    }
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
private fun DataTab(vm: MainViewModel, sec: Section, granted: Boolean, onNeed: () -> Unit, onPaywall: (Boolean) -> Unit, accent: Color, onDetail: (ItemRow) -> Unit) {
    val p = pal
    val name = sec.title
    val icon = when (sec) { Section.CONTACTS -> Icons.Rounded.Contacts; Section.CALLS -> Icons.Rounded.Call; Section.SMS -> Icons.Rounded.Sms }
    if (!granted) {
        EmptyBlock(icon, accent, "دسترسی به $name لازم است",
            "اطلاعات فقط روی همین گوشی خوانده می‌شود و فقط وقتی «ادامه» را بزنید، رمزنگاری‌شده منتقل می‌شود.",
            "اعطای دسترسی", onNeed)
        return
    }
    if (sec != Section.CONTACTS && !vm.plan.isPaid) {
        EmptyBlock(icon, accent, "انتقال $name",
            "انتقال $name ویژه‌ی پلن ساده یا پیشرفته است. در نسخه‌ی رایگان فقط مخاطبین قابل انتقال است.",
            "مشاهده‌ی پلن‌ها") { onPaywall(false) }
        return
    }
    val rows = vm.rowsOf(sec)
    if (vm.loading && rows.isEmpty()) { SkeletonList(); return }
    val keys = vm.selection[sec].orEmpty()
    val allOn = rows.isNotEmpty() && rows.all { it.key in keys }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            val toggleAll = { vm.setSelection(sec, if (allOn) emptySet() else rows.map { it.key }.toSet()) }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.10f))))
                    .bounceClick(onClick = toggleAll).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlowIcon(icon, accent, accent.copy(alpha = 0.65f), 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("همه‌ی $name (${rows.size.fa()})", style = Ty.bodyM, color = p.text)
                    if (!vm.plan.canSelect) Text("در پلن رایگان همه‌ی مخاطبین با هم منتقل می‌شوند؛ انتخاب تکی با پلن ساده/پیشرفته.", style = Ty.small, color = p.textDim)
                }
                FancyCheck(allOn, toggleAll)
            }
        }
        if (vm.plan.canSelect) items(rows, key = { it.key }) { r ->
            val on = r.key in keys
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (on) accent.copy(alpha = 0.14f) else p.card)
                    .border(1.dp, if (on) accent.copy(alpha = 0.6f) else p.stroke, RoundedCornerShape(18.dp))
                    .clickable { vm.toggle(sec, r.key) }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(r.title, 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(r.subtitle, style = Ty.small, color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).clickable { onDetail(r) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Info, null, tint = p.textDim, modifier = Modifier.size(20.dp))
                }
                FancyCheck(on, { vm.toggle(sec, r.key) })
            }
        }
    }
}

// -------------------------------------------------------------------------------------------- cells

@Composable
private fun GroupHeader(g: RGroup, lib: LibraryViewModel, accent: Color, onToggleOpen: () -> Unit) {
    val p = pal
    val all = g.items.isNotEmpty() && g.items.all { lib.isSelected(it.id) }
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
        FancyCheck(all, { lib.setGroup(g.items, !all) })
    }
}

@Composable
private fun MediaCell(item: PickItem, selected: Boolean, onToggle: () -> Unit, onView: () -> Unit) {
    val p = pal
    val scale by animateFloatAsState(if (selected) 0.88f else 1f, spring(0.65f, 520f), label = "cellScale")
    val corner by animateDpAsState(if (selected) 20.dp else 14.dp, tween(200), label = "cellCorner")
    val shape = RoundedCornerShape(corner)
    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
                .then(if (selected) Modifier.border(2.5.dp, p.brush, shape) else Modifier)
                .pointerInput(item.id) { detectTapGestures(onTap = { onToggle() }, onLongPress = { onView() }) }
        ) {
            Thumb(item, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.40f)), startY = 120f)))
            if (item.cat == PCat.VIDEOS) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(6.dp).size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
            }
            if (selected) Box(Modifier.fillMaxSize().background(p.g1.copy(alpha = 0.22f)))
        }
        Box(Modifier.align(Alignment.TopEnd).padding(7.dp)) { SelectBadge(selected) }
        Box(
            Modifier.align(Alignment.BottomStart).padding(6.dp).size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).clickable { onView() },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Visibility, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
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
private fun AppTile(item: PickItem, selected: Boolean, onToggle: () -> Unit) {
    val p = pal
    val scale by animateFloatAsState(if (selected) 0.94f else 1f, spring(0.65f, 520f), label = "appScale")
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }) {
        Column(
            Modifier.fillMaxWidth().clip(shape)
                .background(if (selected) p.g1.copy(alpha = 0.16f) else p.card)
                .border(if (selected) 2.dp else 1.dp, if (selected) p.g1 else p.stroke, shape)
                .bounceClick(onClick = onToggle).padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Thumb(item, Modifier.size(54.dp).clip(RoundedCornerShape(15.dp)), px = 128)
            Spacer(Modifier.height(8.dp))
            Text(item.name.removeSuffix(".apk"), style = Ty.smallM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatSize(item.size), style = Ty.small.copy(fontSize = 10.sp), color = p.textDim, maxLines = 1)
        }
        Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { SelectBadge(selected) }
    }
}

@Composable
private fun LineRow(item: PickItem, selected: Boolean, accent: Color, onToggle: () -> Unit, onView: () -> Unit) {
    val p = pal
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) accent.copy(alpha = 0.13f) else p.card)
            .border(1.dp, if (selected) accent.copy(alpha = 0.6f) else p.stroke, shape)
            .clickable { onToggle() }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumb(item, Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)), px = 128)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = buildString {
                if (item.artist.isNotEmpty()) append(item.artist).append(" • ")
                append(formatSize(item.size)).append(" • ").append(item.folder)
            }
            Text(sub, style = Ty.small, color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(36.dp).clip(CircleShape).clickable { onView() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Visibility, null, tint = p.textDim, modifier = Modifier.size(20.dp))
        }
        FancyCheck(selected, onToggle)
    }
}

// ------------------------------------------------------------------------------- floating bar + sheet

@Composable
private fun SelectionBar(count: Int, bytes: Long, selected: List<PickItem>, label: String, onOpen: () -> Unit, onNext: () -> Unit) {
    val p = pal
    val shape = RoundedCornerShape(30.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = navBottom() + 12.dp)
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape).background(p.card).border(1.dp, p.stroke, shape)
            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).clickable { onOpen() }.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val shownThumbs = selected.takeLast(3)
            if (shownThumbs.isNotEmpty()) {
                Box(Modifier.width((34 + 16 * (shownThumbs.size - 1)).dp).height(34.dp)) {
                    shownThumbs.forEachIndexed { i, it ->
                        Thumb(
                            it, Modifier.offset(x = (16 * i).dp).size(34.dp).clip(CircleShape).border(2.dp, p.card, CircleShape), px = 96
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
            }
            Column {
                Text("${count.fa()} مورد", style = Ty.bodyM, color = p.text, maxLines = 1)
                if (bytes > 0) Text(formatSize(bytes), style = Ty.small, color = p.textDim, maxLines = 1)
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.KeyboardArrowUp, null, tint = p.g1)
        }
        GradientButton(label, onNext, icon = Icons.Rounded.ArrowForward)
    }
}

@Composable
private fun SelectedSheet(lib: LibraryViewModel, vm: MainViewModel, choice: DataChoice, count: Int, onClose: () -> Unit) {
    val p = pal
    val top = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        Modifier.fillMaxWidth().height(470.dp).clip(top).background(p.card).border(1.dp, p.stroke, top)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .padding(top = 10.dp)
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).width(42.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.textDim.copy(alpha = 0.4f)))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${count.fa()} مورد انتخاب‌شده", style = Ty.h2, color = p.text, modifier = Modifier.weight(1f))
            SoftButton("لغو انتخاب همه", {
                lib.clearSelection()
                Section.values().forEach { vm.setSelection(it, emptySet()) }
                onClose()
            }, compact = true)
            Spacer(Modifier.width(8.dp))
            RoundIconButton(Icons.Rounded.Close, onClose, 36.dp)
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(choice.sections.toList()) { s ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.cardHigh).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${s.title} (${vm.exportCount(s).fa()})", style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
                    RemoveButton { vm.setSelection(s, emptySet()) }
                }
            }
            lib.selected.groupBy { it.cat }.forEach { (cat, list) ->
                item(key = "h" + cat.name) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlowIcon(catIcon(cat), catColor(cat), catColor(cat).copy(alpha = 0.6f), 30.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("${cat.title} (${list.size.fa()}) • ${formatSize(list.sumOf { it.size })}", style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
                        SoftButton("حذف دسته", { lib.removeIds(list.map { it.id }.toSet()) }, compact = true)
                    }
                }
                items(list, key = { it.id }) { it ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Thumb(it, Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)), px = 96)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(it.name, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(it.path.substringBeforeLast('/', it.folder), style = Ty.small, color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        RemoveButton { lib.removeIds(setOf(it.id)) }
                    }
                }
            }
            item { Spacer(Modifier.height(navBottom() + 16.dp)) }
        }
    }
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.RemoveCircleOutline, null, tint = pal.danger, modifier = Modifier.size(24.dp))
    }
}
