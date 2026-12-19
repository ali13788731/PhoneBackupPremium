package com.example.phonebackuppro

import android.app.Application
import android.content.ContentUris
import android.content.Context
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.os.SystemClock
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

/** The tabs of the file picker (like SHAREit: Videos / Apps / Photos / Music / Files). */
enum class PCat(val title: String) {
    PHOTOS("تصاویر"), VIDEOS("ویدیوها"), MUSIC("موسیقی و صدا"), DOCS("اسناد"), APPS("برنامه‌ها"), FILES("فایل‌ها")
}

/** One selectable thing: a file on the phone or an installed app. */
data class PickItem(
    val id: String,
    val name: String,
    val size: Long,
    val date: Long,
    val cat: PCat,
    val folder: String,
    val path: String,
    val file: File?,
    val uri: Uri?,
    val artist: String = "",
    val album: String = "",
    val pkg: String = "",
    val hidden: Boolean = false
) {
    fun open(ctx: Context): InputStream? =
        if (file != null) runCatching { FileInputStream(file) }.getOrNull()
        else uri?.let { runCatching { ctx.contentResolver.openInputStream(it) }.getOrNull() }

    val ext: String get() = name.substringAfterLast('.', "").lowercase()
}

/** What the deep search found on screen: the last few files, newest first. */
data class FoundLine(val dir: String, val name: String)
data class OutgoingTransfer(val items: List<PickItem>, val data: ByteArray?)

/** Live state of an animated deep search (ring progress + the files found so far). */
class DeepState {
    var running by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    var count by mutableIntStateOf(0)
    var lines by mutableStateOf<List<FoundLine>>(emptyList())
    var done by mutableStateOf(false)
    var cats by mutableStateOf<Map<PCat, Int>>(emptyMap())   // how many files of each kind were found so far
    var currentDir by mutableStateOf("")                      // the folder being searched right now
    var limited by mutableStateOf(false)      // true = no all-files access: nothing was searched, the permission is needed first
    /** null = the whole phone ("deep search of everything"), otherwise only this tab's kind of file. */
    var scope by mutableStateOf<PCat?>(null)
    /** Files this search found that the lists did not have yet (shown with their full address when it finishes). */
    var newItems by mutableStateOf<List<PickItem>>(emptyList())
    @Volatile var cancel = false

    fun reset() {
        running = true; progress = 0f; count = 0; lines = emptyList(); cats = emptyMap(); currentDir = ""
        done = false; cancel = false; limited = false; newItems = emptyList()
    }
}

object Library {
    private val DOC_EXT = "pdf doc docx xls xlsx ppt pptx txt rtf csv odt ods odp epub md".split(" ").toSet()
    private val ZIP_EXT = "zip rar 7z tar gz tgz bz2 xz".split(" ").toSet()

    fun catOf(kind: FileKind, name: String): PCat = when (kind) {
        FileKind.PHOTO -> PCat.PHOTOS
        FileKind.VIDEO -> PCat.VIDEOS
        FileKind.AUDIO -> PCat.MUSIC
        FileKind.DOC -> PCat.DOCS
        FileKind.APK -> PCat.FILES
        else -> PCat.FILES
    }

    fun isDoc(it: PickItem) = it.ext in DOC_EXT
    fun isZip(it: PickItem) = it.ext in ZIP_EXT
    fun isApk(it: PickItem) = it.ext in setOf("apk", "xapk", "apks", "apkm")

    fun folderOf(path: String): String {
        val p = path.trimEnd('/')
        val dir = p.substringBeforeLast('/', "")
        return dir.substringAfterLast('/', dir).ifEmpty { "/" }
    }

    fun fromFile(f: File, kind: FileKind, label: String, rel: String, hidden: Boolean): PickItem =
        PickItem(
            id = f.absolutePath, name = f.name, size = f.length(), date = f.lastModified(), cat = catOf(kind, f.name),
            folder = folderOf(f.absolutePath), path = f.absolutePath, file = f, uri = null, hidden = hidden
        )

    // ------------------------------------------------------------------------------ gallery database

    private fun query(
        ctx: Context, base: Uri, cat: PCat, audio: Boolean, out: MutableList<PickItem>, seen: MutableSet<String>
    ) {
        val proj = buildList {
            add(MediaStore.MediaColumns._ID); add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE); add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.DATA)
            if (audio) { add(MediaStore.Audio.Media.ARTIST); add(MediaStore.Audio.Media.ALBUM) }
        }.toTypedArray()
        try {
            ctx.contentResolver.query(base, proj, null, null, MediaStore.MediaColumns.DATE_MODIFIED + " DESC")?.use { c ->
                while (c.moveToNext()) {
                    val size = c.getLong(2)
                    if (size <= 0L) continue
                    val data = c.getString(4) ?: continue
                    if (!seen.add(data)) continue
                    val name = c.getString(1) ?: data.substringAfterLast('/')
                    val artist = if (audio) (c.getString(5) ?: "") else ""
                    val album = if (audio) (c.getString(6) ?: "") else ""
                    val f = File(data)
                    out.add(
                        PickItem(
                            id = data, name = name, size = size, date = c.getLong(3) * 1000L, cat = cat,
                            folder = folderOf(data), path = data, file = if (f.canRead()) f else null,
                            uri = ContentUris.withAppendedId(base, c.getLong(0)),
                            artist = if (artist == "<unknown>") "" else artist,
                            album = if (album == "<unknown>") "" else album,
                            hidden = data.split('/').any { it.startsWith(".") && it.length > 1 }
                        )
                    )
                }
            }
        } catch (_: SecurityException) { /* media permission not granted yet */ }
    }

    /** Non-media files (documents, archives, installers, everything else) from the system file index. */
    private fun queryFiles(ctx: Context): List<PickItem> {
        val out = ArrayList<PickItem>()
        val base = MediaStore.Files.getContentUri("external")
        val proj = arrayOf(
            MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED, MediaStore.MediaColumns.DATA
        )
        try {
            ctx.contentResolver.query(
                base, proj, MediaStore.Files.FileColumns.MEDIA_TYPE + "=?",
                arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_NONE.toString()),
                MediaStore.MediaColumns.DATE_MODIFIED + " DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val size = c.getLong(2)
                    if (size <= 0L) continue
                    val data = c.getString(4) ?: continue
                    val name = c.getString(1) ?: data.substringAfterLast('/')
                    if (name.startsWith(".") && !name.contains(' ')) continue   // .nomedia and friends
                    val f = File(data)
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val cat = if (ext in DOC_EXT) PCat.DOCS else PCat.FILES
                    out.add(
                        PickItem(
                            id = data, name = name, size = size, date = c.getLong(3) * 1000L, cat = cat,
                            folder = folderOf(data), path = data, file = if (f.canRead()) f else null,
                            uri = ContentUris.withAppendedId(base, c.getLong(0)),
                            hidden = data.split('/').any { it.startsWith(".") && it.length > 1 }
                        )
                    )
                }
            }
        } catch (_: SecurityException) { /* storage permission not granted yet */ }
        return out
    }

    fun mediaOf(ctx: Context, cat: PCat): List<PickItem> {
        val out = ArrayList<PickItem>()
        val seen = HashSet<String>()
        when (cat) {
            PCat.PHOTOS -> query(ctx, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cat, false, out, seen)
            PCat.VIDEOS -> query(ctx, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cat, false, out, seen)
            PCat.MUSIC -> query(ctx, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cat, true, out, seen)
            PCat.DOCS, PCat.FILES -> out.addAll(queryFiles(ctx).filter { it.cat == cat })
            else -> Unit
        }
        return out
    }

    /** Extension groups used by the format filter chips of every tab. */
    val FORMAT_GROUPS: Map<PCat, List<Pair<String, Set<String>>>> = mapOf(
        PCat.PHOTOS to listOf(
            "JPG" to setOf("jpg", "jpeg"), "PNG" to setOf("png"), "WEBP" to setOf("webp"), "GIF" to setOf("gif"),
            "HEIC" to setOf("heic", "heif"), "RAW" to setOf("dng", "raw", "arw", "cr2", "nef"), "BMP" to setOf("bmp"), "SVG" to setOf("svg")
        ),
        PCat.VIDEOS to listOf(
            "MP4" to setOf("mp4", "m4v"), "MKV" to setOf("mkv"), "AVI" to setOf("avi"), "MOV" to setOf("mov"),
            "3GP" to setOf("3gp", "3g2"), "WEBM" to setOf("webm"), "FLV" to setOf("flv"), "TS" to setOf("ts", "mts", "m2ts"), "WMV" to setOf("wmv")
        ),
        PCat.MUSIC to listOf(
            "MP3" to setOf("mp3"), "M4A" to setOf("m4a", "aac"), "FLAC" to setOf("flac"), "WAV" to setOf("wav"),
            "OGG" to setOf("ogg", "oga", "opus"), "AMR" to setOf("amr", "awb"), "WMA" to setOf("wma"), "MIDI" to setOf("mid", "midi")
        ),
        PCat.DOCS to listOf(
            "PDF" to setOf("pdf"), "Word" to setOf("doc", "docx", "odt", "rtf"), "Excel" to setOf("xls", "xlsx", "ods", "csv"),
            "PowerPoint" to setOf("ppt", "pptx", "odp"), "TXT" to setOf("txt", "md", "log"), "EPUB" to setOf("epub")
        ),
        PCat.FILES to listOf(
            "ZIP" to setOf("zip"), "RAR" to setOf("rar"), "7Z" to setOf("7z"), "TAR/GZ" to setOf("tar", "gz", "tgz", "bz2", "xz"),
            "APK" to setOf("apk", "xapk", "apks", "apkm"), "JSON/XML" to setOf("json", "xml", "html", "htm"),
            "VCF" to setOf("vcf"), "DB" to setOf("db", "sqlite"), "ISO" to setOf("iso", "img")
        )
    )

    // ------------------------------------------------------------------------------------------- apps

    fun installedApps(ctx: Context): List<PickItem> {
        val pm = ctx.packageManager
        val out = ArrayList<PickItem>()
        val apps = try { pm.getInstalledApplications(0) } catch (_: Exception) { emptyList() }
        for (a in apps) {
            if (a.packageName == ctx.packageName) continue
            val user = (a.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || (a.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (!user) continue
            val f = File(a.sourceDir ?: continue)
            if (!f.exists()) continue
            val label = runCatching { pm.getApplicationLabel(a).toString() }.getOrDefault(a.packageName)
            val inst = runCatching { pm.getPackageInfo(a.packageName, 0).lastUpdateTime }.getOrDefault(0L)
            out.add(
                PickItem(
                    id = "app:" + a.packageName, name = "$label.apk", size = f.length(), date = inst, cat = PCat.APPS,
                    folder = "برنامه‌های نصب‌شده", path = f.absolutePath, file = f, uri = null, pkg = a.packageName
                )
            )
        }
        return out.sortedBy { it.name.lowercase() }
    }

    // ---------------------------------------------------------------------------------- deep search

    private val SKIP = setOf("Android/data", "Android/obb")

    /**
     * Walks every folder of the internal storage and of every SD card / USB volume (hidden folders and messenger folders
     * such as Telegram / Eitaa included) and reports each file ONCE (the path is the identity, so a file reached twice is
     * written once). Needs "all files access"; without it only the gallery database is read.
     * [accept] decides if a file is wanted and returns the item to keep (or null).
     */
    fun walk(ctx: Context, st: DeepState, sniffUnknown: Boolean = true, accept: (File, FileKind?) -> PickItem?): List<PickItem> {
        val out = ArrayList<PickItem>()
        val seen = HashSet<String>()
        var lastUi = 0L
        val recent = ArrayList<FoundLine>()
        val counts = HashMap<PCat, Int>()
        fun publish(directory: String, fraction: Float, force: Boolean = false) {
            val now = SystemClock.elapsedRealtime()
            if (!force && now - lastUi < 180) return
            lastUi = now
            st.count = out.size
            st.lines = recent.toList()
            st.cats = HashMap(counts)
            st.currentDir = directory
            st.progress = fraction
        }

        fun push(item: PickItem) {
            out.add(item)
            counts[item.cat] = (counts[item.cat] ?: 0) + 1
            recent.add(0, FoundLine(item.path.substringBeforeLast('/'), item.name))
            while (recent.size > 5) recent.removeAt(recent.size - 1)
        }

        if (FileScanner.hasAllFiles()) {
            var visited = 0
            var shown = 0f
            for ((_, root) in FileScanner.roots(ctx)) {
                val stack = ArrayDeque<File>()
                stack.add(root)
                while (stack.isNotEmpty() && !st.cancel) {
                    val dir = stack.removeLast()
                    val rel = dir.relativeTo(root).path
                    if (rel in SKIP) continue
                    val list = dir.listFiles() ?: continue
                    visited++
                    for (f in list) {
                        if (st.cancel) break
                        if (f.isDirectory) { stack.add(f); continue }
                        if (!f.isFile) continue
                        val size = f.length()
                        if (size <= 0L) continue
                        val path = f.absolutePath
                        if (path in seen) continue
                        val kind = FileScanner.kindOf(f.name) ?: (if (sniffUnknown && !f.name.contains('.')) FileScanner.sniff(f) else null)
                        val item = accept(f, kind) ?: continue
                        seen.add(path)
                        push(item)
                        publish(dir.absolutePath, shown * .96f)
                    }
                    val p = visited.toFloat() / (visited + stack.size + 1)
                    if (p > shown) shown = p
                    publish(dir.absolutePath, shown * .96f)
                }
            }
        } else st.limited = true
        publish("", if (st.cancel) st.progress else 1f, force = true)
        return out
    }

    // ------------------------------------------------------------------------------------- duplicates

    private fun sha(ctx: Context, it: PickItem): String? {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            val stream = it.open(ctx) ?: return null
            stream.use { s ->
                val buf = ByteArray(128 * 1024)
                while (true) { val n = s.read(buf); if (n < 0) break; md.update(buf, 0, n) }
            }
            md.digest().joinToString("") { b -> "%02x".format(b) }
        } catch (_: Exception) { null }
    }

    /**
     * Extra copies of identical files (same size AND same SHA-256) as `copy id -> id of the kept original`
     * (the oldest copy of each group is the original).
     */
    fun duplicateExtras(ctx: Context, items: List<PickItem>, report: (Float) -> Unit, cancelled: () -> Boolean): Map<String, String> {
        val groups = items.filter { it.size > 0 }.groupBy { it.size }.values.filter { it.size > 1 }
        val extra = HashMap<String, String>()
        groups.forEachIndexed { i, g ->
            if (cancelled()) return extra
            g.groupBy { sha(ctx, it) }.filter { it.key != null && it.value.size > 1 }.values.forEach { same ->
                val sorted = same.sortedBy { it.date }
                val keep = sorted.first()
                sorted.drop(1).forEach { extra[it.id] = keep.id }
            }
            if (i % 10 == 0) report(i.toFloat() / groups.size)
        }
        report(1f)
        return extra
    }
}

/** One group of identical files: the kept original and its extra copies. */
class PickDupGroup(val original: PickItem, val copies: List<PickItem>)

/** State of the picker: loaded lists, what is selected, deep search, duplicates. */
class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    var outgoing: OutgoingTransfer? = null
    private val lists = HashMap<PCat, List<PickItem>>()
    private val started = HashSet<PCat>()
    private val listLock = Mutex()
    private var mediaGeneration = 0
    private var deepJob: Job? = null
    private var quietScan: DeepState? = null
    var version by mutableIntStateOf(0); private set          // bumps when any list changed
    var deepAll by mutableStateOf<List<PickItem>>(emptyList()); private set
    var deepDone by mutableStateOf(false); private set
    val deep = DeepState()
    var showDeep by mutableStateOf(false)

    /** The tab the picker was on: coming back (from deep search, a sub screen...) returns to the same tab. */
    var lastTab by mutableIntStateOf(0)

    /** Collapsed sections of the "selected items" drawer; kept here so the drawer opens exactly as it was closed. */
    val sheetCollapsed = mutableStateMapOf<String, Boolean>()

    var selected by mutableStateOf<List<PickItem>>(emptyList()); private set
    var selectedIds by mutableStateOf<Set<String>>(emptySet()); private set

    /** "Show one copy of duplicate files": the extra copies stay visible but greyed out and cannot be selected. */
    var uniqueOnly by mutableStateOf(false); private set
    private var dupMap = HashMap<String, String>()          // extra copy id -> original id
    val hiddenCount: Int get() { version.hashCode(); return dupMap.size }
    var dupBusy by mutableStateOf(false); private set
    var dupProgress by mutableFloatStateOf(0f); private set
    private var dupFor = -1

    fun itemsOf(cat: PCat): List<PickItem> { version.hashCode(); return lists[cat].orEmpty() }

    /** True for an extra copy while "one copy of duplicates" is on. */
    fun isDuplicate(id: String): Boolean { version.hashCode(); return uniqueOnly && id in dupMap }

    fun duplicateIds(): Set<String> { version.hashCode(); return if (uniqueOnly) dupMap.keys else emptySet() }

    fun originalOf(id: String): PickItem? {
        version.hashCode()
        val o = dupMap[id] ?: return null
        for (c in PCat.values()) lists[c]?.firstOrNull { it.id == o }?.let { return it }
        return null
    }

    /** Every group of identical files, biggest waste first. */
    fun dupGroups(): List<PickDupGroup> {
        version.hashCode()
        if (dupMap.isEmpty()) return emptyList()
        val all = HashMap<String, PickItem>()
        PCat.values().forEach { c -> lists[c]?.forEach { all[it.id] = it } }
        return dupMap.entries.groupBy({ it.value }, { it.key }).mapNotNull { (o, copies) ->
            val orig = all[o] ?: return@mapNotNull null
            val cs = copies.mapNotNull { all[it] }
            if (cs.isEmpty()) null else PickDupGroup(orig, cs.sortedBy { it.date })
        }.sortedByDescending { it.copies.size * it.original.size }
    }

    /** Tabs whose list is being read right now (the UI shows skeletons for them instead of an empty screen). */
    var loadingCats by mutableStateOf<Set<PCat>>(emptySet()); private set
    fun isLoading(cat: PCat) = cat in loadingCats

    private val loadOrder = listOf(PCat.PHOTOS, PCat.VIDEOS, PCat.MUSIC, PCat.DOCS, PCat.FILES, PCat.APPS)

    /** Opened tab: loads it right now (jumps the queue of the background preload). */
    fun load(cat: PCat) {
        if (cat in started) return
        viewModelScope.launch { loadNow(cat) }
    }

    private suspend fun loadNow(cat: PCat) {
        if (!started.add(cat)) return
        val generation = mediaGeneration
        loadingCats = loadingCats + cat
        val ctx = getApplication<Application>()
        val l = withContext(Dispatchers.IO) {
            when (cat) {
                PCat.APPS -> Library.installedApps(ctx)
                PCat.PHOTOS, PCat.VIDEOS, PCat.MUSIC, PCat.DOCS, PCat.FILES -> Library.mediaOf(ctx, cat)
            }
        }
        listLock.withLock {
            if (generation != mediaGeneration) return@withLock
            val indexed = deepAll
            val combined = withContext(Dispatchers.Default) { combine(l, indexed.filter { it.cat == cat }) }
            if (generation != mediaGeneration) return@withLock
            lists[cat] = combined
            loadingCats = loadingCats - cat
            version++
        }
    }

    private var preloadJob: Job? = null
    private var indexed = false

    /**
     * Loads every tab one after the other (never all at once, so a weak phone is not choked), then — when the
     * "all files" access is there — indexes the whole storage silently, so documents and files show up
     * without the user having to start a deep search.
     */
    fun preloadAll() {
        if (preloadJob?.isActive == true) return
        preloadJob = viewModelScope.launch {
            for (c in loadOrder) { loadNow(c); delay(150) }
            ensureIndexed()
        }
    }

    private suspend fun ensureIndexed() {
        val ctx = getApplication<Application>()
        if (!ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("autoIndex", false)) return
        if (indexed || deep.running || !FileScanner.hasAllFiles()) return
        indexed = true
        val quiet = DeepState()
        quietScan = quiet
        try {
            val found = withContext(Dispatchers.IO) { Library.walk(ctx, quiet) { f, kind -> toItem(f, kind) } }
            if (!quiet.cancel) merge(found) else indexed = false
        } finally {
            quietScan = null
        }
    }

    fun reload(cat: PCat) { lists.remove(cat); started.remove(cat); load(cat) }
    fun reloadMedia() {
        mediaGeneration++; lists.clear(); started.clear(); loadingCats = emptySet(); indexed = false; version++
    }

    private fun toItem(f: File, kind: FileKind?): PickItem {
        val item = Library.fromFile(f, kind ?: FileKind.OTHER, "", "", f.absolutePath.split('/').any { it.startsWith(".") && it.length > 1 })
        // the installer files of the "apps" tab live in FILES; keep the rest by their kind
        return if (Library.isApk(item)) item.copy(cat = PCat.APPS) else item
    }

    private fun combine(base: List<PickItem>, found: List<PickItem>): List<PickItem> {
        if (found.isEmpty()) return base
        val have = base.map { it.id }.toHashSet()
        return (base + found.filter { have.add(it.id) }).sortedByDescending { it.date }
    }

    /** Adds files a walk found to the lists of their tab (a file already there is not added twice). */
    private suspend fun merge(found: List<PickItem>) = listLock.withLock {
        val generation = mediaGeneration
        val previous = deepAll
        val base = lists.toMap()
        val (merged, all) = withContext(Dispatchers.Default) {
            val groups = found.groupBy { it.cat }
            val merged = groups.mapValues { (category, items) -> combine(base[category].orEmpty(), items) }
            merged to (previous + found).distinctBy { it.id }
        }
        if (generation == mediaGeneration) lists.putAll(merged)
        deepAll = all
        deepDone = true
        dupMap = HashMap(); dupFor = -1
        if (uniqueOnly) computeHidden()
        version++
    }

    /**
     * Animated deep search. [scope] = one tab's kind of file only ("this section"), null = the whole phone.
     * Without the all-files access nothing is searched: the overlay asks for the access, and starts the search
     * by itself the moment the person comes back with it granted.
     */
    fun runDeepSearch(scope: PCat? = null) {
        if (deepJob?.isActive == true) return
        showDeep = true
        deep.reset()
        deep.scope = scope
        if (!FileScanner.hasAllFiles()) { deep.running = false; deep.limited = true; return }
        val backgroundScan = quietScan
        backgroundScan?.cancel = true
        val backgroundJob = if (backgroundScan != null) preloadJob else null
        deepJob = viewModelScope.launch {
            val ctx = getApplication<Application>()
            try {
                backgroundJob?.join()
                val base = lists.values.toList()
                val found = withContext(Dispatchers.IO) {
                    Library.walk(ctx, deep) { f, kind ->
                        val item = toItem(f, kind)
                        if (scope != null && item.cat != scope) null else item
                    }
                }
                if (deep.cancel) return@launch
                deep.newItems = withContext(Dispatchers.Default) {
                    val known = base.asSequence().flatten().map { it.id }.toHashSet()
                    found.filter { it.id !in known }.sortedByDescending { it.date }
                }
                merge(found)
            } finally {
                deep.running = false
                deep.done = !deep.cancel
            }
        }
    }

    // ---- duplicates ----------------------------------------------------------------------------

    fun changeUniqueOnly(on: Boolean) {
        uniqueOnly = on
        if (on) computeHidden() else version++
    }

    private fun computeHidden() {
        if (dupBusy) return
        val all = PCat.values().flatMap { lists[it].orEmpty() }.distinctBy { it.id }
        if (dupFor == all.size) { dropSelectedDuplicates(); version++; return }
        dupBusy = true; dupProgress = 0f
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val m = withContext(Dispatchers.IO) { Library.duplicateExtras(ctx, all, { dupProgress = it }) { !uniqueOnly } }
            dupMap = HashMap(m); dupFor = all.size
            dupBusy = false
            dropSelectedDuplicates()
            version++
        }
    }

    private fun dropSelectedDuplicates() {
        if (!uniqueOnly) return
        val bad = selectedIds.filter { it in dupMap }.toSet()
        if (bad.isNotEmpty()) removeIds(bad)
    }

    // ---- selection -----------------------------------------------------------------------------

    fun isSelected(id: String) = id in selectedIds

    fun toggle(it: PickItem) {
        if (it.id in selectedIds) removeIds(setOf(it.id))
        else if (!(uniqueOnly && it.id in dupMap)) addAll(listOf(it))
    }

    fun addAll(items: List<PickItem>) {
        val add = items.filter { it.id !in selectedIds && !(uniqueOnly && it.id in dupMap) }
        if (add.isEmpty()) return
        selected = selected + add
        selectedIds = selectedIds + add.map { it.id }
    }

    fun removeIds(ids: Set<String>) {
        selected = selected.filter { it.id !in ids }
        selectedIds = selectedIds - ids
    }

    fun setGroup(items: List<PickItem>, on: Boolean) { if (on) addAll(items) else removeIds(items.map { it.id }.toSet()) }
    fun clearSelection() { selected = emptyList(); selectedIds = emptySet() }
    val selectedBytes: Long get() = selected.sumOf { it.size }
}
