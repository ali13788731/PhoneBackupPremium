package com.example.phonebackuppro

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
    if (Build.VERSION.SDK_INT >= 33) {
        // Android shows ONE dialog per permission group: photos+videos, then music. Two pages = one dialog each (no "asked twice")
        out += WStep("media", "تصاویر و ویدیوها", "تا فهرست و پیش‌نمایش عکس‌ها و ویدیوها را ببینید و برای ارسال انتخاب کنید.",
            "فقط روی همین گوشی خوانده می‌شود و بدون انتخاب شما هیچ فایلی جایی نمی‌رود.",
            Icons.Rounded.PermMedia, Color(0xFFFF5C8A), arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO))
        out += WStep("audio", "موسیقی و صدا", "تا آهنگ‌ها و فایل‌های صوتی را بر اساس خواننده و آلبوم ببینید و انتخاب کنید.",
            "فقط روی همین گوشی خوانده می‌شود و بدون انتخاب شما هیچ فایلی جایی نمی‌رود.",
            Icons.Rounded.PermMedia, Color(0xFFF472B6), arrayOf(Manifest.permission.READ_MEDIA_AUDIO))
    } else out += WStep("media", "تصاویر، ویدیوها و موسیقی", "تا فهرست و پیش‌نمایش رسانه‌ها را ببینید و برای ارسال انتخاب کنید.",
        "فقط روی همین گوشی خوانده می‌شود و بدون انتخاب شما هیچ فایلی جایی نمی‌رود.",
        Icons.Rounded.PermMedia, Color(0xFFFF5C8A), arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))
    if (Build.VERSION.SDK_INT >= 30) out += WStep("files", "دسترسی به همه‌ی فایل‌ها",
        "برای دیدن اسناد، فایل‌های فشرده و پوشه‌های برنامه‌هایی مثل تلگرام و ایتا و جستجوی عمیق.",
        "اندروید این دسترسی را فقط در صفحه‌ی تنظیمات می‌دهد: کلید «اجازه‌ی دسترسی» را روشن کنید و برگردید؛ خودکار ادامه می‌دهیم.",
        Icons.Rounded.Folder, Color(0xFF14B8A6), emptyArray(), special = true)
    if (Build.VERSION.SDK_INT >= 33) {
        // Wi-Fi (NEARBY_WIFI_DEVICES) and Bluetooth are the same "Nearby devices" group: Android asks once for both.
        // Separate pages made the Bluetooth page appear already granted and skip itself without asking anything.
        out += WStep("nearby", "دستگاه‌های اطراف",
            "برای ساختن اتصال مستقیم Wi-Fi و بلوتوث بین دو گوشی و پیدا کردن گوشی مقابل، حتی بدون اینترنت.",
            "موقعیت شما ذخیره یا ارسال نمی‌شود؛ فقط هنگام ارسال یا دریافت برای پیدا کردن گوشی‌های نزدیک استفاده می‌شود.",
            Icons.Rounded.Wifi, Color(0xFF3B82F6), (P2P.senderPermissions() + P2P.btPermissions()).distinct().toTypedArray())
    } else {
        out += WStep("nearby", "موقعیت مکانی",
            "برای ساختن اتصال مستقیم Wi-Fi بین دو گوشی و پیدا کردن گوشی مقابل.",
            "موقعیت شما ذخیره یا ارسال نمی‌شود؛ اندروید فقط برای جستجوی دستگاه‌های نزدیک آن را لازم دارد.",
            Icons.Rounded.Wifi, Color(0xFF3B82F6), P2P.senderPermissions())
        val bt = P2P.btPermissions().filter { it !in P2P.senderPermissions() }
        if (bt.isNotEmpty()) out += WStep("bt", "بلوتوث", "برای شناسایی گوشی دیگر و شروع انتقال، حتی بدون اینترنت.",
            "فقط هنگام ارسال یا دریافت استفاده می‌شود.", Icons.Rounded.Bluetooth, Color(0xFF6366F1), bt.toTypedArray())
    }
    out += WStep("camera", "دوربین", "فقط برای اسکن کد QR گوشی گیرنده هنگام ارسال.",
        "تصویر دوربین فقط روی صفحه بررسی می‌شود؛ هیچ عکسی ذخیره یا ارسال نمی‌شود.",
        Icons.Rounded.CameraAlt, Color(0xFFF59E0B), arrayOf(Manifest.permission.CAMERA))
    if (Build.VERSION.SDK_INT >= 33) out += WStep("notif", "اعلان‌ها", "برای نشان دادن پیشرفت و زمان باقی‌مانده‌ی انتقال در نوار اعلان.",
        "فقط اعلان وضعیت کار؛ تبلیغ نمی‌فرستیم.", Icons.Rounded.Notifications, Color(0xFFEF4444), arrayOf(Manifest.permission.POST_NOTIFICATIONS))
    return out
}

private fun stepGranted(ctx: Context, s: WStep): Boolean =
    if (s.special) FileScanner.hasAllFiles() else permsGranted(ctx, s.perms)

/**
 * First-run wizard. Every page asks its permission BY ITSELF a moment after it appears, asks again when it was refused
 * (Android allows that), jumps to the app settings only when Android will not ask any more, and moves on by itself
 * as soon as the permission is really granted.
 */
@Composable
fun PermissionWizard(onFinished: () -> Unit) {
    var langDone by rememberSaveable { mutableStateOf(Lang.chosen) }
    if (!langDone) { LanguagePage { langDone = true }; return }
    val ctx = LocalContext.current
    val p = pal
    val anim = LocalSettings.current?.animations != false
    // only pages that still need something: a page that is already granted is never shown (it used to flash and skip itself)
    val stepIds = rememberSaveable { wizardSteps().filter { !stepGranted(ctx, it) }.joinToString(",") { it.id } }  // fixed once: survives rotation
    val steps = remember(stepIds) { wizardSteps().filter { it.id in stepIds.split(",") } }
    var tick by remember { mutableIntStateOf(0) }
    var idx by rememberSaveable { mutableIntStateOf(-1) }
    var asked by rememberSaveable { mutableStateOf("") }        // ids whose system dialog was shown at least once
    var autoDone by rememberSaveable { mutableStateOf("") }     // ids that were started automatically already
    var pendingId by remember { mutableStateOf("") }
    var inFlight by remember { mutableStateOf(false) }      // a system dialog is open: never launch a second one on top
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        asked = "$asked,$pendingId"
        inFlight = false
        tick++
    }

    if (idx < 0) {
        // start at the first page that still needs something; nothing to ask = leave at once
        LaunchedEffect(Unit) {
            if (steps.isEmpty()) onFinished() else idx = 0
        }
        return
    }
    val step = steps[idx.coerceIn(0, steps.lastIndex)]
    val granted = run { tick.hashCode(); stepGranted(ctx, step) }
    val wasAsked = step.id in asked.split(",")
    val permanent = run { tick.hashCode(); wasAsked && !granted && !step.special && permanentlyDenied(ctx, step.perms) }

    fun ask(s: WStep) {
        if (s.special) { openAllFilesAccess(ctx); return }
        if (inFlight || s.perms.isEmpty() || permsGranted(ctx, s.perms)) return
        pendingId = s.id
        inFlight = true
        if (runCatching { launcher.launch(s.perms) }.isFailure) inFlight = false
    }

    // 1) ask by itself, once, shortly after the page is shown
    LaunchedEffect(idx) {
        val s = steps[idx.coerceIn(0, steps.lastIndex)]
        if (stepGranted(ctx, s) || s.id in autoDone.split(",")) return@LaunchedEffect
        autoDone = "$autoDone,${s.id}"
        delay(if (anim) 750L else 150L)
        if (!stepGranted(ctx, s)) ask(s)
    }
    // 2) go to the next page by itself as soon as it is granted
    LaunchedEffect(idx, granted) {
        if (granted) {
            delay(if (anim) 950L else 150L)
            if (idx >= steps.lastIndex) onFinished() else idx = idx + 1
        }
    }

    val tint by animateColorAsState(step.color, tween(600), label = "wzTint")

    Column(
        Modifier.fillMaxSize()
            .drawBehind { drawRect(Brush.verticalGradient(listOf(tint.copy(alpha = 0.16f), Color.Transparent), endY = size.height * 0.55f)) }
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        // stepper: one dot per permission, finished ones turn into a tick
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            steps.forEachIndexed { i, s ->
                val done = i < idx || (i == idx && granted)
                val cur = i == idx
                val sc by animateFloatAsState(if (cur) 1.22f else 1f, spring(0.5f, 380f), label = "dotS")
                val c by animateColorAsState(if (done) p.success else if (cur) s.color else p.cardHigh, tween(350), label = "dotC")
                Box(Modifier.size(24.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                    if (done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    else Icon(s.icon, null, tint = if (cur) Color.White else p.textDim, modifier = Modifier.size(13.dp))
                }
                if (i < steps.lastIndex) {
                    val lc by animateColorAsState(if (i < idx) p.success else p.stroke, tween(350), label = "lineC")
                    Box(Modifier.weight(1f).height(2.dp).padding(horizontal = 1.dp).background(lc))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("مرحله‌ی ${(idx + 1).fa()} از ${steps.size.fa()}", style = Ty.small, color = p.textDim)

        AnimatedContent(
            targetState = idx, modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                (slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { (if (Lang.isFa) -it else it) / 3 } + fadeIn(tween(380)) + scaleIn(tween(420), initialScale = 0.94f)) togetherWith
                    (slideOutHorizontally(tween(280)) { (if (Lang.isFa) it else -it) / 3 } + fadeOut(tween(200)))
            },
            label = "wizardPage"
        ) { i ->
            val s = steps[i.coerceIn(0, steps.lastIndex)]
            val ok = run { tick.hashCode(); stepGranted(ctx, s) }
            val ripple = rememberLoop(2400, enabled = anim)
            val pop = remember { Animatable(0.55f) }
            LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.42f, 260f)) }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(18.dp))
                Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2, size.height / 2)
                        val col = if (ok) p.success else s.color
                        val r = size.minDimension / 2
                        drawCircle(col.copy(alpha = 0.10f), radius = r * 0.62f, center = c)
                        for (k in 0..2) {
                            val f = (ripple.value + k / 3f) % 1f
                            drawCircle(col.copy(alpha = (1f - f) * 0.35f), radius = r * (0.45f + 0.55f * f), center = c, style = Stroke(3f))
                        }
                    }
                    Box(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
                        if (ok) ResultMark(true, Modifier.size(104.dp))
                        else GlowIcon(s.icon, s.color, s.color.copy(alpha = 0.6f), 104.dp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Reveal(0) { Text(s.title, style = Ty.title, color = p.text, textAlign = TextAlign.Center) }
                Spacer(Modifier.height(10.dp))
                Reveal(1) { Text(s.why, style = Ty.body, color = p.text, textAlign = TextAlign.Center) }
                Spacer(Modifier.height(14.dp))
                Reveal(2) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).padding(14.dp)) {
                        Text("چطور استفاده می‌شود؟", style = Ty.smallM, color = s.color)
                        Spacer(Modifier.height(4.dp))
                        Text(s.use, style = Ty.small, color = p.textDim)
                    }
                }
                if (ok) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.clip(CircleShape).background(p.success.copy(alpha = 0.14f)).border(1.dp, p.success.copy(alpha = 0.45f), CircleShape).padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(p.success), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                        Text("دسترسی داده شد", style = Ty.bodyM, color = p.success)
                    }
                }
            }
        }

        val hint = when {
            granted -> ""
            permanent -> "اندروید دیگر اجازه‌ی پرسیدن را نمی‌دهد. «باز کردن تنظیمات» را بزنید، به بخش «دسترسی‌ها» بروید و این مورد را روشن کنید؛ برگردید تا خودکار ادامه بدهیم."
            wasAsked && !step.special -> "اجازه داده نشد. برای ادامه باید این دسترسی را بدهید؛ دوباره بپرسیم؟"
            else -> "بدون این دسترسی نمی‌توان به مرحله‌ی بعد رفت."
        }
        if (hint.isNotEmpty()) {
            Text(
                hint, style = Ty.small, color = if (wasAsked && !step.special) p.warn else p.textDim, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
        when {
            granted -> GradientButton(if (idx == steps.lastIndex) "پایان و شروع" else "مرحله‌ی بعد", {
                if (idx >= steps.lastIndex) onFinished() else idx = idx + 1
            }, Modifier.fillMaxWidth())
            step.special -> GradientButton("رفتن به تنظیمات و دادن دسترسی", { openAllFilesAccess(ctx) }, Modifier.fillMaxWidth())
            permanent -> GradientButton("باز کردن تنظیمات برنامه", { openAppSettings(ctx) }, Modifier.fillMaxWidth())
            else -> GradientButton(if (wasAsked) "تلاش دوباره" else "اعطای دسترسی", { ask(step) }, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(6.dp))
    }
}


/** First page of the first-run wizard: Persian or English. The phone's language is pre-selected (English for any other language). */
@Composable
private fun LanguagePage(onContinue: () -> Unit) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    var pick by rememberSaveable { mutableStateOf(Lang.code) }
    val loop = rememberLoop(5200, enabled = anim)
    Column(
        Modifier.fillMaxSize()
            .drawBehind { drawRect(Brush.verticalGradient(listOf(p.g1.copy(alpha = 0.20f), Color.Transparent), endY = size.height * 0.6f)) }
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2, size.height / 2)
                for (k in 0..2) {
                    val f = (loop.value + k / 3f) % 1f
                    drawCircle(p.g1.copy(alpha = (1f - f) * 0.30f), radius = size.minDimension / 2 * (0.5f + 0.5f * f), center = c, style = Stroke(3f))
                }
            }
            LogoCanvas(Modifier.size(108.dp), glow = 0.6f)
        }
        Spacer(Modifier.height(14.dp))
        Reveal(0) { Text(if (pick == "fa") "زبان" else "Language", style = Ty.title, color = p.text, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(6.dp))
        Reveal(1) { Text(if (pick == "fa") "زبان را انتخاب کنید؛ بعداً از تنظیمات قابل تغییر است" else "Choose your language — you can change it later in Settings", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(26.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf("fa" to ("فا" to "فارسی"), "en" to ("EN" to "English")).forEach { (code, label) ->
                val on = pick == code
                val sc by animateFloatAsState(if (on) 1.04f else 0.97f, spring(0.55f, 360f), label = "langScale")
                val border by animateColorAsState(if (on) p.g1 else p.stroke, tween(260), label = "langBorder")
                Column(
                    Modifier.weight(1f).graphicsLayer { scaleX = sc; scaleY = sc }
                        .clip(RoundedCornerShape(24.dp)).background(if (on) p.g1.copy(alpha = 0.12f) else p.card)
                        .border(2.dp, border, RoundedCornerShape(24.dp))
                        .bounceClick { pick = code; Lang.set(code) }
                        .padding(vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(64.dp).clip(CircleShape).background(if (on) p.brush else Brush.linearGradient(listOf(p.cardHigh, p.cardHigh))), contentAlignment = Alignment.Center) {
                        Text(label.first, style = Ty.title, color = if (on) Color.White else p.textDim)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(label.second, style = Ty.bodyM, color = p.text)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(22.dp).clip(CircleShape).background(if (on) p.success else Color.Transparent), contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
        Spacer(Modifier.weight(1.3f))
        GradientButton(if (pick == "fa") "ادامه" else "Continue", onContinue, Modifier.fillMaxWidth())
    }
}
