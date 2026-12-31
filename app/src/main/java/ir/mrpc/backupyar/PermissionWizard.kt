package ir.mrpc.backupyar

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

/** One row on a wizard page. [special] = granted in the system settings (all-files access). */
private class WItem(val title: String, val icon: ImageVector, val perms: Array<String>, val special: Boolean = false)

/** Related permissions share one page: one button asks for all of them, one after another. */
private class WStep(val id: String, val title: String, val why: String, val icon: ImageVector, val color: Color, val items: List<WItem>) {
    val perms: Array<String> get() = items.flatMap { it.perms.toList() }.distinct().toTypedArray()
    val special: Boolean get() = items.all { it.special }
}

private fun wizardSteps(): List<WStep> {
    val out = ArrayList<WStep>()
    out += WStep("data", "اطلاعات گوشی", "برای پشتیبان‌گیری و انتقال. فقط روی همین گوشی خوانده می‌شود.", Icons.Rounded.Contacts, Color(0xFF38BDF8), listOf(
        WItem("مخاطبین", Icons.Rounded.Contacts, arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)),
        WItem("تاریخچه‌ی تماس‌ها", Icons.Rounded.Call, arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)),
        WItem("پیامک‌ها", Icons.Rounded.Sms, arrayOf(Manifest.permission.READ_SMS))
    ))
    out += WStep("media", "تصاویر، ویدیو و موسیقی", "برای دیدن و انتخاب فایل‌ها. بدون انتخاب شما چیزی ارسال نمی‌شود.", Icons.Rounded.PermMedia, Color(0xFFFF5C8A),
        if (Build.VERSION.SDK_INT >= 33) listOf(
            WItem("تصاویر و ویدیوها", Icons.Rounded.PermMedia, arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)),
            WItem("موسیقی و صدا", Icons.Rounded.PermMedia, arrayOf(Manifest.permission.READ_MEDIA_AUDIO))
        ) else listOf(WItem("تصاویر، ویدیوها و موسیقی", Icons.Rounded.PermMedia, arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE))))
    if (Build.VERSION.SDK_INT >= 30) out += WStep("files", "دسترسی به همه‌ی فایل‌ها",
        "برای اسناد، فایل‌های فشرده و پوشه‌ی برنامه‌ها. در تنظیمات کلید اجازه را روشن کنید و برگردید.", Icons.Rounded.Folder, Color(0xFF14B8A6),
        listOf(WItem("همه‌ی فایل‌ها", Icons.Rounded.Folder, emptyArray(), special = true)))
    val link = ArrayList<WItem>()
    link += WItem(if (Build.VERSION.SDK_INT >= 33) "دستگاه‌های اطراف" else "موقعیت مکانی", Icons.Rounded.Wifi,
        (P2P.senderPermissions() + P2P.btPermissions()).distinct().toTypedArray())
    link += WItem("دوربین", Icons.Rounded.CameraAlt, arrayOf(Manifest.permission.CAMERA))
    if (Build.VERSION.SDK_INT >= 33) link += WItem("اعلان‌ها", Icons.Rounded.Notifications, arrayOf(Manifest.permission.POST_NOTIFICATIONS))
    out += WStep("link", "ارسال و دریافت", "برای پیدا کردن گوشی مقابل، اسکن QR و نمایش پیشرفت کار.", Icons.Rounded.Wifi, Color(0xFF3B82F6), link)
    return out
}

private fun itemGranted(ctx: Context, i: WItem): Boolean = if (i.special) FileScanner.hasAllFiles() else permsGranted(ctx, i.perms)

private fun stepGranted(ctx: Context, s: WStep): Boolean = s.items.all { itemGranted(ctx, it) }

/**
 * First-run wizard. No page blocks the person: what Android refuses (SMS on some phones) can be skipped here and
 * is asked again at the moment it is really needed.
 */
@Composable
fun PermissionWizard(onFinished: () -> Unit) {
    var langDone by rememberSaveable { mutableStateOf(Lang.chosen) }
    if (!langDone) { LanguagePage { langDone = true }; return }
    val ctx = LocalContext.current
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val stepIds = rememberSaveable { wizardSteps().filter { !stepGranted(ctx, it) }.joinToString(",") { it.id } }  // fixed once: survives rotation
    val steps = remember(stepIds) { wizardSteps().filter { it.id in stepIds.split(",") } }
    if (steps.isEmpty()) { LaunchedEffect(Unit) { onFinished() }; return }

    var tick by remember { mutableIntStateOf(0) }
    var idx by rememberSaveable { mutableIntStateOf(0) }
    var asked by rememberSaveable { mutableStateOf("") }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ -> tick++ }

    val step = steps[idx.coerceIn(0, steps.lastIndex)]
    val granted = run { tick.hashCode(); stepGranted(ctx, step) }
    val wasAsked = step.id in asked.split(",")
    val shownIdx = idx
    fun next() { if (idx != shownIdx) return; if (idx >= steps.lastIndex) onFinished() else idx++ }
    fun ask() {
        asked = "$asked,${step.id}"
        if (step.special) { openAllFilesAccess(ctx); return }
        val missing = step.perms.filter { !permsGranted(ctx, arrayOf(it)) }.toTypedArray()
        if (missing.isNotEmpty()) runCatching { launcher.launch(missing) }
    }

    // go on by itself once everything on the page is granted
    LaunchedEffect(idx, granted) {
        if (granted) { delay(if (anim) 700L else 150L); next() }
    }

    val tint by animateColorAsState(step.color, tween(600), label = "wzTint")

    Column(
        Modifier.fillMaxSize()
            .drawBehind { drawRect(Brush.verticalGradient(listOf(tint.copy(alpha = 0.16f), Color.Transparent), endY = size.height * 0.55f)) }
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.indices.forEach { i ->
                val c by animateColorAsState(if (i < idx) p.success else if (i == idx) step.color else p.cardHigh, tween(350), label = "barC")
                Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(c))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("مرحله‌ی ${(idx + 1).fa()} از ${steps.size.fa()}", style = Ty.small, color = p.textDim)

        AnimatedContent(
            targetState = idx, modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                (slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { (if (Lang.isFa) -it else it) / 3 } + fadeIn(tween(380))) togetherWith
                    (slideOutHorizontally(tween(280)) { (if (Lang.isFa) it else -it) / 3 } + fadeOut(tween(200)))
            },
            label = "wizardPage"
        ) { i ->
            val s = steps[i.coerceIn(0, steps.lastIndex)]
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                GlowIcon(s.icon, s.color, s.color.copy(alpha = 0.6f), 96.dp)
                Spacer(Modifier.height(18.dp))
                Text(s.title, style = Ty.title, color = p.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(s.why, style = Ty.body, color = p.textDim, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    s.items.forEach { item ->
                        val ok = run { tick.hashCode(); itemGranted(ctx, item) }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(item.icon, null, tint = s.color, modifier = Modifier.size(22.dp))
                            Text(item.title, style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(if (ok) p.success else p.cardHigh),
                                contentAlignment = Alignment.Center
                            ) { if (ok) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
        }

        if (wasAsked && !granted && !step.special) {
            Text(
                if (step.id == "data") "اگر پیامک یا تماس فعال نشد، مشکلی نیست؛ ادامه دهید. هنگام استفاده دوباره پرسیده می‌شود."
                else "بعضی دسترسی‌ها داده نشد. می‌توانید ادامه دهید؛ هنگام استفاده دوباره پرسیده می‌شود.",
                style = Ty.small, color = p.warn, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            )
        }
        val label = if (idx == steps.lastIndex) "پایان و شروع" else "مرحله‌ی بعد"
        when {
            granted || (wasAsked && !step.special) -> GradientButton(label, { next() }, Modifier.fillMaxWidth())
            step.special -> GradientButton("رفتن به تنظیمات و دادن دسترسی", { ask() }, Modifier.fillMaxWidth())
            else -> GradientButton("اعطای دسترسی", { ask() }, Modifier.fillMaxWidth())
        }
        if (!granted) {
            Spacer(Modifier.height(8.dp))
            if (wasAsked && !step.special) SoftButton("تنظیمات برنامه", { openAppSettings(ctx) }, Modifier.fillMaxWidth())
            else SoftButton("بعداً", { next() }, Modifier.fillMaxWidth())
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
        // the two languages keep their places (فارسی right, English left) when the app's direction flips
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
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
        }
        Spacer(Modifier.weight(1.3f))
        GradientButton(if (pick == "fa") "ادامه" else "Continue", onContinue, Modifier.fillMaxWidth())
    }
}
