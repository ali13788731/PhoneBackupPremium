package com.example.phonebackuppro

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** One permission explained on its own page. [special] = granted in the system settings (all-files access). */
private class WStep(
    val id: String, val title: String, val why: String, val use: String, val icon: ImageVector, val color: Color,
    val perms: Array<String>, val special: Boolean = false
)

private fun wizardSteps(): List<WStep> {
    val out = ArrayList<WStep>()
    out += WStep("contacts", "مخاطبین", "تا نام‌ها و شماره‌های شما را ببینیم و در فایل پشتیبان بگذاریم.",
        "هنگام بازیابی، همین مخاطبین دوباره روی گوشی نوشته می‌شوند. چیزی جایی ارسال نمی‌شود.",
        Icons.Rounded.Contacts, Color(0xFF38BDF8), arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
    out += WStep("calls", "تاریخچه‌ی تماس‌ها", "تا تماس‌های ورودی، خروجی و بی‌پاسخ را بتوانید پشتیبان بگیرید یا منتقل کنید.",
        "فقط وقتی «ادامه» را بزنید خوانده و در پشتیبان رمزنگاری‌شده‌ی خودتان ذخیره می‌شود.",
        Icons.Rounded.Call, Color(0xFF34D399), arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG))
    out += WStep("sms", "پیامک‌ها", "تا گفت‌وگوهای پیامکی شما در پشتیبان و انتقال به گوشی جدید همراهتان باشد.",
        "برنامه فقط می‌خواند؛ نوشتن پیامک در بازیابی را اندروید جداگانه و با انتخاب برنامه‌ی پیش‌فرض پیامک می‌پرسد.",
        Icons.Rounded.Sms, Color(0xFFA78BFA), arrayOf(Manifest.permission.READ_SMS))
    out += WStep("media", "تصاویر، ویدیوها و موسیقی", "تا فهرست و پیش‌نمایش رسانه‌ها را ببینید و برای ارسال انتخاب کنید.",
        "فقط روی همین گوشی خوانده می‌شود و بدون انتخاب شما هیچ فایلی جایی نمی‌رود.",
        Icons.Rounded.PermMedia, Color(0xFFFF5C8A), if (Build.VERSION.SDK_INT >= 33) arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO
        ) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
    if (Build.VERSION.SDK_INT >= 30) out += WStep("files", "دسترسی به همه‌ی فایل‌ها",
        "برای دیدن اسناد، فایل‌های فشرده و پوشه‌های برنامه‌هایی مثل تلگرام و ایتا و جستجوی عمیق.",
        "اندروید این دسترسی را فقط در صفحه‌ی تنظیمات می‌دهد: کلید «اجازه‌ی دسترسی» را روشن کنید و برگردید.",
        Icons.Rounded.Folder, Color(0xFF14B8A6), emptyArray(), special = true)
    out += WStep("nearby", if (Build.VERSION.SDK_INT >= 31) "اتصال به دستگاه‌های اطراف" else "موقعیت مکانی",
        "برای رادار بلوتوث و ساخت اتصال مستقیم Wi-Fi بین دو گوشی.",
        "موقعیت شما ذخیره یا ارسال نمی‌شود؛ اندروید فقط برای جستجوی دستگاه‌های نزدیک آن را لازم دارد.",
        Icons.Rounded.Wifi, Color(0xFF3B82F6), (P2P.senderPermissions() + P2P.btPermissions()).distinct().toTypedArray())
    out += WStep("camera", "دوربین", "فقط برای اسکن کد QR گوشی گیرنده در صفحهٔ ارسال.",
        "تصویر دوربین فقط روی صفحه بررسی می‌شود؛ هیچ عکسی ذخیره یا ارسال نمی‌شود.",
        Icons.Rounded.CameraAlt, Color(0xFFF59E0B), arrayOf(Manifest.permission.CAMERA))
    if (Build.VERSION.SDK_INT >= 33) out += WStep("notif", "اعلان‌ها", "برای نشان دادن پیشرفت انتقال و پایان پشتیبان‌گیری.",
        "اعلان وضعیت انتقال و یادآوری‌ها را می‌توانید در اندروید مدیریت کنید.", Icons.Rounded.Notifications, Color(0xFFEF4444), arrayOf(Manifest.permission.POST_NOTIFICATIONS))
    return out
}

private fun WStep.copy(language: AppLanguage): Triple<String, String, String> {
    if (language == AppLanguage.PERSIAN) return Triple(title, why, use)
    return when (id) {
        "contacts" -> Triple("Contacts", "Back up names and phone numbers.", "The app writes contacts only when you choose to restore them. Nothing is uploaded.")
        "calls" -> Triple("Call history", "Back up or transfer incoming, outgoing and missed calls.", "Your call history is read for the backup you choose to create.")
        "sms" -> Triple("Text messages", "Include SMS conversations in a backup or transfer.", "Restoring messages requires a separate Android prompt to make this the default SMS app temporarily.")
        "media" -> Triple("Photos, video & music", "Browse and preview media before sending it.", "Nothing leaves this phone unless you select it and send it.")
        "files" -> Triple("All files access", "Find documents, archives and files in shared folders that the standard picker may not list.", "This is optional. To enable deep search, open Android Settings, switch on all files access, then return here. You can continue without it.")
        "nearby" -> Triple(if (Build.VERSION.SDK_INT >= 31) "Nearby devices" else "Location permission", "Discover phones over Bluetooth and connect over Wi‑Fi Direct.", "On some Android versions, nearby discovery needs location permission. The app does not store or send your location.")
        "camera" -> Triple("Camera", "Scan the QR code displayed on the receiving phone.", "The live image is used to read the QR code. Photos are not saved or sent.")
        else -> Triple("Notifications", "See transfer progress and know when a backup finishes.", "You can manage these notifications in Android Settings.")
    }
}

private fun stepGranted(ctx: Context, s: WStep): Boolean =
    if (s.special) FileScanner.hasAllFiles()
    else s.perms.all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

private fun Context.permissionActivity(): Activity? = generateSequence(this) { (it as? ContextWrapper)?.baseContext }
    .filterIsInstance<Activity>().firstOrNull()

private fun Context.permissionHistory() = getSharedPreferences("permission_requests", Context.MODE_PRIVATE)

fun Context.permissionRecorded(permission: String) = permissionHistory().getBoolean(permission, false)

fun Context.recordPermissions(permissions: Array<String>) {
    val edit = permissionHistory().edit()
    permissions.forEach { edit.putBoolean(it, true) }
    edit.apply()
}

fun Context.needsPermissionSettings(permission: String): Boolean = permissionRecorded(permission) &&
    ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED &&
    permissionActivity()?.let { !ActivityCompat.shouldShowRequestPermissionRationale(it, permission) } == true

fun Context.openPermissionSettings() {
    runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) }
}

@Composable
fun PermissionWizard(onFinished: () -> Unit, onExit: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val p = pal
    val language = LocalLanguage.current
    val anim = LocalSettings.current?.animations != false
    val steps = remember { wizardSteps() }
    var tick by remember { mutableIntStateOf(0) }
    var idx by rememberSaveable { mutableIntStateOf(0) }
    var inFlight by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }

    val step = steps[idx.coerceIn(0, steps.lastIndex)]
    val granted = tick.let { stepGranted(ctx, step) }
    val missing = tick.let { step.perms.filter { ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED } }
    val requestable = missing.filterNot { ctx.needsPermissionSettings(it) }
    val needsSettings = !step.special && missing.isNotEmpty() && requestable.isEmpty()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        inFlight = false; tick++
    }
    fun request() {
        if (inFlight || requestable.isEmpty()) return
        val needed = requestable.toTypedArray()
        inFlight = true
        ctx.recordPermissions(needed)
        runCatching { launcher.launch(needed) }.onFailure { inFlight = false; tick++ }
    }
    fun advance() {
        if (finished || inFlight) return
        if (idx == steps.lastIndex) { finished = true; onFinished() } else idx++
    }
    fun openAllFiles() {
        if (Build.VERSION.SDK_INT >= 30) {
            val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", ctx.packageName, null))
            runCatching { ctx.startActivity(i) }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
        }
    }
    BackHandler { if (!inFlight) { if (idx > 0) idx-- else onExit?.invoke() } }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(language.text("راه‌اندازی اولیه", "DEVICE SETUP"), style = Ty.smallM, color = p.g1)
            Text("${language.number(idx + 1)} / ${language.number(steps.size)}", style = Ty.smallM, color = p.textDim)
        }
        Spacer(Modifier.height(8.dp))
        StepTrack(idx, steps.size, p.g1, anim)

        AnimatedContent(
            targetState = idx, modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val direction = (if (targetState > initialState) 1 else -1) * if (language == AppLanguage.PERSIAN) -1 else 1
                if (anim) (slideInHorizontally(tween(320)) { direction * it / 5 } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(240)) { -direction * it / 5 } + fadeOut(tween(160)))
                else androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            },
            label = "wizardPage"
        ) { i ->
            val s = steps[i.coerceIn(0, steps.lastIndex)]
            val (title, why, use) = s.copy(language)
            val ok = run { tick.hashCode(); stepGranted(ctx, s) }
            val pulse by rememberInfiniteTransition(label = "wz").animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "wzp")
            val done by animateFloatAsState(if (ok) 1f else 0f, spring(0.5f, 380f), label = "wzDone")
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(22.dp))
                Box(Modifier.fillMaxWidth().height(166.dp).clip(RoundedCornerShape(30.dp))
                    .background(Brush.linearGradient(listOf(s.color.copy(alpha = .18f), p.card)))
                    .border(1.dp, s.color.copy(alpha = .32f), RoundedCornerShape(30.dp)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(132.dp).graphicsLayer { scaleX = if (anim) pulse else 1f; scaleY = scaleX }
                        .border(1.dp, s.color.copy(alpha = .5f), CircleShape))
                    GlowIcon(if (ok) Icons.Rounded.CheckCircle else s.icon, if (ok) p.success else s.color, if (ok) p.success else s.color.copy(alpha = 0.6f), 104.dp,
                        Modifier.graphicsLayer { scaleX = if (anim) 1f + 0.12f * done else 1f; scaleY = scaleX })
                }
                Spacer(Modifier.height(18.dp))
                Text(title, style = Ty.title, color = p.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(why, style = Ty.body, color = p.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.card)
                        .border(1.dp, p.stroke, RoundedCornerShape(20.dp)).padding(15.dp)
                ) {
                    Text(language.text("چطور استفاده می‌شود؟", "WHAT THIS PERMISSION DOES"), style = Ty.smallM, color = p.g1)
                    Spacer(Modifier.height(4.dp))
                    Text(use, style = Ty.body, color = p.textDim)
                }
                if (ok) {
                    Spacer(Modifier.height(14.dp))
                    Text(language.text("دسترسی داده شد", "Access granted"), style = Ty.bodyM, color = p.success)
                }
            }
        }

        if (needsSettings) {
            Text(
                language.text("برای تغییر این دسترسی، به بخش مجوزها در تنظیمات اندروید بروید.", "To change this permission, open the Permissions section in Android Settings."),
                style = Ty.small, color = p.warn, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
        when {
            granted -> GradientButton(if (idx == steps.lastIndex) language.text("پایان و شروع", "Finish setup") else language.text("مرحلهٔ بعد", "Next step"), { advance() }, Modifier.fillMaxWidth())
            step.special -> GradientButton(language.text("باز کردن تنظیمات فایل‌ها", "Open file access settings"), { openAllFiles() }, Modifier.fillMaxWidth())
            needsSettings -> GradientButton(language.text("باز کردن تنظیمات برنامه", "Open app settings"), { ctx.openPermissionSettings() }, Modifier.fillMaxWidth())
            else -> GradientButton(if (inFlight) language.text("در انتظار پاسخ اندروید", "Waiting for Android") else language.text("درخواست دسترسی", "Request permission"), { request() }, Modifier.fillMaxWidth(), enabled = !inFlight)
        }
        Spacer(Modifier.height(6.dp))
        if (!inFlight) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (idx > 0) SoftButton(language.text("مرحلهٔ قبل", "Previous"), { idx-- }, Modifier.weight(1f), compact = true)
            else if (onExit != null) SoftButton(language.text("بستن", "Close"), onExit, Modifier.weight(1f), compact = true)
            if (!granted) SoftButton(language.text("فعلاً رد کن", "Skip for now"), { advance() }, Modifier.weight(1f), compact = true)
        }
    }
}
