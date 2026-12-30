package com.example.phonebackuppro

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.max

/** What to export. [keys] = selected row keys of the single section, null = everything. */
class ExportRequest(
    val sections: Set<Section>,
    val keys: Set<String>? = null,
    val refresh: Boolean = false
)

sealed interface Target {
    data object Downloads : Target
    data class Custom(val uri: Uri) : Target
}

val Section.title: String
    get() = when (this) {
        Section.CONTACTS -> "مخاطبین"
        Section.CALLS -> "تماس‌ها"
        Section.SMS -> "پیامک‌ها"
    }

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val settings = AppSettings(app)
    val plan = PlanManager(app)

    // ---- backup password (AES-256) --------------------------------------------------------------
    /** True while a backup password is set: new backups are encrypted with it. */
    var encOn by mutableStateOf(BackupSecrets.has(app))
        private set
    /** An encrypted file was opened and waits for its password (null = nothing to ask). */
    var needPassword by mutableStateOf<Uri?>(null)
        private set
    var passwordError by mutableStateOf(false)
        private set

    fun setBackupPassword(pw: String) { BackupSecrets.set(getApplication(), pw); encOn = true }
    fun clearBackupPassword() { BackupSecrets.set(getApplication(), null); encOn = false }
    /** Data received from the other phone (direct transfer): shown in the normal restore dialog. */
    fun acceptReceived(parsed: ParsedBackup) {
        if (parsed.present.isEmpty()) { message = "داده‌ای دریافت نشد."; return }
        beginImport(parsed)
    }
    fun cancelPassword() { needPassword = null; passwordError = false }
    private class NeedPassword : Exception()

    // ---- data ---------------------------------------------------------------------------------
    var data by mutableStateOf<BackupData?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var contactRows by mutableStateOf<List<ItemRow>>(emptyList())
        private set
    var callRows by mutableStateOf<List<ItemRow>>(emptyList())
        private set
    var smsRows by mutableStateOf<List<ItemRow>>(emptyList())
        private set
    private var callIndex: Map<String, List<CallItem>> = emptyMap()
    private var smsIndex: Map<String, List<SmsItem>> = emptyMap()

    private var contactMap: Map<String, ContactItem> = emptyMap()

    /** Search text, advanced filters and the free "history" chip, kept per section while the app is open. */
    val queries = mutableStateMapOf<Section, String>()
    val advs = mutableStateMapOf<Section, Adv>()
    val hist = mutableStateMapOf<Section, Int>()

    /** Update state (see [UpdateManager]). */
    var updateRequired by mutableStateOf(UpdateManager.forced(app))
        private set
    var updateAvailable by mutableStateOf(UpdateManager.available(app))
        private set

    fun checkUpdate() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            withContext(Dispatchers.IO) { UpdateManager.check(ctx) }
            updateRequired = UpdateManager.forced(ctx)
            updateAvailable = UpdateManager.available(ctx)
            UpdateManager.notifyOnce(ctx)
        }
    }

    /** Selected row keys per section (only used by the premium plan). */
    val selection = mutableStateMapOf<Section, Set<String>>()

    // ---- UI state -----------------------------------------------------------------------------
    var job by mutableStateOf<JobState?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    var backups by mutableStateOf<List<BackupFile>>(emptyList())
        private set
    /** A backup file that was opened and waits for the user to choose what to restore. */
    var pendingImport by mutableStateOf<ParsedBackup?>(null)
        private set
    private var stagedSections: Set<Section>? = null
    /** Premium "custom restore" screen (choose people / items) is open. */
    var picking by mutableStateOf(false)
        private set
    val importDialogVisible get() = pendingImport != null && stagedSections == null && !picking

    fun rowsOf(s: Section): List<ItemRow> = when (s) {
        Section.CONTACTS -> contactRows
        Section.CALLS -> callRows
        Section.SMS -> smsRows
    }

    // ---- loading ------------------------------------------------------------------------------

    /** Settings screen: kept here so coming back from a sub page finds the same scroll position and open groups. */
    val settingsScroll = androidx.compose.foundation.ScrollState(0)
    val settingsOpen = androidx.compose.runtime.mutableStateMapOf("look" to true)
    var settingsSeen = false

    fun load() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            try {
                val d = withContext(Dispatchers.IO) { BackupEngine.readAllGranted(getApplication()) }
                applyData(d, keepSelection = data != null)
            } catch (e: Exception) {
                message = "خواندن اطلاعات گوشی ناموفق بود: ${e.message}"
            }
            loading = false
        }
    }

    private suspend fun applyData(d: BackupData, keepSelection: Boolean) {
        val ci = withContext(Dispatchers.Default) { Rows.callIndex(d) }
        val si = withContext(Dispatchers.Default) { Rows.smsIndex(d) }
        val cr = withContext(Dispatchers.Default) { Rows.contacts(d) }
        val kr = withContext(Dispatchers.Default) { Rows.calls(d, ci) }
        val sr = withContext(Dispatchers.Default) { Rows.sms(d, si) }
        callIndex = ci; smsIndex = si
        contactMap = d.contacts.associateBy { "c${it.id}" }
        data = d
        contactRows = cr; callRows = kr; smsRows = sr
        for (s in Section.values()) {
            val keys = rowsOf(s).map { it.key }.toSet()
            val old = selection[s]
            selection[s] = when {
                keepSelection && old != null -> old.intersect(keys)
                false -> keys
                else -> emptySet()
            }
        }
    }

    fun callsOf(row: ItemRow): List<CallItem> =
        row.norms.flatMap { callIndex[it].orEmpty() }.sortedByDescending { it.date }

    fun smsOf(row: ItemRow): List<SmsItem> =
        row.norms.flatMap { smsIndex[it].orEmpty() }.sortedByDescending { it.date }

    fun contactOf(row: ItemRow): ContactItem? = contactMap[row.key]

    // ---- selection ----------------------------------------------------------------------------

    /** Free users always export everything of a section; only premium users can narrow it down. */
    fun selectedKeys(s: Section): Set<String> =
        if (plan.canSelect) selection[s].orEmpty() else rowsOf(s).map { it.key }.toSet()

    fun setSelection(s: Section, keys: Set<String>) { selection[s] = keys }

    fun toggle(s: Section, key: String) {
        val cur = selection[s].orEmpty()
        selection[s] = if (key in cur) cur - key else cur + key
    }

    /** How many records an export of the current selection contains. */
    fun exportCount(s: Section): Int {
        val keys = selectedKeys(s)
        return rowsOf(s).sumOf { if (it.key in keys) (if (s == Section.CONTACTS) 1 else it.count) else 0 }
    }

    // ---- exporting ----------------------------------------------------------------------------

    private fun throttled(title: String): Report {
        var lastP = -2f
        var lastS = ""
        var top = -1f
        return { raw, s ->
            val f = if (raw < 0f) raw else maxOf(top, raw)   // the bar never goes back
            top = f
            if (s != lastS || abs(f - lastP) >= 0.01f || f >= 1f) {
                lastP = f; lastS = s
                job = JobState.Running(title, s, f)
            }
        }
    }

    fun subset(req: ExportRequest): BackupData {
        val d = data ?: return BackupData()
        val keys = req.keys

        /** null = take all of the section, otherwise the union of the numbers of the chosen rows. */
        fun norms(s: Section): Set<String>? {
            if (keys == null) return null
            val all = rowsOf(s)
            if (all.all { it.key in keys }) return null
            val out = HashSet<String>()
            all.forEach { if (it.key in keys) out.addAll(it.norms) }
            return out
        }

        val contacts = if (Section.CONTACTS in req.sections) {
            if (keys == null || contactRows.all { it.key in keys }) d.contacts
            else d.contacts.filter { "c${it.id}" in keys }
        } else emptyList()
        val calls = if (Section.CALLS in req.sections) {
            val n = norms(Section.CALLS)
            if (n == null) d.calls else d.calls.filter { personKey(it.number) in n }
        } else emptyList()
        val sms = if (Section.SMS in req.sections) {
            val n = norms(Section.SMS)
            if (n == null) d.sms else d.sms.filter { personKey(it.address) in n }
        } else emptyList()
        return BackupData(contacts, sms, calls)
    }

    private fun label(sections: Set<Section>) = when {
        sections.size >= 3 -> "full"
        Section.CONTACTS in sections -> "contacts"
        Section.CALLS in sections -> "calls"
        else -> "messages"
    }

    /** An encrypted file is never a readable VCF, so with a password set contacts go into the (restorable) encrypted format. */
    fun isVcf(req: ExportRequest) = req.sections == setOf(Section.CONTACTS) && settings.contactsVcf && !encOn

    /** Suggested file name for the system "save as" picker. */
    fun fileNameFor(req: ExportRequest) = BackupEngine.fileName(label(req.sections), isVcf(req), encOn)

    /** Only the contacts backup is free; calls and messages need the paid plan (also enforced here, not just in the UI). */
    private fun needsPaid(sections: Set<Section>) = !plan.isPaid && sections.any { it != Section.CONTACTS }

    fun export(req: ExportRequest, target: Target) {
        if (needsPaid(req.sections)) { message = "پشتیبان‌گیری از تماس‌ها و پیامک‌ها ویژه‌ی پریمیوم است."; return }
        val ctx = getApplication<Application>()
        val title = "در حال ساخت پشتیبان"
        job = JobState.Running(title, "آماده‌سازی…", -1f)
        viewModelScope.launch {
            val t0 = SystemClock.elapsedRealtime()
            try {
                val report = throttled(title)
                var from = 0f
                val d: BackupData
                if (req.refresh) {
                    d = withContext(Dispatchers.IO) {
                        BackupEngine.readAll(ctx) { f, s -> report(f * 0.5f, s) }
                    }
                    from = 0.5f
                } else {
                    d = withContext(Dispatchers.Default) { subset(req) }
                }
                val vcf = isVcf(req)
                val pwd: String? = if (encOn) BackupSecrets.get(ctx) else null
                if (encOn && pwd == null) error("رمز پشتیبان روی این گوشی در دسترس نیست. در تنظیمات، رمز را دوباره بگذارید.")
                val name = BackupEngine.fileName(label(req.sections), vcf, pwd != null)
                val mime = if (pwd != null) "application/octet-stream" else if (vcf) "text/x-vcard" else "application/json"
                var bytes = 0L
                var pruned = 0
                val saved = withContext(Dispatchers.IO) {
                    val writer = { out: OutputStream ->
                        val counting = CountingOutputStream(out)
                        val sink: OutputStream = if (pwd != null) BackupCrypto.encrypt(counting, pwd) else counting
                        BackupEngine.write(sink, d, req.sections, vcf, report, from, 1f)
                        sink.flush()
                        if (pwd != null) sink.close()          // writes the authentication tag
                        bytes = counting.count
                    }
                    val r = when (target) {
                        Target.Downloads -> BackupEngine.saveToDownloads(ctx, name, mime, writer)
                        is Target.Custom -> BackupEngine.saveToUri(ctx, target.uri, writer)
                    }
                    if (target == Target.Downloads) {
                        pruned = BackupEngine.prune(ctx, label(req.sections), settings.keepBackups, settings.keepMaxMb * 1_048_576L)
                    }
                    r
                }
                job = JobState.Running(title, "تمام شد", 1f)
                delay(max(700L, 1500L - (SystemClock.elapsedRealtime() - t0)))
                settings.markBackupNow()
                val reports = Section.values().filter { it in req.sections }.map { sec ->
                    val groups = People.groups(d, sec)
                    SectionReport(
                        sec, d.count(sec), d.count(sec), 0, 0, groups.size,
                        items = groups.map { g -> DetailItem(g.title, g.sub, g.count, 0) }
                    )
                }
                val notes = ArrayList<String>()
                if (pwd != null) notes += "فایل با AES-256 رمزنگاری شد. رمز را فراموش نکنید؛ بدون آن بازیابی ممکن نیست."
                if (pruned > 0) notes += "${pruned.fa()} پشتیبان قدیمی‌تر طبق تنظیم «نگه‌داری نسخه‌ها» پاک شد."
                job = JobState.Done(
                    "پشتیبان آماده است", true, emptyList(), saved.uri,
                    report = ResultReport(false, reports, saved.location, name, bytes, notes)
                )
                refreshBackups()
                if (req.refresh) applyData(d, keepSelection = true)
            } catch (e: Exception) {
                job = JobState.Done("ساخت پشتیبان ناموفق بود", false, listOf(e.message ?: "خطای نامشخص"))
            }
        }
    }

    // ---- importing ----------------------------------------------------------------------------

    /** A zip backup that was opened: its contents are listed with ticks. */
    var zipPlan by mutableStateOf<ZipPlan?>(null)
    /** Folders of a zip whose files still have to be put back (part of the same restore job and result). */
    private var pendingFiles: Pair<Uri, Set<String>>? = null
    var filesRunning by mutableStateOf(false)
        private set

    /** The person already chose in the zip checklist: no second restore dialog. */
    fun restoreZip(parsed: ParsedBackup?, sections: Set<Section>, uri: Uri, folders: Set<String>) {
        reimport = emptySet(); scan = null
        stagedSections = sections
        pendingImport = parsed
        pendingFiles = if (folders.isEmpty()) null else uri to folders
    }

    /** The default-SMS role was refused: restore everything else. */
    fun dropSms() { stagedSections = stagedSections?.minus(Section.SMS) }

    fun openBackupFile(uri: Uri, password: String? = null) {
        val ctx = getApplication<Application>()
        needPassword = null
        job = JobState.Running("در حال خواندن فایل", "بررسی فایل پشتیبان…", -1f)
        viewModelScope.launch {
            try {
                val zip = withContext(Dispatchers.IO) {
                    if (BackupZip.isZip(ctx, uri)) BackupZip.peek(ctx, uri) ?: error("not a backup") else null
                }
                val parsed = withContext<ParsedBackup?>(Dispatchers.IO) {
                    if (zip != null && zip.data == null) return@withContext null
                    val bytes = if (zip != null) zip.data!!
                        else ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                    val plain = if (BackupCrypto.isEncrypted(bytes)) {
                        if (password == null) throw NeedPassword()
                        BackupCrypto.decrypt(bytes, password)       // WrongPasswordException when wrong / damaged
                    } else bytes
                    val text = String(plain, Charsets.UTF_8)
                    if (Vcf.looksLikeVcf(text)) Vcf.read(text) else Codec.read(text)
                }
                job = null
                passwordError = false
                if (zip != null) {
                    zipPlan = ZipPlan(uri, parsed, zip.files.keys.groupingBy { it.substringBefore('/') }.eachCount())
                } else if (parsed == null || parsed.present.isEmpty()) message = "این فایل داده‌ای برای بازیابی ندارد."
                else beginImport(parsed)
            } catch (e: NeedPassword) {
                job = null; passwordError = false; needPassword = uri
            } catch (e: WrongPasswordException) {
                job = null; passwordError = true; needPassword = uri
            } catch (e: OutOfMemoryError) {
                job = null
                message = "حجم داده برای حافظه‌ی این گوشی زیاد است."
            } catch (e: Exception) {
                job = null
                message = if (e.message?.contains("newer format") == true)
                    "این فایل با نسخه‌ی جدیدتر برنامه ساخته شده. ابتدا Phone Backup را به‌روزرسانی کنید."
                else "فایل پشتیبان معتبر نیست.\n(فقط فایل‌های ساخته‌شده با همین برنامه و فایل مخاطبین VCF قابل بازیابی هستند.)"
            }
        }
    }

    /** What the phone already holds of the opened file (null while it is being checked or when it can't be read). */
    var scan by mutableStateOf<ImportScan?>(null)
        private set
    var scanning by mutableStateOf(false)
        private set
    private var reimport: Set<Section> = emptySet()

    /** A file was opened: first look at the phone to see which of its items already exist, then show the restore dialog. */
    private fun beginImport(parsed: ParsedBackup) {
        stagedSections = null; reimport = emptySet(); scan = null
        pendingImport = parsed
        scanning = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { BackupEngine.scan(getApplication(), parsed.data) }.getOrNull() }
            if (pendingImport === parsed) scan = r
            scanning = false
        }
    }

    fun cancelImport() { pendingFiles = null; pendingImport = null; stagedSections = null; picking = false; scan = null; scanning = false }

    fun openPicker() { picking = true }
    fun closePicker() { picking = false }

    /** Premium: restore only the chosen part of the file. */
    fun confirmCustom(data: BackupData, sections: Set<Section>) {
        val old = pendingImport ?: return
        pendingImport = ParsedBackup(data, sections, old.createdAt)
        stagedSections = sections
        picking = false
    }

    /** Called when the user confirmed which parts to restore. */
    fun stageImport(sections: Set<Section>, again: Set<Section> = emptySet()) { stagedSections = sections; reimport = again }

    fun needsSmsRole(): Boolean {
        val p = pendingImport ?: return false
        val s = stagedSections ?: return false
        return Section.SMS in s && p.data.sms.isNotEmpty() && !BackupEngine.isDefaultSmsApp(getApplication())
    }

    fun runImport() {
        val parsed = pendingImport
        val files = pendingFiles
        if (parsed == null && files == null) return
        val wanted = stagedSections.orEmpty()
        if (parsed != null && stagedSections == null) return
        fun has(p: String) = androidx.core.content.ContextCompat.checkSelfPermission(getApplication<Application>(), p) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val permitted = wanted.filter {
            when (it) {
                Section.CONTACTS -> has(android.Manifest.permission.WRITE_CONTACTS) && has(android.Manifest.permission.READ_CONTACTS)
                Section.CALLS -> has(android.Manifest.permission.WRITE_CALL_LOG) && has(android.Manifest.permission.READ_CALL_LOG)
                Section.SMS -> true          // the default-SMS-app role (asked before this) grants it
            }
        }.toSet()
        val sections = permitted.filter { plan.isPaid || it == Section.CONTACTS }.toSet()
        pendingImport = null
        stagedSections = null
        pendingFiles = null
        if (sections.isEmpty() && files == null) {
            message = if (permitted.isEmpty()) "دسترسی لازم برای بازیابی داده نشده است. آن را از تنظیمات برنامه فعال کنید."
                else "بازیابی تماس‌ها و پیامک‌ها ویژه‌ی پریمیوم است. بازیابی مخاطبین رایگان است."
            return
        }
        val ctx = getApplication<Application>()
        val title = "در حال بازیابی اطلاعات"
        val before = data
        job = JobState.Running(title, "آماده‌سازی…", 0f)
        viewModelScope.launch {
            val t0 = SystemClock.elapsedRealtime()
            try {
                val report = throttled(title)
                val share = if (files == null) 1f else if (sections.isEmpty()) 0f else 0.35f
                val r = if (parsed == null || sections.isEmpty()) null else withContext(Dispatchers.IO) {
                    BackupEngine.import(ctx, parsed.data, sections, settings.skipDuplicates, { f, s -> report(f * share, s) }, reimport)
                }
                var fileResult: FileResult? = null
                if (files != null) {
                    JobRunner.cancel = false
                    filesRunning = true
                    JobService.start(ctx, title)            // keeps a long copy alive in the background
                    try {
                        fileResult = withContext(Dispatchers.IO) {
                            BackupZip.restoreFiles(ctx, files.first, files.second, { f, s ->
                                val all = share + (1f - share) * f
                                report(all, s); JobService.update(ctx, title, s, all)
                            }) { JobRunner.cancel }
                        }
                    } finally {
                        filesRunning = false
                        JobService.finish(ctx, title, "")
                    }
                }
                job = JobState.Running(title, "تمام شد", 1f)
                delay(max(700L, 1500L - (SystemClock.elapsedRealtime() - t0)))
                val smsBack = Section.SMS in sections && BackupEngine.isDefaultSmsApp(ctx)
                val notes = ArrayList<String>()
                if (smsBack) notes += "همین حالا برنامه‌ی پیامک همیشگی‌تان را دوباره پیش‌فرض کنید؛ تا آن زمان پیام‌های چندرسانه‌ای (MMS) دریافت نمی‌شوند."
                if (Section.SMS in wanted && Section.SMS !in sections) notes += "پیامک‌ها بازیابی نشدند."
                if (JobRunner.cancel && files != null) notes += "بازیابی فایل‌ها متوقف شد."
                // before / after: only what actually changed
                val fresh = if (r == null) null else withContext(Dispatchers.IO) { BackupEngine.readAllGranted(ctx) }
                if (before != null && fresh != null) {
                    fun line(title: String, b: Int, a: Int) {
                        if (a != b) notes += "${tr(title)}: ${b.fa()} ${if (Lang.isFa) "←" else "→"} ${a.fa()}"
                    }
                    if (Section.CONTACTS in sections) line("مخاطبین", before.contacts.size, fresh.contacts.size)
                    if (Section.CALLS in sections) line("تماس‌ها", before.calls.size, fresh.calls.size)
                    if (Section.SMS in sections && r?.smsNeedDefaultRole == false) line("پیامک‌ها", before.sms.size, fresh.sms.size)
                }
                job = JobState.Done(
                    "بازیابی انجام شد", (r?.failed ?: 0) == 0 && (fileResult?.failed ?: 0) == 0, emptyList(), null, smsBack,
                    ResultReport(true, r?.reports.orEmpty(), footnotes = notes, files = fileResult)
                )
                if (fresh != null) applyData(fresh, keepSelection = true)
            } catch (e: Exception) {
                job = JobState.Done("بازیابی ناموفق بود", false, listOf(e.message ?: "خطای نامشخص"))
            }
        }
    }

    fun dismissJob() { job = null }

    // ---- saved backups ------------------------------------------------------------------------

    fun refreshBackups() {
        viewModelScope.launch {
            backups = try {
                withContext(Dispatchers.IO) { BackupEngine.listBackups(getApplication()) }
            } catch (e: Exception) { emptyList() }
        }
    }

    fun deleteBackup(f: BackupFile) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try { getApplication<Application>().contentResolver.delete(f.uri, null, null) > 0 }
                catch (e: Exception) { false }
            }
            if (!ok) message = "حذف انجام نشد. این فایل را با فایل‌منیجر پاک کنید."
            refreshBackups()
        }
    }
}
