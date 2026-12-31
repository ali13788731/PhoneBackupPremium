package ir.mrpc.backupyar

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.runtime.remember
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------------------------
//  Feature lists (shown on the welcome screen and the plans screen)
// ---------------------------------------------------------------------------------------------

val FREE_FEATURES = listOf(
    "آهنگ‌ها، تصاویر و ویدیوهای اخیر",
    "ارسال تا ۵ فایل در هر بار"
)
val PREMIUM_FEATURES = listOf(
    "مخاطبین، تماس‌ها و پیامک‌ها: پشتیبان، بازیابی و انتقال",
    "ارسال نامحدود و انتخاب همه",
    "هنرمندان، آلبوم‌ها، پوشه‌ها و پیش‌نمایش",
    "جستجوی عمیق، تشخیص تکراری‌ها و فیلتر فرمت",
    "ریست فکتوری: پشتیبان کامل و بازیابی خودکار",
    "رمز پشتیبان و قفل برنامه"
)
val BASIC_FEATURES = PREMIUM_FEATURES
val ADVANCED_FEATURES = emptyList<String>()

// ---------------------------------------------------------------------------------------------
//  Building blocks
// ---------------------------------------------------------------------------------------------

/** Big tappable card of the start screens: a floating icon, a title, a line of text and optional chips. */
@Composable
fun BigChoiceCard(
    index: Int,
    title: String,
    sub: String,
    icon: ImageVector,
    primary: Boolean,
    chips: List<String> = emptyList(),
    locked: Boolean = false,
    onClick: () -> Unit
) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val float = rememberLoop(1800 + index * 260, reverse = true, enabled = anim, from = -5f, to = 5f, easing = FastOutSlowInEasing)
    val shape = RoundedCornerShape(30.dp)
    val fg = if (primary) Color.White else p.text
    val dim = if (primary) Color.White.copy(alpha = 0.82f) else p.textDim
    Reveal(index) {
        Box(
            Modifier.fillMaxWidth().clip(shape)
                .background(if (primary) p.brush else androidx.compose.ui.graphics.SolidColor(p.card))
                .border(1.dp, if (primary) Color.Transparent else p.stroke, shape)
                .bounceClick(onClick = onClick)
        ) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(74.dp).graphicsLayer { translationY = if (anim) float.value * density else 0f }.clip(RoundedCornerShape(24.dp))
                        .background(if (primary) Color.White.copy(alpha = 0.22f) else p.g1.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) { Icon(icon, null, tint = if (primary) Color.White else p.g1, modifier = Modifier.size(40.dp)) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, style = Ty.h2.copy(fontSize = 19.sp), color = fg)
                        if (locked) { Spacer(Modifier.width(8.dp)); Icon(Icons.Rounded.Lock, null, tint = dim, modifier = Modifier.size(16.dp)) }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(sub, style = Ty.small, color = dim)
                    if (chips.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            chips.forEach {
                                Text(
                                    it, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 14.sp), color = fg,
                                    modifier = Modifier.clip(RoundedCornerShape(50))
                                        .background(if (primary) Color.White.copy(alpha = 0.2f) else p.cardHigh)
                                        .padding(horizontal = 9.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Falling coloured dots for the congratulation screen. */
@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val p = pal
    val t by rememberInfiniteTransition(label = "confetti").animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "confettiT")
    val colors = listOf(p.g1, p.g2, p.success, p.warn, p.info, Color(0xFFEC4899))
    Canvas(modifier) {
        for (i in 0 until 38) {
            val x = ((i * 0.6180339f) % 1f) * size.width
            val speed = 0.6f + (i % 5) * 0.15f
            val y = (((t * speed) + (i * 0.173f)) % 1f) * (size.height + 40f) - 20f
            val sway = kotlin.math.sin((t * 6.28f * 2f) + i).toFloat() * 14f
            drawCircle(colors[i % colors.size].copy(alpha = 0.85f), radius = 4f + (i % 4) * 2f, center = Offset(x + sway, y))
        }
    }
}

@Composable
private fun CheckLine(text: String, on: Boolean = true) {
    val p = pal
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.padding(top = 2.dp).size(20.dp).clip(CircleShape).background(if (on) p.success.copy(alpha = 0.18f) else p.cardHigh),
            contentAlignment = Alignment.Center
        ) { Icon(if (on) Icons.Rounded.Check else Icons.Rounded.Lock, null, tint = if (on) p.success else p.textDim, modifier = Modifier.size(13.dp)) }
        Spacer(Modifier.width(10.dp))
        Text(text, style = Ty.body, color = if (on) p.text else p.textDim)
    }
}

// ---------------------------------------------------------------------------------------------
//  First run: internet + Cafe Bazaar
// ---------------------------------------------------------------------------------------------

@Composable
fun NoInternetScreen(onSettings: () -> Unit, onSkip: () -> Unit) {
    val p = pal
    val pulse by rememberInfiniteTransition(label = "nonet").animateFloat(0.85f, 1.12f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "nonetS")
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size((110 * pulse).dp).clip(CircleShape).background(p.warn.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.WifiOff, null, tint = p.warn, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("اینترنت روشن نیست", style = Ty.title, color = p.text)
        Spacer(Modifier.height(10.dp))
        Text(
            "برای اتصال به برنامه باید اینترنت روشن باشد تا برنامه به کافه‌بازار وصل شود و مشخص شود اشتراک پریمیوم را خریده‌اید یا نه. این بررسی فقط بار اول لازم است.",
            style = Ty.body, color = p.textDim, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        GradientButton("باز کردن تنظیمات اینترنت", onSettings, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SoftButton("ادامه بدون اینترنت", onSkip, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text("به‌محض وصل شدن اینترنت، خودکار ادامه می‌دهد.", style = Ty.small, color = p.textDim)
    }
}

@Composable
fun ConnectingScreen(failed: Boolean, onRetry: () -> Unit, onSkip: () -> Unit) {
    val p = pal
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        RingProgress(-1f, Modifier.size(170.dp)) { LogoTile(70.dp) }
        Spacer(Modifier.height(26.dp))
        Text(if (failed) "اتصال به کافه‌بازار برقرار نشد" else "در حال اتصال به کافه‌بازار…", style = Ty.title, color = p.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            if (failed) "مطمئن شوید کافه‌بازار نصب و وارد حساب خود شده است، سپس دوباره تلاش کنید."
            else "در حال بررسی اشتراک شما…",
            style = Ty.body, color = p.textDim, textAlign = TextAlign.Center
        )
        if (failed) {
            Spacer(Modifier.height(22.dp))
            GradientButton("تلاش دوباره", onRetry, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            SoftButton("ادامه با نسخه‌ی رایگان", onSkip, Modifier.fillMaxWidth())
        }
    }
}

/** Congratulation (or welcome) after Bazaar answered: what the user owns now, and what the other plan adds. */
@Composable
fun WelcomeScreen(tier: Int, onContinue: () -> Unit, onPlans: () -> Unit) {
    val p = pal
    Box(Modifier.fillMaxSize()) {
        if (tier > 0) Confetti(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            Reveal(0) {
                Box(Modifier.size(96.dp).clip(CircleShape).background(p.brush), contentAlignment = Alignment.Center) {
                    Icon(if (tier > 0) Icons.Rounded.Star else Icons.Rounded.Backup, null, tint = Color.White, modifier = Modifier.size(52.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Reveal(1) {
                Text(
                    when (tier) { 2 -> "تبریک! 🎉"; 1 -> "تبریک! 🎉"; else -> "خوش آمدید 👋" },
                    style = Ty.big, color = p.text, textAlign = TextAlign.Center
                )
            }
            Reveal(2) {
                Text(
                    when (tier) {
                        2 -> "شما «پریمیوم» را خریداری کرده‌اید"
                        1 -> "شما «پریمیوم» را خریداری کرده‌اید"
                        else -> "شما از نسخه‌ی رایگان استفاده می‌کنید"
                    },
                    style = Ty.h2, color = p.text, textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(18.dp))
            Reveal(3) {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("همین حالا به این‌ها دسترسی دارید", style = Ty.bodyM, color = p.g1)
                        Spacer(Modifier.height(6.dp))
                        when (tier) {
                            2 -> { BASIC_FEATURES.forEach { CheckLine(it) }; ADVANCED_FEATURES.forEach { CheckLine(it) } }
                            1 -> BASIC_FEATURES.forEach { CheckLine(it) }
                            else -> FREE_FEATURES.forEach { CheckLine(it) }
                        }
                    }
                }
            }
            if (tier < 2) {
                Spacer(Modifier.height(12.dp))
                Reveal(4) {
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                if (tier == 1) "با «پریمیوم» این‌ها هم باز می‌شود" else "با خرید پلن‌ها این‌ها هم باز می‌شود",
                                style = Ty.bodyM, color = p.warn
                            )
                            Spacer(Modifier.height(6.dp))
                            if (tier == 0) BASIC_FEATURES.forEach { CheckLine(it, on = false) }
                            ADVANCED_FEATURES.forEach { CheckLine(it, on = false) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Reveal(5) {
                Column {
                    GradientButton("ادامه", onContinue, Modifier.fillMaxWidth())
                    if (tier < 2) {
                        Spacer(Modifier.height(8.dp))
                        SoftButton(if (tier == 1) "خرید پریمیوم" else "مشاهده‌ی پلن‌ها", onPlans, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Start screens
// ---------------------------------------------------------------------------------------------

@Composable
fun ResetHomeScreen(advanced: Boolean, onBack: () -> Unit, onCreate: () -> Unit, onRestore: () -> Unit) {
    val p = pal
    val sc = rememberScrollState()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(sc)) {
        TopBar("ریست فکتوری", onBack) { TourHelp("reset", { resetSteps() }) }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(
                if (advanced) "قبل از ریست: فایل‌ها و اطلاعات را انتخاب کنید و پشتیبان را در حافظه‌ی خارجی یا هر پوشه‌ای که می‌خواهید بگذارید. بعد از ریست: جستجوی عمیق پشتیبان را خودکار پیدا می‌کند."
                else "قبل از ریست: یک فایل پشتیبان از مخاطبین، تماس‌ها و پیامک‌ها بسازید و هر جا خواستید بفرستید. بعد از ریست: جستجوی عمیق فایل را خودکار پیدا می‌کند.",
                style = Ty.small, color = p.textDim
            )
            Spacer(Modifier.height(16.dp))
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var bin by remember { androidx.compose.runtime.mutableStateOf<Recycle.Summary?>(null) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                bin = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Recycle.summary(ctx) }
            }
            bin?.takeIf { it.count > 0 }?.let { b ->
                Text(
                    "سطل بازیافت برنامه ${b.count.fa()} فایل دارد. با ریست یا حذف برنامه پاک می‌شوند؛ اگر لازمشان دارید، اول بازگردانی کنید.",
                    style = Ty.smallM, color = p.text,
                    modifier = Modifier.fillMaxWidth().background(p.warn.copy(alpha = 0.16f), androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(14.dp)
                )
                Spacer(Modifier.height(14.dp))
            }
            Box(Modifier.tourTarget("rs_create")) { BigChoiceCard(1, "ساخت فایل پشتیبان", "قبل از ریست فکتوری", Icons.Rounded.Backup, primary = true, onClick = onCreate) }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.tourTarget("rs_restore")) { BigChoiceCard(2, "ورود فایل پشتیبان", "بعد از ریست؛ با جستجوی عمیق خودکار", Icons.Rounded.Search, primary = false, chips = listOf("جستجوی عمیق"), onClick = onRestore) }
            TourScrollRoom("reset", sc)
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Plans (no prices here: Cafe Bazaar shows the price and does the payment)
// ---------------------------------------------------------------------------------------------

@Composable
fun PlansScreen(plan: PlanManager, billing: BillingManager, highlightPro: Boolean, onBack: () -> Unit) {
    val p = pal
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    val tierName = when { plan.isPro -> "پریمیوم"; plan.isPaid -> "پریمیوم"; else -> "رایگان" }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopBar("اشتراک پریمیوم", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PlanHero(tierName, plan.isPaid)
            // switch: plans | history
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(p.card).padding(4.dp)) {
                listOf("پلن‌ها", "تاریخچه‌ی اشتراک").forEachIndexed { i, t ->
                    val on = page == i
                    val a by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, androidx.compose.animation.core.tween(240), label = "planTab")
                    Text(
                        t, style = Ty.bodyM, color = if (on) Color.White else p.textDim, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(p.g1.copy(alpha = 0f)).background(Brush.linearGradient(listOf(p.g1.copy(alpha = a), p.g2.copy(alpha = a))))
                            .clickable { page = i }.padding(vertical = 10.dp)
                    )
                }
            }
            androidx.compose.animation.AnimatedContent(
                targetState = page,
                transitionSpec = { (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(260)) { it / 12 }) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                label = "plansPage"
            ) { pg ->
                if (pg == 0) Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("قیمت و پرداخت داخل کافه‌بازار انجام می‌شود. خرید یک‌بار است و با حساب بازارتان روی هر گوشی بازیابی می‌شود.", style = Ty.small, color = p.textDim)
                    Reveal(0) {
                        PlanCard(
                            "پریمیوم", "همه‌ی امکانات بدون محدودیت", Icons.Rounded.WorkspacePremium,
                            PREMIUM_FEATURES, owned = plan.isPro, primary = true,
                            button = if (plan.isPro) "فعال است ✓" else "خرید اشتراک پریمیوم",
                            enabled = !plan.isPro && !billing.working
                        ) { billing.buy(Config.PREMIUM_SKU) }
                    }
                    Reveal(1) { PlanTable() }
                    SoftButton("بررسی دوباره‌ی خرید (بازیابی)", { billing.restore() }, Modifier.fillMaxWidth())
                    if (billing.working) Text("در حال ارتباط با کافه‌بازار…", style = Ty.small, color = p.textDim)
                } else SubscriptionHistory(plan)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PlanHero(tierName: String, paid: Boolean) {
    val p = pal
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "planHero")
    val spin by t.animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(9000, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
    val glow by t.animateFloat(0.85f, 1.15f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1600), androidx.compose.animation.core.RepeatMode.Reverse), label = "glow")
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Brush.linearGradient(if (paid) listOf(p.g1, p.g2) else listOf(Color(0xFF334155), Color(0xFF475569))))
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("پلن فعلی شما", style = Ty.small, color = Color.White.copy(alpha = 0.8f))
            Text(tierName, style = Ty.title, color = Color.White)
            Text(if (paid) "ممنون که از ما حمایت می‌کنید" else "با ارتقا، همه‌ی امکانات باز می‌شود", style = Ty.small, color = Color.White.copy(alpha = 0.85f))
        }
        Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(84.dp).graphicsLayer { rotationZ = spin; scaleX = glow; scaleY = glow }.clip(CircleShape).background(Brush.sweepGradient(listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.05f)))))
            Icon(Icons.Rounded.WorkspacePremium, null, tint = Color.White, modifier = Modifier.size(46.dp).graphicsLayer { scaleX = glow; scaleY = glow })
        }
    }
}

@Composable
private fun PlanCard(
    title: String, tagline: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    features: List<String>, owned: Boolean, primary: Boolean, button: String, enabled: Boolean, onBuy: () -> Unit
) {
    val p = pal
    val shape = RoundedCornerShape(28.dp)
    val shift = rememberLoop(2600, reverse = true, enabled = primary && !owned)
    Column(
        Modifier.fillMaxWidth().clip(shape).drawBehind {
            val border = if (primary && !owned) Brush.linearGradient(listOf(p.g1, p.g2, p.g1), start = Offset(0f, 0f), end = Offset(600f * (0.4f + shift.value), 400f)) else Brush.linearGradient(listOf(p.stroke, p.stroke))
            drawRect(border)
        }.padding(if (primary && !owned) 2.dp else 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(27.dp)).background(p.card).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlowIcon(icon, p.g1, p.g2, 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = Ty.h2, color = p.text)
                    Text(tagline, style = Ty.small, color = p.textDim)
                }
                if (owned) Text("فعال", style = Ty.smallM, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(50)).background(p.success).padding(horizontal = 10.dp, vertical = 3.dp))
            }
            Spacer(Modifier.height(12.dp))
            features.forEachIndexed { i, f ->
                val a = remember { androidx.compose.animation.core.Animatable(0f) }
                androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(120L + i * 70L); a.animateTo(1f, androidx.compose.animation.core.tween(260)) }
                Box(Modifier.graphicsLayer { alpha = a.value; translationX = (1f - a.value) * (if (Lang.isFa) 24f else -24f) }) { CheckLine(f) }
            }
            Spacer(Modifier.height(14.dp))
            if (enabled) GradientButton(button, onBuy, Modifier.fillMaxWidth()) else SoftButton(button, {}, Modifier.fillMaxWidth())
        }
    }
}

/** Timeline of every purchase record, newest first, with a line connecting the dots. */
@Composable
private fun SubscriptionHistory(plan: PlanManager) {
    val p = pal
    val list = plan.history
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.card).padding(16.dp)) {
            Text("وضعیت اشتراک", style = Ty.bodyM, color = p.text)
            Spacer(Modifier.height(4.dp))
            Text(
                if (plan.info.verifiedAt > 0) "آخرین بررسی از کافه‌بازار: ${formatDateTime(plan.info.verifiedAt)}" else "هنوز از کافه‌بازار بررسی نشده است.",
                style = Ty.small, color = p.textDim
            )
        }
        Spacer(Modifier.height(14.dp))
        if (list.isEmpty()) {
            Text(
                "هنوز خریدی ثبت نشده است. بعد از خرید یا «بررسی دوباره‌ی خرید» در بخش پلن‌ها، سابقه‌ی اشتراک اینجا نمایش داده می‌شود.",
                style = Ty.body, color = p.textDim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
            )
        }
        list.forEachIndexed { i, e ->
            val a = remember { androidx.compose.animation.core.Animatable(0f) }
            androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(i * 90L); a.animateTo(1f, androidx.compose.animation.core.tween(320)) }
            val c = if (i == 0) p.success else p.textDim
            Row(Modifier.fillMaxWidth().graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 18f }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(26.dp)) {
                    Box(Modifier.size(16.dp).clip(CircleShape).background(c))
                    if (i != list.lastIndex) Box(Modifier.width(2.dp).height(104.dp).background(p.stroke))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(p.card).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (e.time > 0) formatDateTime(e.time) else "—", style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
                        Text(if (i == 0) "فعال" else "قبلی", style = Ty.smallM, color = c, modifier = Modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 2.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("محصول: " + e.productId.ifBlank { Config.PREMIUM_SKU }, style = Ty.small.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), color = p.textDim)
                    Text("شماره سفارش: " + e.orderId.ifBlank { "—" }, style = Ty.small.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content), color = p.textDim)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Privacy and permissions: why every permission is asked
// ---------------------------------------------------------------------------------------------

private class PermInfo(val title: String, val tech: String, val why: String, val whenAsked: String)

private val PERMS_INFO = listOf(
    PermInfo("مخاطبین", "READ_CONTACTS / WRITE_CONTACTS", "خواندن مخاطبین برای ساختن پشتیبان یا ارسال به گوشی دیگر، و نوشتن آن‌ها هنگام بازیابی.", "وقتی بخش «مخاطبین» را باز می‌کنید."),
    PermInfo("تاریخچه‌ی تماس‌ها", "READ_CALL_LOG / WRITE_CALL_LOG", "خواندن تماس‌ها برای پشتیبان/انتقال و برگرداندن آن‌ها هنگام بازیابی.", "وقتی بخش «تماس‌ها» را باز می‌کنید."),
    PermInfo("پیامک‌ها", "READ_SMS / RECEIVE_SMS + نقش «برنامه‌ی پیش‌فرض پیامک»", "خواندن پیامک برای پشتیبان/انتقال. اندروید برای نوشتن پیامک‌ها هنگام بازیابی فقط به برنامه‌ی پیش‌فرض پیامک اجازه می‌دهد؛ بعد از بازیابی برنامه‌ی قبلی را برمی‌گردانید. تا وقتی برنامه پیش‌فرض است، پیامک‌های رسیده را در صندوق ورودی گوشی ذخیره و اعلان می‌کند.", "وقتی بخش «پیامک‌ها» را باز می‌کنید و موقع بازیابی."),
    PermInfo("تصاویر، ویدیوها و صدا", "READ_MEDIA_IMAGES / VIDEO / AUDIO", "نمایش فهرست و پیش‌نمایش رسانه‌ها برای انتخاب و انتقال.", "وقتی تب تصاویر، ویدیوها یا موسیقی را باز می‌کنید."),
    PermInfo("دسترسی به همه‌ی فایل‌ها", "MANAGE_EXTERNAL_STORAGE", "فقط برای «جستجوی عمیق»: دیدن پوشه‌های مخفی و پوشه‌های پیام‌رسان‌ها (تلگرام، ایتا…)، اسناد و فایل‌های بدون پسوند. فایل‌ها فقط روی همین گوشی فهرست می‌شوند.", "فقط وقتی «جستجوی عمیق» را می‌زنید؛ از صفحه‌ی تنظیمات سیستم داده می‌شود."),
    PermInfo("فهرست برنامه‌های نصب‌شده", "QUERY_ALL_PACKAGES", "نمایش برنامه‌ها در تب «برنامه‌ها» تا فایل APK آن‌ها را انتقال یا پشتیبان بگیرید.", "فقط در حالت پیشرفته."),
    PermInfo("نصب برنامه", "REQUEST_INSTALL_PACKAGES", "نصب دوباره‌ی APKهای پشتیبان‌گرفته‌شده. هر بار خود سیستم از شما تأیید می‌گیرد.", "فقط وقتی نصب دوباره‌ی برنامه را بزنید."),
    PermInfo("دوربین", "CAMERA", "فقط برای اسکن QR گوشی گیرنده. تصویر ذخیره یا ارسال نمی‌شود.", "وقتی در بخش «ارسال» اسکن را شروع می‌کنید."),
    PermInfo("دستگاه‌های نزدیک / موقعیت", "NEARBY_WIFI_DEVICES (اندروید ۱۳+) یا ACCESS_FINE_LOCATION (قدیمی‌تر)، ACCESS_WIFI_STATE، CHANGE_WIFI_STATE", "اندروید برای ساخت شبکه‌ی Wi-Fi Direct بین دو گوشی این اجازه را می‌خواهد. موقعیت مکانی شما خوانده یا ذخیره نمی‌شود.", "وقتی «دریافت» را می‌زنید و گوشی شبکه‌ی مستقیم می‌سازد."),
    PermInfo("وضعیت شبکه و اینترنت", "ACCESS_NETWORK_STATE، INTERNET", "بار اول برای بررسی روشن بودن اینترنت و اتصال به کافه‌بازار (تشخیص خرید). انتقال بین دو گوشی از اینترنت استفاده نمی‌کند و فقط با شبکه‌ی محلی انجام می‌شود.", "هنگام اجرا."),
    PermInfo("تقویم", "READ_CALENDAR / WRITE_CALENDAR", "خروجی گرفتن و بازیابی رویدادهای تقویم (ابزارهای پیشرفته).", "فقط با انتخاب خودتان."),
    PermInfo("اعلان و سرویس پیش‌زمینه", "POST_NOTIFICATIONS، FOREGROUND_SERVICE (dataSync)", "نمایش پیشرفت پشتیبان‌های طولانی تا با بستن برنامه متوقف نشوند.", "هنگام شروع کار طولانی."),
    PermInfo("پرداخت کافه‌بازار", "PAY_THROUGH_BAZAAR", "خرید و تشخیص پلن‌ها. پرداخت فقط داخل کافه‌بازار انجام می‌شود و برنامه به اطلاعات بانکی شما دسترسی ندارد.", "هنگام خرید و بررسی اشتراک.")
)

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val p = pal
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
        TopBar("حریم خصوصی و دسترسی‌ها", onBack)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("اطلاعات شما مال خودتان است", style = Ty.h2, color = p.text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• هیچ سروری برای ذخیره‌ی مخاطبین، پیامک، تماس یا فایل‌های شما وجود ندارد.\n" +
                            "• انتقال بین دو گوشی مستقیم و بدون اینترنت است و با AES-256-GCM و یک کد یک‌بارمصرف رمزنگاری می‌شود.\n" +
                            "• فایل پشتیبان فقط در جایی ذخیره می‌شود که خودتان انتخاب کنید.\n" +
                            "• هیچ تبلیغ، ردیاب یا تحلیل‌گری در برنامه نیست.\n" +
                            "• هر دسترسی فقط وقتی خواسته می‌شود که همان قابلیت را باز کنید، همراه با توضیح. می‌توانید هر زمان از تنظیمات اندروید آن را بگیرید.",
                        style = Ty.body, color = p.textDim
                    )
                }
            }
            Text("چرا هر دسترسی لازم است؟", style = Ty.h2, color = p.text, modifier = Modifier.padding(top = 6.dp))
            PERMS_INFO.forEach { i ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(i.title, style = Ty.bodyM, color = p.text)
                        Text(i.tech, style = Ty.small, color = p.g1)
                        Spacer(Modifier.height(4.dp))
                        Text(i.why, style = Ty.small, color = p.textDim)
                        Spacer(Modifier.height(2.dp))
                        Text("زمان درخواست: ${i.whenAsked}", style = Ty.small, color = p.textDim)
                    }
                }
            }
            Text("متن کامل سیاست حریم خصوصی در صفحه‌ی برنامه در کافه‌بازار و مخزن پروژه (store/privacy-policy-fa.md) موجود است.", style = Ty.small, color = p.textDim)
            Spacer(Modifier.height(16.dp))
        }
    }
}


internal fun resetSteps() = listOf(
    TourStep("rs_create", "قبل از ریست", "از مخاطبین، پیامک و فایل‌ها پشتیبان بسازید و آن را در حافظه‌ی خارجی یا هر پوشه‌ای که می‌خواهید بگذارید.", Icons.Rounded.Backup),
    TourStep("rs_restore", "بعد از ریست", "جستجوی عمیق فایل پشتیبان را خودش در همه‌ی پوشه‌های گوشی پیدا می‌کند؛ فقط آن را انتخاب و بازیابی کنید.", Icons.Rounded.Search)
)

/** Animated comparison: free against premium. */
@Composable
private fun PlanTable() {
    val p = pal
    val shape = RoundedCornerShape(20.dp)
    val rows = listOf(
        "انتخاب تکی فایل‌ها" to true, "پیش‌نمایش فایل‌ها" to false, "آهنگ‌ها، عکس و ویدیوی اخیر" to true, "ارسال فایل" to true, "ارسال نامحدود" to false, "هنرمندان، آلبوم‌ها و پوشه‌ها" to false, "انتخاب همه" to false, "مخاطبین، تماس‌ها و پیامک‌ها" to false, "جستجوی عمیق" to false, "تشخیص فایل‌های تکراری" to false, "فیلتر فرمت" to false, "ریست فکتوری" to false, "رمز و قفل برنامه" to false
    )
    Column(Modifier.fillMaxWidth().clip(shape).background(p.card).border(1.dp, p.stroke, shape)) {
        Row(Modifier.fillMaxWidth().background(p.g1.copy(alpha = 0.2f)).padding(14.dp)) {
            Text("امکانات", style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
            Text("رایگان", style = Ty.smallM, color = p.textDim, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
            Text("پریمیوم", style = Ty.smallM, color = p.g1, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
        }
        rows.forEachIndexed { i, (name, free) ->
            val a = remember { androidx.compose.animation.core.Animatable(0f) }
            androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(i * 70L); a.animateTo(1f, androidx.compose.animation.core.tween(320)) }
            Row(
                Modifier.fillMaxWidth().graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 24f }
                    .background(p.g1.copy(alpha = if (i % 2 == 1) 0.05f else 0f)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(name, style = Ty.small, color = p.text, modifier = Modifier.weight(1f))
                Text(if (free) "✓" else "🔒", style = Ty.bodyM, color = p.textDim, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
                Text("✓", style = Ty.bodyM, color = p.success, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp).graphicsLayer { scaleX = a.value; scaleY = a.value })
            }
        }
    }
}
