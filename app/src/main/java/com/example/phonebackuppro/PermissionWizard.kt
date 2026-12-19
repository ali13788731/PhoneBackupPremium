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
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay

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
fun PermissionWizard(onFinished: () -> Unit) {
    val ctx = LocalContext.current
    val p = pal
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
    LaunchedEffect(step.id, granted, inFlight) {
        if (!finished && !inFlight) {
            if (granted) { delay(320); advance() }
            else if (!step.special && requestable.any { !ctx.permissionRecorded(it) }) { delay(650); request() }
        }
    }
    fun openAllFiles() {
        if (Build.VERSION.SDK_INT >= 30) {
            val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", ctx.packageName, null))
            runCatching { ctx.startActivity(i) }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
        }
    }
    BackHandler(enabled = true) { if (!inFlight && idx > 0) idx-- }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 14.dp)) {
        // progress dots
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            steps.forEachIndexed { i, _ ->
                val c by animateColorAsState(if (i <= idx) step.color else p.stroke, tween(300), label = "dot")
                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(c))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("مرحله‌ی ${(idx + 1).fa()} از ${steps.size.fa()}", style = Ty.small, color = p.textDim)

        AnimatedContent(
            targetState = idx, modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                (slideInHorizontally(tween(320)) { -it / 3 } + fadeIn(tween(320))) togetherWith (slideOutHorizontally(tween(240)) { it / 3 } + fadeOut(tween(160)))
            },
            label = "wizardPage"
        ) { i ->
            val s = steps[i.coerceIn(0, steps.lastIndex)]
            val ok = run { tick.hashCode(); stepGranted(ctx, s) }
            val pulse by rememberInfiniteTransition(label = "wz").animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "wzp")
            val done by animateFloatAsState(if (ok) 1f else 0f, spring(0.5f, 380f), label = "wzDone")
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(34.dp))
                Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.size(150.dp).graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = 0.18f }.clip(CircleShape).background(s.color))
                    GlowIcon(if (ok) Icons.Rounded.CheckCircle else s.icon, if (ok) p.success else s.color, if (ok) p.success else s.color.copy(alpha = 0.6f), 104.dp,
                        Modifier.graphicsLayer { scaleX = 1f + 0.12f * done; scaleY = 1f + 0.12f * done })
                }
                Spacer(Modifier.height(26.dp))
                Text(s.title, style = Ty.title, color = p.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(s.why, style = Ty.body, color = p.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).padding(14.dp)
                ) {
                    Text("چطور استفاده می‌شود؟", style = Ty.smallM, color = s.color)
                    Spacer(Modifier.height(4.dp))
                    Text(s.use, style = Ty.small, color = p.textDim)
                }
                if (ok) {
                    Spacer(Modifier.height(14.dp))
                    Text("✓ دسترسی داده شد", style = Ty.bodyM, color = p.success)
                }
            }
        }

        if (needsSettings) {
            Text(
                "اندروید دیگر اجازه‌ی پرسیدن را نمی‌دهد. «باز کردن تنظیمات» را بزنید، به بخش «دسترسی‌ها» بروید و این مورد را روشن کنید.",
                style = Ty.small, color = p.warn, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
        when {
            granted -> GradientButton(if (idx == steps.lastIndex) "پایان و شروع" else "مرحله‌ی بعد", { advance() }, Modifier.fillMaxWidth())
            step.special -> GradientButton("رفتن به تنظیمات و دادن دسترسی", { openAllFiles() }, Modifier.fillMaxWidth())
            needsSettings -> GradientButton("باز کردن تنظیمات برنامه", { ctx.openPermissionSettings() }, Modifier.fillMaxWidth())
            else -> GradientButton(if (inFlight) "در انتظار پاسخ اندروید" else "درخواست دسترسی", { request() }, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(6.dp))
        if (!granted && !inFlight) SoftButton("فعلاً رد کن", { advance() }, Modifier.fillMaxWidth(), compact = true)
    }
}
