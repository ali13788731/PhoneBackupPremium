package com.example.phonebackuppro

import android.Manifest
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Share
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// destinations
private const val D_LANDING = 0
private const val D_GOAL = 1
private const val D_TRANSFER = 2
private const val D_PICK = 3
private const val D_SEND = 4
private const val D_RECEIVE = 5
private const val D_RESET = 6
private const val D_RESTORE = 7
private const val D_PLANS = 8
private const val D_SETTINGS = 9
private const val D_ABOUT = 10
private const val D_PRIVACY = 11
private const val D_SIMPLE_AD = 12
private const val D_FILES = 13
private const val D_OEM = 14
private const val D_HISTORY = 15
private const val D_WIZARD = 16

private fun guideSteps(page: Int, backup: Boolean, language: AppLanguage): List<GuideStep> {
    fun step(title: String, description: String, enTitle: String, enDescription: String, anchor: String = "") =
        GuideStep(language.text(title, enTitle), language.text(description, enDescription), anchor)
    return when (page) {
    D_LANDING -> listOf(
        step("انتقال به گوشی دیگر", "برای جابه‌جایی مستقیم، همین برنامه را روی هر دو گوشی باز کنید.", "Phone-to-phone transfer", "Open Phone Backup on both phones to send files without internet.", "home-transfer"),
        step("پیش از ریست فکتوری", "این گزینه گوشی را ریست نمی‌کند؛ پشتیبان را خارج از حافظهٔ داخلی نگه دارید.", "Before a factory reset", "This does not reset your phone. Keep a copy of your backup outside its internal storage.", "home-reset"),
        step("تنظیمات و پلن‌ها", "زبان و ظاهر را در تنظیمات عوض کنید. مدیریت خرید از بخش پلن‌ها انجام می‌شود.", "Settings and plans", "Change the language and appearance in Settings. Manage purchases in Plans.")
    )
    D_TRANSFER -> listOf(
        step("گوشی مبدأ: ارسال", "ارسال را باز کنید، فایل‌ها را انتخاب کنید و با رادار یا QR به گیرنده وصل شوید.", "Sender phone", "Open Send, pick files and connect using the radar or QR scanner.", "transfer-send"),
        step("گوشی مقصد: دریافت", "دریافت را باز بگذارید تا QR و کد اتصال آماده شوند.", "Receiver phone", "Keep Receive open so the QR and pairing code are ready.", "transfer-receive")
    )
    D_PICK -> listOf(
        step("دستهٔ فایل را انتخاب کنید", "از نوار دسته‌ها به تصاویر، ویدیو، موسیقی یا داده‌ها بروید. چشم کنار فایل پیش‌نمایش را باز می‌کند.", "Browse by category", "Use the category rail to switch between photos, videos, music and data. The eye opens a preview.", "pick-categories"),
        step("جستجو و فیلتر", "جستجوی عمیق پوشه‌های بیشتری را می‌گردد. می‌توانید فرمت خاصی را نمایش دهید و نسخه‌های تکراری را پنهان کنید.", "Search and filter", "Deep search scans more folders. Filter by format or hide duplicate copies.", "pick-deep"),
        step(if (backup) "پشتیبان را ذخیره کنید" else "صف ارسال را مرور کنید", "نوار پایین پس از انتخاب نمایش داده می‌شود. قبل از ادامه فهرست انتخاب‌ها را مرور کنید.", if (backup) "Save your backup" else "Review your queue", "The bottom bar appears after a selection. Review your files before continuing.")
    )
    D_SEND -> listOf(
        step("رادار گیرنده‌ها", "نام گوشی مقصد را در رادار بزنید و کد نمایش‌داده‌شده روی گوشی او را وارد کنید.", "Find a receiver", "Tap the receiving phone on the radar and enter the code shown on that phone.", "send-radar"),
        step("اتصال با QR", "اسکنر را باز کنید و QR گیرنده را داخل کادر بگیرید.", "Pair with QR", "Open the scanner and point it at the receiver’s QR code.", "send-camera"),
        step("پیشرفت هر فایل", "صفحهٔ انتقال وضعیت هر فایل و نتیجهٔ نهایی را نشان می‌دهد.", "Track each file", "The transfer screen shows individual files and the final result.")
    )
    D_RECEIVE -> listOf(
        step("کد را به فرستنده نشان دهید", "فرستنده QR را اسکن می‌کند یا پس از لمس نام گوشی، کد ۸ نویسه‌ای را وارد می‌کند.", "Share the pairing code", "The sender scans this QR or enters the eight-character code after tapping your phone on the radar.", "receive-qr"),
        step("روش‌های اتصال", "در صورت نیاز بلوتوث را قابل مشاهده کنید. فایل‌های دریافتی در PhoneBackupPro ذخیره می‌شوند.", "Connection options", "Make Bluetooth discoverable if needed. Received files are saved in PhoneBackupPro.", "receive-paths")
    )
    D_RESET, D_RESTORE -> listOf(step("پشتیبان و بازیابی", "یک کپی بیرون از حافظهٔ داخلی نگه دارید. برای بازیابی، پشتیبان را جستجو یا دستی انتخاب کنید.", "Backup and restore", "Keep a copy outside internal storage. To restore it, scan for the backup or choose it manually."))
    D_PLANS -> listOf(step("انتخاب پلن", "انتقال فایل‌های معمولی رایگان است. خرید و بازیابی خرید از کافه‌بازار انجام می‌شود.", "Choose a plan", "Standard file transfer is free. Purchases and purchase restoration use Cafe Bazaar."))
    D_SETTINGS -> listOf(step("تنظیمات برنامه", "زبان، ظاهر، انیمیشن و اعلان‌ها را از اینجا تنظیم کنید.", "App settings", "Set your language, appearance, animations and notifications here."))
    D_HISTORY -> listOf(step("سوابق", "سوابق پشتیبان‌گیری را مرور کنید.", "History", "Review your backup history."))
    D_FILES -> listOf(step("مرکز پشتیبان پیشرفته", "پوشهٔ مقصد و نوع فایل‌ها را انتخاب کنید.", "Advanced backup", "Choose a destination folder and file types."))
    D_PRIVACY -> listOf(step("حریم خصوصی", "جزئیات مجوزها و محل نگهداری فایل‌ها را اینجا ببینید.", "Privacy", "See permission and storage details here."))
    D_OEM -> listOf(step("پایداری پشتیبان", "تنظیمات باتری سازنده را در صورت نیاز به پشتیبان خودکار بررسی کنید.", "Reliable backups", "Review manufacturer battery settings if scheduled backups are interrupted."))
    D_ABOUT -> listOf(step("اطلاعات برنامه", "نسخهٔ برنامه در این صفحه قرار دارد.", "App information", "Find the app version on this page."))
    D_SIMPLE_AD -> listOf(step("نسخهٔ ساده", "تفاوت نسخهٔ ساده و پیشرفته را مرور کنید.", "Basic edition", "Compare the basic and advanced editions."))
    else -> emptyList()
    }
}

private val DATA_PERMS = arrayOf(
    Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS,
    Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG,
    Manifest.permission.READ_SMS
)

private fun secPerms(s: Section): Array<String> = when (s) {
    Section.CONTACTS -> arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
    Section.CALLS -> arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)
    Section.SMS -> arrayOf(Manifest.permission.READ_SMS)
}

private fun mediaPerms(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO
    ) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

/** Live "is the internet on" flag. */
@Composable
private fun rememberOnline(): State<Boolean> {
    val ctx = LocalContext.current
    val cm = remember { ctx.getSystemService(ConnectivityManager::class.java) }
    fun now(): Boolean {
        val n = cm.activeNetwork ?: return false
        return cm.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
    val st = remember { mutableStateOf(now()) }
    DisposableEffect(Unit) {
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { st.value = now() }
            override fun onLost(network: Network) { st.value = now() }
            override fun onCapabilitiesChanged(network: Network, c: NetworkCapabilities) { st.value = now() }
        }
        try { cm.registerDefaultNetworkCallback(cb) } catch (_: Exception) { }
        onDispose { runCatching { cm.unregisterNetworkCallback(cb) } }
    }
    return st
}

private fun toFound(ctx: Context, it: PickItem): FoundFile {
    val abs = it.file?.absolutePath ?: it.path
    var label = "internal"
    var rel = abs.trimStart('/')
    val root = FileScanner.roots(ctx).firstOrNull { (_, f) -> abs.startsWith(f.absolutePath + "/") }
    if (root != null) { label = root.first; rel = abs.removePrefix(root.second.absolutePath + "/") }
    if (it.cat == PCat.APPS && it.id.startsWith("app:")) { label = "internal"; rel = "PhoneBackupPro/Apps/${it.pkg}.apk" }
    return FoundFile("$label/$rel", it.size, it.date, FileScanner.kindOf(it.name) ?: FileKind.OTHER, it.file, it.uri, it.hidden)
}

/**
 * The whole app after the splash: first-run internet + Bazaar check, congratulation, the two big choices, and every
 * flow behind them (SHAREit-like transfer, reset backup / restore, plans, privacy...).
 */
@Composable
fun FlowRoot(vm: MainViewModel, adv: AdvancedViewModel, lib: LibraryViewModel, rs: RestoreSearch, billing: BillingManager, onSplashDone: () -> Unit = {}) {
    val language = LocalLanguage.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val anim = vm.settings.animations
    val online by rememberOnline()
    val flowPrefs = remember { ctx.getSharedPreferences("flow", Context.MODE_PRIVATE) }

    var splashDone by rememberSaveable { mutableStateOf(false) }
    var skipGate by rememberSaveable { mutableStateOf(false) }
    var welcomeDone by rememberSaveable { mutableStateOf(false) }
    var stackS by rememberSaveable { mutableStateOf("") }
    var purpose by rememberSaveable { mutableIntStateOf(0) }       // 0 = send to another phone, 1 = factory-reset backup
    var highlightPro by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var preparingSend by remember { mutableStateOf(false) }

    val stack = if (stackS.isEmpty()) emptyList() else stackS.split(",").mapNotNull { it.toIntOrNull() }
    val top = stack.lastOrNull() ?: D_LANDING
    fun push(d: Int) { stackS = (stack + d).joinToString(",") }
    fun pop() {
        if (top == D_SEND || top == D_RECEIVE) { P2P.cancel(); P2P.dismiss() }
        if (top == D_SEND) lib.outgoing = null
        stackS = stack.dropLast(1).joinToString(",")
    }
    fun openPlans(pro: Boolean) { highlightPro = pro; push(D_PLANS) }

    var rationale by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    fun withRationale(title: String, text: String, go: () -> Unit) { rationale = Triple(title, text, go) }
    var saveFor by remember { mutableStateOf<ExportRequest?>(null) }
    var pendingReq by remember { mutableStateOf<ExportRequest?>(null) }
    var pendingBackup by remember { mutableStateOf<DataChoice?>(null) }
    var pendingRestoreFiles by remember { mutableStateOf(false) }

    fun has(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    fun secGranted(s: Section) = secPerms(s).all { has(it) }
    val mediaGranted = run { tick.hashCode(); mediaPerms().all { has(it) } }
    val cameraGranted = run { tick.hashCode(); has(Manifest.permission.CAMERA) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++; billing.refresh() }
    LaunchedEffect(Unit) { vm.checkUpdate() }
    LaunchedEffect(online) { if (online && !vm.plan.checkedBefore() && !billing.checkDone) billing.recheck() }
    LaunchedEffect(vm.plan.isPaid) { if (vm.plan.isPaid) androidx.core.app.NotificationManagerCompat.from(ctx).cancel(Notifier.ID_PROMO) }
    LaunchedEffect(top, tick) { if (top == D_PICK && Section.values().any { secGranted(it) }) vm.load() }

    // ---- permission plumbing ----
    var permCb by remember { mutableStateOf<((Map<String, Boolean>) -> Unit)?>(null) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        permCb?.invoke(r); permCb = null; tick++
    }
    fun requestPerms(perms: Array<String>, then: (Boolean) -> Unit) {
        if (permCb != null) return
        val missing = perms.filterNot { has(it) }
        if (missing.isEmpty()) { then(true); return }
        val requestable = missing.filterNot { ctx.needsPermissionSettings(it) }.toTypedArray()
        if (requestable.isEmpty()) { ctx.openPermissionSettings(); then(false); return }
        permCb = { r -> then(perms.all { r[it] == true || has(it) }) }
        ctx.recordPermissions(requestable)
        runCatching { permLauncher.launch(requestable) }.onFailure { permCb = null; then(false) }
    }
    fun openAllFilesSettings() {
        if (Build.VERSION.SDK_INT >= 30) {
            val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", ctx.packageName, null))
            runCatching { ctx.startActivity(i) }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
        }
    }
    fun askAllFiles() = withRationale(
        language.text("دسترسی به همهٔ فایل‌ها", "All files access"),
        language.text("برای جستجوی عمیق در پوشه‌های بیشتر، این مجوز را در تنظیمات اندروید فعال کنید. جستجو چیزی ارسال نمی‌کند.", "Allow all files access in Android Settings to scan more folders. The scan does not send any files.")
    ) { openAllFilesSettings() }
    // ---- first launch: the PermissionWizard asks the permissions one by one (see below) ----
    var wizardDone by rememberSaveable { mutableStateOf(flowPrefs.getBoolean("wizardDone", false)) }

    fun askSection(s: Section) {
        val (t, x) = when (s) {
            Section.CONTACTS -> "دسترسی به مخاطبین" to "برای نمایش مخاطبین و ساختن پشتیبان یا ارسال آن‌ها به گوشی دیگر (و نوشتن‌شان هنگام بازیابی) به این دسترسی نیاز داریم. اطلاعات فقط روی همین گوشی خوانده می‌شود."
            Section.CALLS -> "دسترسی به تاریخچه‌ی تماس‌ها" to "برای پشتیبان‌گیری/انتقال تماس‌ها و برگرداندن‌شان هنگام بازیابی. اطلاعات فقط روی همین گوشی خوانده می‌شود."
            Section.SMS -> "دسترسی به پیامک‌ها" to "برای پشتیبان‌گیری/انتقال پیامک‌ها. (برای نوشتن پیامک هنگام بازیابی، اندروید جداگانه فقط اجازه‌ی «برنامه‌ی پیش‌فرض پیامک» را می‌خواهد.)"
        }
        withRationale(t, x) { requestPerms(secPerms(s)) { ok -> if (ok) vm.load() } }
    }
    fun askMedia() = withRationale(
        language.text("دسترسی به تصاویر، ویدیوها و صدا", "Media access"),
        language.text("برای مرور و پیش‌نمایش رسانه‌های روی گوشی این دسترسی لازم است. بدون انتخاب شما فایلی ارسال نمی‌شود.", "Allow access to browse and preview media on this phone. Nothing is sent unless you select it.")
    ) { requestPerms(mediaPerms()) { } }
    fun askCamera() = withRationale(
        language.text("دسترسی به دوربین", "Camera access"),
        language.text("دوربین فقط برای اسکن QR گیرنده استفاده می‌شود؛ هیچ عکسی ذخیره یا ارسال نمی‌شود.", "The camera only scans the receiver’s QR code. No photo is saved or sent.")
    ) { requestPerms(arrayOf(Manifest.permission.CAMERA)) { } }
    fun ensureWrite(then: () -> Unit) {
        val need = DATA_PERMS.filter { !has(it) }
        if (need.isEmpty()) then()
        else withRationale(
            "اجازه‌ی بازیابی اطلاعات",
            "برای نوشتن مخاطبین، تماس‌ها و پیامک‌های فایل پشتیبان در این گوشی به این دسترسی‌ها نیاز داریم. فقط همان چیزی که شما در پنجره‌ی بازیابی تأیید کنید نوشته می‌شود."
        ) { requestPerms(need.toTypedArray()) { ok -> if (ok) then() else vm.message = "بدون این دسترسی‌ها بازیابی ممکن نیست." } }
    }

    // ---- launchers ----
    val onSaved = { uri: Uri? ->
        val req = pendingReq; pendingReq = null
        if (uri != null && req != null) vm.export(req, Target.Custom(uri))
    }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), onSaved)
    val saveVcf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-vcard"), onSaved)
    val saveEnc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream"), onSaved)
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> if (uri != null) vm.openBackupFile(uri) }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.runImport() }
    val mediaLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val calendarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) adv.export(Act.CALENDAR) else adv.result = "بدون دسترسی به تقویم، خروجی گرفته نمی‌شود."
    }
    val calendarRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) adv.restoreCalendar() else adv.result = "بدون دسترسی به تقویم، بازیابی انجام نمی‌شود."
    }

    fun runAdvancedBackup(ch: DataChoice) {
        val tree = adv.folder ?: return
        val files = lib.selected.toList()
        JobRunner.start(ctx, "پشتیبان‌گیری پیشرفته") { report ->
            var dataNote = ""
            if (ch.sections.isNotEmpty()) {
                val d = vm.subset(ExportRequest(ch.sections, ch.keys))
                val bo = ByteArrayOutputStream()
                Codec.writeJson(bo, d, ch.sections) { }
                var bytes = bo.toByteArray()
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                var name = "PhoneBackupPro_data_$stamp.json"
                var mime = "application/json"
                val pwd = if (vm.encOn) BackupSecrets.get(ctx) else null
                if (pwd != null) { bytes = BackupCrypto.encrypt(bytes, pwd); name = "PhoneBackupPro_data_$stamp.pbpenc"; mime = "application/octet-stream" }
                val ok = FileBackup.writeRaw(ctx, tree, name, mime, bytes)
                dataNote = if (ok) "اطلاعات (مخاطبین/تماس/پیامک) ذخیره شد: $name\n" else "ذخیره‌ی اطلاعات مخاطبین/تماس/پیامک ناموفق بود.\n"
            }
            if (files.isEmpty()) dataNote.ifEmpty { "چیزی برای پشتیبان انتخاب نشده بود." }
            else {
                val r = FileBackup.backup(ctx, tree, files.map { toFound(ctx, it) }, emptySet(), report) { JobRunner.cancel }
                dataNote + "کپی‌شده: ${r.done.fa()} • ردشده: ${r.skipped.fa()} • ناموفق: ${r.failed.fa()}\nحجم: ${formatSize(r.bytes)}" +
                    if (JobRunner.cancel) "\nمتوقف شد؛ دفعه‌ی بعد از همین‌جا ادامه می‌دهد." else ""
            }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        val ch = pendingBackup
        val restoreFiles = pendingRestoreFiles
        pendingBackup = null; pendingRestoreFiles = false
        if (uri != null) {
            adv.chooseFolder(uri)
            if (restoreFiles) adv.restoreFiles()
            else if (ch != null) runAdvancedBackup(ch)
        }
    }

    fun startRestore() {
        if (vm.needsSmsRole()) {
            val rm = ctx.getSystemService(RoleManager::class.java)
            roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_SMS))
        } else vm.runImport()
    }

    fun clearPick() {
        lib.clearSelection()
        Section.values().forEach { vm.setSelection(it, emptySet()) }
    }

    fun sendNow(ch: DataChoice) {
        if (preparingSend) return
        preparingSend = true
        val picks = lib.selected.toList()
        scope.launch {
            try {
                val blob = if (ch.sections.isEmpty()) null else withContext(Dispatchers.Default) {
                    val d = vm.subset(ExportRequest(ch.sections, ch.keys))
                    val bo = ByteArrayOutputStream()
                    Codec.writeJson(bo, d, ch.sections) { }
                    bo.toByteArray()
                }
                if (stackS.split(",").lastOrNull()?.toIntOrNull() == D_PICK) {
                    P2P.dismiss()
                    lib.outgoing = OutgoingTransfer(picks, blob)
                    push(D_SEND)
                }
            } finally {
                preparingSend = false
            }
        }
    }

    fun backupNow(ch: DataChoice) {
        if (!vm.settings.advancedMode) { saveFor = ExportRequest(ch.sections, ch.keys); return }
        if (adv.folder == null) { pendingBackup = ch; folderLauncher.launch(null) } else runAdvancedBackup(ch)
    }

    fun openFeature(f: Feature) {
        when (f.act) {
            Act.SECTION -> { clearPick(); purpose = 0; push(D_PICK) }
            Act.NONE -> Unit
            Act.TRANSFER -> push(D_TRANSFER)
            else -> { adv.preset(f); push(D_FILES) }
        }
    }

    BackHandler(enabled = splashDone && top != D_LANDING) { pop() }
    BackHandler(enabled = vm.picking) { vm.closePicker() }

    // ---- what the gate says ----
    val needGate = !vm.plan.checkedBefore() && !billing.checkDone && !skipGate
    val firstFree = !flowPrefs.getBoolean("welcomedFree", false)
    // the welcome / congratulation screen is shown ONE time only (paid: until it was thanked; free: first run)
    val showWelcome = !welcomeDone && firstFree

    AppBackground {
        AnimatedContent(
            targetState = if (!splashDone) -1 else if (vm.updateRequired) -2 else if (!wizardDone) -5 else if (needGate) -3 else if (showWelcome) -4 else top,
            transitionSpec = {
                if (anim) (fadeIn(tween(320)) + slideInHorizontally(tween(320)) { it / 14 }) togetherWith fadeOut(tween(160))
                else EnterTransition.None togetherWith ExitTransition.None
            },
            label = "flow"
        ) { key ->
            PageGuide("$key:${key == D_PICK && purpose == 1}", remember(key, purpose, language) { guideSteps(key, purpose == 1, language) }, key == top, anim) { _ ->
                when (key) {
                    -1 -> SplashScreen(animated = anim) { splashDone = true; onSplashDone() }
                    -5 -> PermissionWizard(onFinished = {
                        flowPrefs.edit().putBoolean("wizardDone", true).putBoolean("permsAsked", true).apply()
                        wizardDone = true; tick++
                    })
                    D_WIZARD -> PermissionWizard(onFinished = { tick++; pop() }, onExit = { pop() })
                    -2 -> ForceUpdateScreen(onUpdate = { UpdateManager.openStore(ctx) })
                    -3 -> if (!online) NoInternetScreen(onSettings = { runCatching { ctx.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } }, onSkip = { skipGate = true })
                    else ConnectingScreen(billing.connectFailed, onRetry = { billing.recheck() }, onSkip = { skipGate = true })
                    -4 -> WelcomeScreen(
                        tier = vm.plan.tier,
                        onContinue = { welcomeDone = true; vm.plan.markThanked(); flowPrefs.edit().putBoolean("welcomedFree", true).apply() },
                        onPlans = { welcomeDone = true; vm.plan.markThanked(); flowPrefs.edit().putBoolean("welcomedFree", true).apply(); openPlans(true) }
                    )
                    D_LANDING -> HubScreen(
                        tier = vm.plan.tier,
                        onTransfer = { push(D_TRANSFER) },
                        onReset = { if (vm.plan.isPro) { vm.settings.updateAdvancedMode(true); push(D_RESET) } else openPlans(true) },
                        onPlans = { openPlans(vm.plan.isPaid) },
                        onSettings = { push(D_SETTINGS) },
                        onPrivacy = { push(D_PRIVACY) },
                        onAbout = { push(D_ABOUT) }
                    )
                    D_TRANSFER -> TransferHomeScreen(
                        onBack = { pop() },
                        onSend = { purpose = 0; clearPick(); push(D_PICK) },
                        onReceive = { P2P.dismiss(); push(D_RECEIVE) }
                    )
                    D_RESET -> ResetHomeScreen(
                        advanced = vm.settings.advancedMode, onBack = { pop() },
                        onCreate = { purpose = 1; clearPick(); push(D_PICK) },
                        onRestore = { ensureWrite { push(D_RESTORE) } }
                    )
                    D_PICK -> PickScreen(
                        lib = lib, vm = vm, advanced = purpose == 0 || vm.settings.advancedMode,
                        title = if (purpose == 0) language.text("انتخاب برای ارسال", "Choose files to send") else language.text("انتخاب برای پشتیبان", "Choose files to back up"),
                        nextLabel = if (purpose == 0) language.text("ارسال", "Send") else language.text("ساخت پشتیبان", "Back up"),
                        nextIcon = if (purpose == 0) Icons.Rounded.Share else Icons.Rounded.Backup,
                        mediaGranted = mediaGranted,
                        dataGranted = { s -> run { tick.hashCode(); secGranted(s) } },
                        onBack = { pop() },
                        onNext = { val ch = dataChoice(vm); if (purpose == 0) sendNow(ch) else backupNow(ch) },
                        onPaywall = { pro -> openPlans(pro) },
                        onNeedMedia = { askMedia() },
                        onNeedData = { s -> askSection(s) },
                        onAllFiles = { askAllFiles() }
                    )
                    D_SEND -> {
                        val payload = lib.outgoing
                        if (payload == null && top == D_SEND) LaunchedEffect(Unit) { pop() }
                        if (payload != null) SendScreen(payload.items, payload.data, cameraGranted, onNeedCamera = { askCamera() }, onBack = { pop() })
                    }
                    D_RECEIVE -> ReceiveScreen(vm, onBack = { pop() }, onNeedNearby = { requestPerms(P2P.senderPermissions()) { } })
                    D_RESTORE -> RestoreSearchScreen(
                        rs = rs, onBack = { pop() },
                        onOpenData = { h -> vm.openBackupFile(Uri.fromFile(File(h.path))) },
                        onRestoreFiles = { _ ->
                            if (!vm.plan.isPro) openPlans(true) else { pendingRestoreFiles = true; folderLauncher.launch(null) }
                        },
                        onPickManual = { openLauncher.launch(arrayOf("application/json", "text/x-vcard", "text/vcard", "*/*")) },
                        onAllFiles = { askAllFiles() }
                    )
                    D_PLANS -> PlansScreen(vm.plan, billing, highlightPro) { pop() }
                    D_PRIVACY -> PrivacyScreen { pop() }
                    D_SETTINGS -> SettingsScreen(
                        vm, onBack = { pop() }, onOemGuide = { push(D_OEM) }, onTransfer = { push(D_TRANSFER) }, onSimpleApp = { push(D_SIMPLE_AD) },
                        onAllFiles = { askAllFiles() }, onPlans = { openPlans(vm.plan.isPaid) }, onPrivacy = { push(D_PRIVACY) }, onAbout = { push(D_ABOUT) },
                        onPermissionWizard = { push(D_WIZARD) }
                    )
                    D_OEM -> OemGuideScreen(onBack = { pop() })
                    D_ABOUT -> AboutScreen(
                        onBack = { pop() },
                        onAppSettings = { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) }
                    )
                    D_HISTORY -> HistoryScreen(vm, onBack = { pop() }, onPlan = { push(D_PLANS) })
                    D_SIMPLE_AD -> SimpleAppAdScreen(onBack = { pop() })
                    D_FILES -> AdvancedCenter(
                        adv, onBack = { pop() },
                        onPickFolder = { folderLauncher.launch(null) },
                        onMediaPermission = { mediaLauncher.launch(mediaPerms()) },
                        onAllFiles = { askAllFiles() },
                        onCalendarPermission = {
                            if (has(Manifest.permission.READ_CALENDAR)) adv.export(Act.CALENDAR) else calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                        },
                        onCalendarRestore = {
                            val need = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                            if (need.all { has(it) }) adv.restoreCalendar() else calendarRestoreLauncher.launch(need)
                        }
                    )
                    else -> Unit
                }
            }
        }
    }

    // ---- overlays ----
    rationale?.let { (title, text, go) ->
        AppDialog(onDismiss = { rationale = null }) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = Ty.h2, color = pal.text)
                Spacer(Modifier.height(10.dp))
                Text(text, style = Ty.body, color = pal.textDim)
                Spacer(Modifier.height(18.dp))
                GradientButton(language.text("ادامه", "Continue"), { rationale = null; go() }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SoftButton(language.text("الان نه", "Not now"), { rationale = null }, Modifier.fillMaxWidth())
            }
        }
    }

    saveFor?.let { req ->
        SaveTargetDialog(
            isPaid = vm.plan.isPaid,
            onDownloads = { saveFor = null; vm.export(req, Target.Downloads) },
            onCustom = {
                saveFor = null
                pendingReq = req
                val name = vm.fileNameFor(req)
                if (vm.isVcf(req)) saveVcf.launch(name) else if (vm.encOn) saveEnc.launch(name) else saveJson.launch(name)
            },
            onLocked = { saveFor = null; openPlans(false) },
            onDismiss = { saveFor = null }
        )
    }

    if (vm.picking && vm.pendingImport != null) {
        RestorePicker(
            parsed = vm.pendingImport!!,
            onConfirm = { data, sections -> ensureWrite { vm.confirmCustom(data, sections); startRestore() } },
            onClose = { vm.closePicker() }
        )
    } else if (vm.importDialogVisible) {
        ImportDialog(
            parsed = vm.pendingImport!!,
            isPaid = vm.plan.isPaid,
            onConfirm = { sections -> ensureWrite { vm.stageImport(sections); startRestore() } },
            onCustom = { vm.openPicker() },
            onUpgrade = { openPlans(false) },
            onCancel = { vm.cancelImport() }
        )
    }

    JobOverlay(
        job = vm.job,
        canShare = vm.plan.isPaid,
        onDismiss = { vm.dismissJob() },
        onShare = { uri ->
            val send = Intent(Intent.ACTION_SEND).apply { type = "*/*"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            runCatching { ctx.startActivity(Intent.createChooser(send, "اشتراک‌گذاری پشتیبان").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        },
        onLockedShare = { openPlans(false) },
        onSmsSettings = { ctx.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
    )

    // long file jobs (advanced backup / restore): ring + stop button, then the result
    var showThanks by remember { mutableStateOf(false) }
    LaunchedEffect(splashDone, welcomeDone, billing.ownedConfirmed, vm.plan.isPaid) {
        if (splashDone && welcomeDone && billing.ownedConfirmed && vm.plan.needsThanks() && flowPrefs.getBoolean("welcomedFree", false).not()) showThanks = true
    }
    if (showThanks) PremiumThanksDialog { showThanks = false; vm.plan.markThanked() }
    val busy = JobRunner.busy
    if (busy != null) {
        Box(
            Modifier.fillMaxSize().background(pal.bg).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
            contentAlignment = Alignment.Center
        ) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                RingProgress(JobRunner.progress, Modifier.size(190.dp)) {
                    Text(if (JobRunner.progress >= 0f) "${(JobRunner.progress * 100).toInt().fa()}٪" else "…", style = Ty.big, color = pal.text)
                }
                Spacer(Modifier.height(18.dp))
                Text(busy, style = Ty.h2, color = pal.text)
                Text(JobRunner.stage, style = Ty.small, color = pal.textDim)
                Spacer(Modifier.height(16.dp))
                SoftButton("توقف", { JobRunner.cancel = true }, Modifier.fillMaxWidth())
            }
        }
    }
    JobRunner.result?.let { MessageDialog(it) { JobRunner.result = null } }
    adv.result?.let { if (busy == null) MessageDialog(it) { adv.result = null } }

    vm.needPassword?.let { u -> PasswordPromptDialog(vm.passwordError, { vm.openBackupFile(u, it) }, { vm.cancelPassword() }) }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    billing.message?.let { MessageDialog(it) { billing.message = null } }
}
