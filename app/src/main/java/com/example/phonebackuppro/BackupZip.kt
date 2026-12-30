package com.example.phonebackuppro

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * The whole backup as ONE .zip that opens in any file manager:
 * Images/<phone folder>/..., Videos/..., Music/..., Documents/..., Apps/..., Contacts/, Messages/, Calls/.
 * "_restore/" (written first, so it can be read without unpacking the rest) is what the app uses to restore.
 */
object BackupZip {
    private const val DIR = "_restore/"
    private const val DATA = DIR + "data.json"
    private const val DATA_ENC = DIR + "data.pbpenc"
    private const val FILES = DIR + "files.json"

    class Info(val data: ByteArray?, val files: Map<String, Pair<String, Long>>)

    fun isZip(ctx: Context, uri: Uri): Boolean = runCatching {
        ctx.contentResolver.openInputStream(uri)!!.use { it.read() == 'P'.code && it.read() == 'K'.code }
    }.getOrDefault(false)

    private fun category(item: PickItem): String = when (item.cat) {
        PCat.PHOTOS -> "Images"
        PCat.VIDEOS -> "Videos"
        PCat.MUSIC -> "Music"
        PCat.DOCS -> "Documents"
        PCat.APPS -> "Apps"
        PCat.FILES -> when (FileScanner.kindOf(item.name)) {
            FileKind.PHOTO -> "Images"
            FileKind.VIDEO -> "Videos"
            FileKind.AUDIO -> "Music"
            FileKind.DOC -> "Documents"
            FileKind.APK -> "Apps"
            else -> "Other"
        }
    }

    private fun clean(s: String) = s.replace(Regex("""[\\/:*?"<>|\u0000-\u001f]"""), "_").trim().trim('.')

    /** Category / the folder's own name on the phone / file name; a second file with the same name gets "(2)". */
    private fun entryName(item: PickItem, rel: String, used: HashSet<String>): String {
        val parts = rel.split('/')                      // label / folders... / file
        val folder = if (item.cat == PCat.APPS || parts.size < 3) "" else clean(parts[parts.size - 2])
        val dir = category(item) + "/" + if (folder.isEmpty()) "" else "$folder/"
        val name = clean(item.name).ifEmpty { "file" }
        val dot = name.lastIndexOf('.')
        var out = dir + name
        var n = 2
        while (!used.add(out.lowercase())) {
            out = dir + (if (dot > 0) name.substring(0, dot) + " ($n)" + name.substring(dot) else "$name ($n)")
            n++
        }
        return out
    }

    private fun ZipOutputStream.put(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name)); write(bytes); closeEntry()
    }

    /** Excel-friendly CSV (with BOM so Persian text opens correctly). */
    private fun csv(header: List<String>, rows: List<List<String>>): ByteArray {
        fun cell(s: String): String {
            // a text starting with = + - @ must not run as a formula when opened in a spreadsheet
            val safe = if (s.firstOrNull() in listOf('=', '@', '\t', '\r') || (s.firstOrNull() in listOf('+', '-') && s.drop(1).any { it.isLetter() })) "'$s" else s
            return "\"" + safe.replace("\"", "\"\"") + "\""
        }
        val sb = StringBuilder("\uFEFF")
        sb.append(header.joinToString(",") { cell(it) }).append("\r\n")
        rows.forEach { r -> sb.append(r.joinToString(",") { cell(it) }).append("\r\n") }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    /**
     * Writes one zip into the folder [tree]. [rels] = original place of every item (same order).
     * With a [password] the contacts / calls / messages are stored only encrypted (no readable copies).
     * A stopped or failed run leaves no half-written file behind.
     */
    fun write(
        ctx: Context, tree: Uri, items: List<PickItem>, rels: List<String>, data: BackupData?, sections: Set<Section>,
        password: String?, report: Report, cancelled: () -> Boolean
    ): String {
        val root = DocumentFile.fromTreeUri(ctx, tree) ?: error("پوشه‌ی پشتیبان در دسترس نیست.")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val doc = root.createFile("application/zip", "PhoneBackup_$stamp.zip") ?: error("ساخت فایل ممکن نشد.")
        var failed = 0
        var done = 0
        val used = HashSet<String>()
        val names = items.mapIndexed { i, it -> entryName(it, rels[i], used) }   // also needed for the check afterwards
        try {
            val out: OutputStream = ctx.contentResolver.openOutputStream(doc.uri, "wt") ?: error("ساخت فایل ممکن نشد.")
            ZipOutputStream(out.buffered(256 * 1024)).use { zip ->
                if (data != null && sections.isNotEmpty()) {
                    val bo = ByteArrayOutputStream()
                    Codec.writeJson(bo, data, sections) { }
                    if (password != null) zip.put(DATA_ENC, BackupCrypto.encrypt(bo.toByteArray(), password))
                    else zip.put(DATA, bo.toByteArray())
                }
                val map = JSONArray()
                items.forEachIndexed { i, it ->
                    map.put(JSONObject().put("z", names[i]).put("r", rels[i]).put("m", it.date))
                }
                zip.put(FILES, map.toString().toByteArray(Charsets.UTF_8))

                if (data != null && password == null) {
                    val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                    if (Section.CONTACTS in sections) {
                        val bo = ByteArrayOutputStream()
                        Codec.writeVcf(bo, data.contacts) { }
                        zip.put("Contacts/contacts.vcf", bo.toByteArray())
                    }
                    if (Section.CALLS in sections) zip.put("Calls/calls.csv", csv(
                        listOf("name", "number", "date", "seconds", "type"),
                        data.calls.map {
                            listOf(it.name, it.number, time.format(Date(it.date)), it.duration.toString(),
                                when (it.type) { 1 -> "incoming"; 2 -> "outgoing"; 3 -> "missed"; 5 -> "rejected"; else -> it.type.toString() })
                        }
                    ))
                    if (Section.SMS in sections) zip.put("Messages/messages.csv", csv(
                        listOf("number", "date", "direction", "text"),
                        data.sms.map { listOf(it.address, time.format(Date(it.date)), if (it.type == 1) "received" else "sent", it.body) }
                    ))
                }

                val buf = ByteArray(256 * 1024)
                for ((i, item) in items.withIndex()) {
                    if (cancelled()) break
                    val input: InputStream? = item.open(ctx)
                    if (input == null) { failed++; continue }
                    input.use { src ->
                        zip.putNextEntry(ZipEntry(names[i]).apply { time = item.date })
                        while (true) {
                            val n = src.read(buf)
                            if (n < 0) break
                            zip.write(buf, 0, n)
                            if (cancelled()) break
                        }
                        zip.closeEntry()
                    }
                    done++
                    report(0.7f * (i + 1) / items.size, "در حال فشرده‌سازی: ${(i + 1).fa()} از ${items.size.fa()}")
                }
            }
        } catch (e: Exception) {
            runCatching { doc.delete() }
            throw e
        }
        if (cancelled()) { runCatching { doc.delete() }; return "متوقف شد؛ فایل ناقص پاک شد." }
        val intact = runCatching { verify(ctx, doc.uri, names.toHashSet(), done, report, cancelled) }.getOrDefault(false)
        if (cancelled()) { runCatching { doc.delete() }; return "متوقف شد؛ فایل ناقص پاک شد." }
        if (!intact) { runCatching { doc.delete() }; error("فایل ساخته‌شده سالم نبود و پاک شد. فضای خالی را بررسی کنید و دوباره بسازید.") }
        finished = true
        return "فایل پشتیبان ساخته شد: ${doc.name}\nپوشه: ${root.name}\nفایل‌ها: ${done.fa()} • ناموفق: ${failed.fa()}\nمهم: پیش از ریست فکتوری، این فایل را به کارت حافظه، فلش، رایانه یا فضای ابری منتقل کنید."
    }

    /** Set after a backup was written and checked: the app then leaves the selection page. */
    var finished by mutableStateOf(false)

    /** Unpacks every entry once (that also checks each checksum) and counts the files. */
    private fun verify(ctx: Context, uri: Uri, names: Set<String>, expected: Int, report: Report, cancelled: () -> Boolean): Boolean {
        var seen = 0
        ctx.contentResolver.openInputStream(uri)!!.use { raw ->
            val zip = ZipInputStream(raw.buffered(256 * 1024))
            val buf = ByteArray(256 * 1024)
            while (!cancelled()) {
                val e = zip.nextEntry ?: break
                while (zip.read(buf) >= 0) if (cancelled()) break
                if (e.name in names) {
                    seen++
                    if (seen % 5 == 0) report(0.7f + 0.3f * seen / expected.coerceAtLeast(1), "در حال بررسی سلامت فایل: ${seen.fa()} از ${expected.fa()}")
                }
            }
        }
        return seen == expected
    }

    /** Reads only the "_restore" entries at the start of the zip; null = not a backup of this app. */
    fun peek(ctx: Context, uri: Uri): Info? {
        ctx.contentResolver.openInputStream(uri)?.use { raw ->
            val zip = ZipInputStream(raw.buffered())
            var data: ByteArray? = null
            while (true) {
                val e = zip.nextEntry ?: break
                when (e.name) {
                    DATA, DATA_ENC -> data = zip.readBytes()
                    FILES -> {
                        val arr = JSONArray(String(zip.readBytes(), Charsets.UTF_8))
                        val map = LinkedHashMap<String, Pair<String, Long>>()
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            map[o.getString("z")] = o.getString("r") to o.getLong("m")
                        }
                        return Info(data, map)
                    }
                    else -> return null
                }
            }
        }
        return null
    }

    /** Puts every file back where it was; existing files are never overwritten. */
    fun restoreFiles(ctx: Context, uri: Uri, folders: Set<String>, report: Report, cancelled: () -> Boolean): FileResult {
        if (!FileScanner.hasAllFiles()) return FileResult(0, 0, 0, if (android.os.Build.VERSION.SDK_INT < 30) "در این نسخه‌ی اندروید، فایل ZIP را با فایل‌منیجر گوشی باز کنید و فایل‌ها را بیرون بیاورید."
            else "برای بازیابی در مسیر اصلی، «دسترسی به همه‌ی فایل‌ها» لازم است.")
        val info = peek(ctx, uri) ?: return FileResult(0, 0, 0, "فایل پشتیبان معتبر نیست.")
        val roots = FileScanner.roots(ctx).toMap()
        val total = info.files.keys.count { it.substringBefore('/') in folders }
        val restored = ArrayList<String>()
        var skipped = 0; var failed = 0; var seen = 0
        val apps = ArrayList<ReadyApp>()
        val perFolder = LinkedHashMap<String, IntArray>()       // restored, skipped, failed
        val failedNames = ArrayList<String>()
        var bytes = 0L
        fun count(entry: String, i: Int) {
            perFolder.getOrPut(entry.substringBefore('/')) { IntArray(3) }[i]++
            if (i == 2) failedNames.add(entry)
        }
        ctx.contentResolver.openInputStream(uri)!!.use { raw ->
            val zip = ZipInputStream(raw.buffered(256 * 1024))
            val buf = ByteArray(256 * 1024)
            while (!cancelled()) {
                val e = zip.nextEntry ?: break
                if (e.name.substringBefore('/') !in folders) continue
                val (rel, mtime) = info.files[e.name] ?: continue
                seen++
                var part: File? = null
                try {
                    val dir = roots[rel.substringBefore('/')] ?: roots["internal"]!!
                    val dest = File(dir, rel.substringAfter('/'))
                    // a tampered backup must never write outside the storage folder
                    if (!dest.canonicalPath.startsWith(dir.canonicalPath + File.separator)) { failed++; count(e.name, 2); continue }
                    val isApp = rel.contains("PhoneBackupPro/Apps/") && (dest.name.endsWith(".apk") || dest.name.endsWith(".apks"))
                    val ready = ReadyApp(e.name.substringAfterLast('/').substringBeforeLast('.'), Uri.fromFile(dest).toString(), dest.name.endsWith(".apks"))
                    if (dest.exists()) { skipped++; count(e.name, 1); if (isApp) apps.add(ready); continue }
                    dest.parentFile?.mkdirs()
                    val tmp = File(dest.path + ".part").also { part = it }
                    tmp.outputStream().use { o ->
                        while (true) { val n = zip.read(buf); if (n < 0) break; o.write(buf, 0, n) }
                    }
                    check(tmp.renameTo(dest))
                    dest.setLastModified(mtime)
                    restored.add(dest.absolutePath)
                    count(e.name, 0); bytes += dest.length()
                    if (isApp) apps.add(ready)
                } catch (_: Exception) { part?.delete(); failed++; count(e.name, 2) }
                if (seen % 5 == 0) report(seen.toFloat() / total.coerceAtLeast(1), "در حال بازیابی: ${seen.fa()} از ${total.fa()}")
            }
        }
        ReadyApps.add(ctx, apps)
        if (restored.isNotEmpty()) MediaScannerConnection.scanFile(ctx, restored.toTypedArray(), null, null)   // show them in the gallery
        return FileResult(
            restored.size, skipped, failed,
            folders = perFolder.map { (d, n) -> FolderResult(d, n[0], n[1], n[2]) }, failedNames = failedNames, bytes = bytes
        )
    }
}
