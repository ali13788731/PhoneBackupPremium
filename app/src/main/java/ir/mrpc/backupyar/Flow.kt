package ir.mrpc.backupyar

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
    if (it.cat == PCat.APPS && it.id.startsWith("app:")) { label = "internal"; rel = "BackupYar/Apps/${it.pkg}.${it.ext}" }
    return FoundFile("$label/$rel", it.size, it.date, FileScanner.kindOf(it.name) ?: FileKind.OTHER, it.file, it.uri, it.hidden)
}

/**
 * The whole app after the splash: first-run internet + Bazaar check, congratulation, the two big choices, and every
 * flow behind them (SHAREit-like transfer, reset backup / restore, plans, privacy...).
 */
@Composable
fun FlowRoot(vm: MainViewModel, adv: AdvancedViewModel, lib: LibraryViewModel, rs: RestoreSearch, billing: BillingManager, onSplashDone: () -> Unit = {}) {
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

    val stack = if (stackS.isEmpty()) emptyList() else stackS.split(",").mapNotNull { it.toIntOrNull() }
    val top = stack.lastOrNull() ?: D_LANDING
    fun push(d: Int) {
        val to = if ((d == D_RESET || d == D_RESTORE) && !vm.plan.isPro) D_PLANS else d
        stackS = (stack + to).joinToString(",")
    }
    fun pop() {
        if (top == D_SEND || top == D_RECEIVE) { P2P.cancel(); P2P.dismiss() }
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
        permCb = { r -> then(perms.all { r[it] == true || has(it) }) }
        permLauncher.launch(perms)
    }
    fun openAllFilesSettings() {
        if (Build.VERSION.SDK_INT >= 30) {
            val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", ctx.packageName, null))
            runCatching { ctx.startActivity(i) }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
        }
    }
    fun askAllFiles() = withRationale(
        "دسترسی به همه‌ی فایل‌ها",
        "برای جستجوی عمیق (پوشه‌های مخفی، تلگرام، ایتا، اسناد و فایل‌های بدون پسوند) اندروید باید این دسترسی را در صفحه‌ی تنظیمات به برنامه بدهد. فقط برای پیدا کردن فایل‌ها روی همین گوشی است؛ هیچ فایلی بدون انتخاب شما جایی ارسال نمی‌شود."
    ) { openAllFilesSettings() }
    // ---- first launch: the PermissionWizard asks the permissions one by one (see below) ----
    var wizardDone by rememberSaveable { mutableStateOf(flowPrefs.getBoolean("wizardDone", false)) }
    LaunchedEffect(splashDone, wizardDone) { if (splashDone && wizardDone && mediaPerms().all { has(it) }) lib.preloadAll() }
    // permission granted later (settings screen) -> load immediately
    LaunchedEffect(mediaGranted) { if (mediaGranted) lib.preloadAll() }

    fun askSection(s: Section) {
        val (t, x) = when (s) {
            Section.CONTACTS -> "دسترسی به مخاطبین" to "برای نمایش مخاطبین و ساختن پشتیبان یا ارسال آن‌ها به گوشی دیگر (و نوشتن‌شان هنگام بازیابی) به این دسترسی نیاز داریم. اطلاعات فقط روی همین گوشی خوانده می‌شود."
            Section.CALLS -> "دسترسی به تاریخچه‌ی تماس‌ها" to "برای پشتیبان‌گیری/انتقال تماس‌ها و برگرداندن‌شان هنگام بازیابی. اطلاعات فقط روی همین گوشی خوانده می‌شود."
            Section.SMS -> "دسترسی به پیامک‌ها" to "برای پشتیبان‌گیری/انتقال پیامک‌ها. (برای نوشتن پیامک هنگام بازیابی، اندروید جداگانه فقط اجازه‌ی «برنامه‌ی پیش‌فرض پیامک» را می‌خواهد.)"
        }
        withRationale(t, x) {
            requestPerms(secPerms(s)) { ok ->
                if (ok) vm.load()
                else if (permanentlyDenied(ctx, secPerms(s))) withRationale(
                    "فعال‌سازی از تنظیمات",
                    "اندروید پنجره‌ی اجازه را نشان نمی‌دهد. در صفحه‌ی بعد «دسترسی‌ها» را باز کنید و این مورد را روشن کنید. اگر خاکستری بود، از منوی سه‌نقطه‌ی بالا «اجازه‌ی تنظیمات محدودشده» را بزنید."
                ) { openAppSettings(ctx) }
            }
        }
    }
    fun askMedia() = withRationale(
        "دسترسی به تصاویر، ویدیوها و صدا",
        "برای نمایش فهرست و پیش‌نمایش رسانه‌ها تا انتخاب و منتقل کنید. برنامه فقط روی همین گوشی می‌خواند و چیزی را بدون انتخاب شما جایی نمی‌فرستد."
    ) {
        requestPerms(mediaPerms()) { ok ->
            lib.reloadMedia()
            if (!ok && permanentlyDenied(ctx, mediaPerms())) withRationale(
                "فعال‌سازی از تنظیمات", "اندروید پنجره‌ی اجازه را نشان نمی‌دهد. در صفحه‌ی بعد «دسترسی‌ها» را باز کنید و این مورد را روشن کنید."
            ) { openAppSettings(ctx) }
        }
    }
    fun askCamera() = withRationale(
        "دسترسی به دوربین",
        "فقط برای اسکن QR گوشی فرستنده. تصویر دوربین فقط روی صفحه تحلیل می‌شود؛ هیچ عکسی ذخیره یا ارسال نمی‌شود."
    ) { requestPerms(arrayOf(Manifest.permission.CAMERA)) { } }
    fun ensureWrite(then: () -> Unit) {
        val need = DATA_PERMS.filter { !has(it) }
        if (need.isEmpty()) then()
        else withRationale(
            "اجازه‌ی بازیابی اطلاعات",
            "برای نوشتن مخاطبین، تماس‌ها و پیامک‌های فایل پشتیبان در این گوشی به این دسترسی‌ها نیاز داریم. فقط همان چیزی که شما در پنجره‌ی بازیابی تأیید کنید نوشته می‌شود."
        ) { requestPerms(need.toTypedArray()) { then() } }   // whatever was refused is left out of the restore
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
    var smsRefused by remember { mutableStateOf(false) }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        scope.launch {
            var waited = 0
            while (waited < 12 && !BackupEngine.isDefaultSmsApp(ctx)) { kotlinx.coroutines.delay(250); waited++ }   // some phones apply it late
            if (vm.needsSmsRole()) smsRefused = true else vm.runImport()
        }
    }
    val mediaLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val calendarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) adv.export(Act.CALENDAR) else adv.result = "بدون دسترسی به تقویم، خروجی گرفته نمی‌شود."
    }
    val calendarRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) adv.restoreCalendar() else adv.result = "بدون دسترسی به تقویم، بازیابی انجام نمی‌شود."
    }

    fun runAdvancedBackup(ch: DataChoice) {
        val tree = adv.folder ?: return
        val chosen = lib.selected.toList()
        val started = JobRunner.start(ctx, "ساخت فایل پشتیبان") { report ->
            val files = SplitApks.bundle(ctx, chosen)
            if (files.isEmpty() && ch.sections.isEmpty()) "چیزی برای پشتیبان انتخاب نشده بود."
            else {
                val d = if (ch.sections.isEmpty()) null else vm.subset(ExportRequest(ch.sections, ch.keys))
                val pwd = if (vm.encOn && d != null) BackupSecrets.get(ctx) ?: error("رمز پشتیبان روی این گوشی در دسترس نیست. در تنظیمات، رمز را دوباره بگذارید.") else null
                val msg = BackupZip.write(ctx, tree, files, files.map { toFound(ctx, it).rel }, d, ch.sections, pwd, report) { JobRunner.cancel }
                // otherwise the "no backup for a while" reminder keeps firing after a real backup
                if (!JobRunner.cancel) vm.settings.markBackupNow()
                msg
            }
        }
        if (!started) vm.message = "یک کار دیگر در حال انجام است. بعد از تمام شدن آن دوباره امتحان کنید."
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

    var packing by remember { mutableStateOf(false) }
    fun sendNow(ch: DataChoice) {
        if (packing) return
        // free preview: the whole flow can be tried, but only a few files go at once
        if (!vm.plan.isPro && lib.selected.size > Config.FREE_SEND_FILES) {
            vm.message = "نسخه‌ی رایگان در هر ارسال تا ${Config.FREE_SEND_FILES.fa()} فایل می‌فرستد. برای ارسال نامحدود پریمیوم را فعال کنید."
            openPlans(true); return
        }
        val go = {
            packing = true
            scope.launch {
                val blob = if (ch.sections.isEmpty()) null else withContext(Dispatchers.Default) {
                    val d = vm.subset(ExportRequest(ch.sections, ch.keys))
                    val bo = ByteArrayOutputStream()
                    Codec.writeJson(bo, d, ch.sections) { }
                    bo.toByteArray()
                }
                val chosen = lib.selected.toList()
                val items = withContext(Dispatchers.IO) { SplitApks.bundle(ctx, chosen) }
                P2P.dismiss()
                P2P.prepareSend(items, blob)
                packing = false
                push(D_SEND)
            }
            Unit
        }
        val need = P2P.senderPermissions().filter { !has(it) }
        if (need.isEmpty()) go()
        else withRationale(
            "اتصال مستقیم دو گوشی",
            if (Build.VERSION.SDK_INT >= 33) "برای ساختن شبکه‌ی Wi-Fi مستقیم بین دو گوشی اندروید اجازه‌ی «دستگاه‌های نزدیک» را می‌خواهد. موقعیت مکانی شما خوانده یا ذخیره نمی‌شود."
            else "برای ساختن شبکه‌ی Wi-Fi مستقیم بین دو گوشی، اندروید (نسخه‌های قدیمی‌تر) اجازه‌ی «موقعیت مکانی» را می‌خواهد و باید موقعیت‌یاب گوشی روشن باشد. موقعیت شما خوانده یا ذخیره نمی‌شود."
        ) { requestPerms(need.toTypedArray()) { go() } }
    }

    fun backupNow(ch: DataChoice) {
        if (!vm.plan.isPro && lib.selected.isNotEmpty()) {
            vm.message = "پشتیبان‌گیری از فایل‌ها (عکس، ویدیو، موزیک، اسناد) در پریمیوم است. مخاطبین را می‌توانید رایگان پشتیبان بگیرید."
            openPlans(true); return
        }
        if (!vm.settings.advancedMode) { saveFor = ExportRequest(ch.sections, ch.keys); return }
        val usable = adv.folder?.let { runCatching { androidx.documentfile.provider.DocumentFile.fromTreeUri(ctx, it)?.canWrite() == true }.getOrDefault(false) } == true
        // always show the folder picker (it opens on the last folder): before a reset the person must know where the file goes
        pendingBackup = ch
        folderLauncher.launch(if (usable) adv.folder else null)
    }

    fun openFeature(f: Feature) {
        when (f.act) {
            Act.SECTION -> { clearPick(); purpose = 0; push(D_PICK) }
            Act.NONE -> Unit
            Act.TRANSFER -> push(D_TRANSFER)
            else -> { adv.preset(f); push(D_FILES) }
        }
    }

    LaunchedEffect(BackupZip.finished) {
        if (BackupZip.finished) {
            BackupZip.finished = false
            if (top == D_PICK && purpose == 1) { pop(); clearPick() }
        }
    }

    BackHandler(enabled = splashDone && top != D_LANDING) { pop() }
    BackHandler(enabled = vm.picking) { vm.closePicker() }
    BackHandler(enabled = JobRunner.busy != null) { }   // a running backup / restore is stopped with its own button

    // ---- what the gate says ----
    val needGate = !vm.plan.checkedBefore() && !billing.checkDone && !skipGate
    val firstFree = !flowPrefs.getBoolean("welcomedFree", false)
    // the welcome / congratulation screen is shown ONE time only (paid: until it was thanked; free: first run)
    val showWelcome = !welcomeDone && firstFree

    val tour = remember { TourState(ctx) }
    CompositionLocalProvider(LocalTour provides tour) {
    AppBackground {
        AnimatedContent(
            targetState = if (!splashDone) -1 else if (vm.updateRequired) -2 else if (!wizardDone) -5 else if (needGate) -3 else if (showWelcome) -4 else top,
            transitionSpec = {
                // going deeper comes from the "forward" side (left in Persian, right in English); back is the reverse
                val dir = (if (Lang.isFa) -1 else 1) * (if (initialState == D_LANDING || initialState < 0 || initialState in stack) 1 else -1)
                if (anim) (fadeIn(tween(240)) + slideInHorizontally(tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { dir * it / 8 }) togetherWith
                    fadeOut(tween(320), targetAlpha = 0.99f)
                else EnterTransition.None togetherWith ExitTransition.None
            },
            label = "flow"
        ) { key ->
            AppBackground {
                when (key) {
                    -1 -> SplashScreen(animated = anim) { splashDone = true; onSplashDone() }
                    -5 -> PermissionWizard(onFinished = {
                        flowPrefs.edit().putBoolean("wizardDone", true).putBoolean("permsAsked", true).apply()
                        wizardDone = true; tick++; lib.reloadMedia(); lib.preloadAll(); vm.load()
                    })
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
                        onTransfer = { vm.settings.updateAdvancedMode(true); push(D_TRANSFER) },
                        onReset = { vm.settings.updateAdvancedMode(true); push(D_RESET) },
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
                        lib = lib, vm = vm, advanced = vm.settings.advancedMode,
                        title = if (purpose == 0) "انتخاب برای ارسال" else "انتخاب برای پشتیبان",
                        nextLabel = if (purpose == 0) "ارسال" else "ساخت پشتیبان",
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
                    D_SEND -> SendScreen(onBack = { pop() })
                    D_RECEIVE -> ReceiveScreen(vm, onBack = { pop() })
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
                        vm, onBack = { pop() }, onOemGuide = { push(D_OEM) }, onTransfer = { vm.settings.updateAdvancedMode(true); push(D_TRANSFER) }, onSimpleApp = { push(D_SIMPLE_AD) },
                        onAllFiles = { askAllFiles() }, onPlans = { openPlans(vm.plan.isPaid) }, onPrivacy = { push(D_PRIVACY) }, onAbout = { push(D_ABOUT) }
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
        TourOverlay(tour)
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
                GradientButton("ادامه", { rationale = null; go() }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SoftButton("الان نه", { rationale = null }, Modifier.fillMaxWidth())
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
            scan = vm.scan, scanning = vm.scanning,
            onConfirm = { sections, again -> ensureWrite { vm.stageImport(sections, again); startRestore() } },
            onCustom = { vm.openPicker() },
            onUpgrade = { openPlans(false) },
            onCancel = { vm.cancelImport() }
        )
    }

    JobOverlay(
        job = vm.job,
        canShare = vm.plan.isPaid,
        onStop = if (vm.filesRunning) ({ JobRunner.cancel = true }) else null,
        onDismiss = { vm.dismissJob() },
        onShare = { uri ->
            val send = Intent(Intent.ACTION_SEND).apply { type = "*/*"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            runCatching { ctx.startActivity(Intent.createChooser(send, tr("اشتراک‌گذاری پشتیبان")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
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

    if (smsRefused) AppDialog(onDismiss = { }, dismissible = false) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("پیامک‌ها هنوز وارد نمی‌شوند", style = Ty.h2, color = pal.text)
            Text("اندروید فقط به برنامه‌ی پیش‌فرض پیامک اجازه‌ی نوشتن پیامک می‌دهد. در پنجره‌ای که باز می‌شود پشتیبان‌یار را انتخاب کنید. اگر پنجره باز نشد، از تنظیمات «برنامه‌ی پیامک» را تغییر دهید و بعد «دوباره» را بزنید.", style = Ty.small, color = pal.textDim)
            GradientButton("دوباره", { smsRefused = false; startRestore() }, Modifier.fillMaxWidth())
            SoftButton("تنظیمات برنامه‌های پیش‌فرض", { runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) } }, Modifier.fillMaxWidth())
            SoftButton("ادامه بدون پیامک", { smsRefused = false; vm.dropSms(); vm.runImport() }, Modifier.fillMaxWidth())
        }
    }
    vm.zipPlan?.let { plan ->
        ZipRestoreDialog(
            plan, isPaid = vm.plan.isPaid, isPro = vm.plan.isPro,
            onRestore = { sections, folders ->
                val go = { vm.zipPlan = null; vm.restoreZip(plan.data, sections, plan.uri, folders); startRestore() }
                if (folders.isNotEmpty() && Build.VERSION.SDK_INT >= 30 && !FileScanner.hasAllFiles()) askAllFiles()   // the list stays open
                else if (sections.isEmpty()) go()
                else ensureWrite(go)
            },
            onUpgrade = { pro -> openPlans(pro) },
            onCancel = { vm.zipPlan = null }
        )
    }
    vm.needPassword?.let { u -> PasswordPromptDialog(vm.passwordError, { vm.openBackupFile(u, it) }, { vm.cancelPassword() }) }
    vm.message?.let { MessageDialog(it) { vm.message = null } }
    billing.message?.let { MessageDialog(it) { billing.message = null } }
}
