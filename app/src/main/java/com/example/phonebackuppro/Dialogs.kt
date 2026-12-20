package com.example.phonebackuppro

import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val BasicFeatures = listOf(
    "پشتیبان و بازیابی تماس‌ها و پیامک‌ها",
    "پشتیبان کامل: مخاطبین، تماس‌ها و پیامک‌ها با هم",
    "انتخاب دلخواه مخاطبین، تماس‌ها و پیامک‌ها",
    "بازیابی دلخواه: انتخاب افراد و موارد از داخل فایل",
    "جستجو و فیلتر بسیار پیشرفته",
    "جزئیات تماس‌ها و متن پیامک‌ها",
    "ذخیره‌ی فایل در هر مسیر دلخواه و اشتراک‌گذاری آن",
    "انتقال مستقیم رمزنگاری‌شده‌ی همه‌ی اطلاعات به گوشی دیگر",
    "حمایت از ادامه‌ی توسعه‌ی برنامه 💜"
)

private val ProFeatures = listOf(
    "حالت پیشرفته: جستجوی عمیق عکس‌ها، فیلم‌ها و فایل‌ها (حتی پوشه‌های مخفی)",
    "پشتیبان افزایشی از عکس، فیلم، اسناد و رسانه‌ی پیام‌رسان‌ها",
    "بازیابی فایل‌ها با پیش‌نمایش و بررسی سلامت SHA-256",
    "تشخیص فایل‌های تکراری و سطل بازیافت امن",
    "پشتیبان خودکار روزانه یا هفتگی (با شرط شارژ و فضای خالی)",
    "پشتیبان و نصب مجدد برنامه‌ها (APK، شامل Split)",
    "تقویم (خروجی و بازیابی)، MMS، حساب‌ها و مشخصات دستگاه"
)

@Composable
fun PaywallDialog(billing: BillingManager, plan: PlanManager, needPro: Boolean = false, onDismiss: () -> Unit) {
    val p = pal
    var pro by remember { mutableStateOf(needPro) }
    // closes itself as soon as the package being shown is active
    LaunchedEffect(plan.tier, pro) { if (if (pro) plan.isPro else plan.isPaid) onDismiss() }
    val pulse by rememberInfiniteTransition(label = "crown").animateFloat(
        0.94f, 1.08f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "crownS"
    )
    val upgrade = pro && plan.isPaid && Config.PRO_UPGRADE_SKU.isNotBlank()
    AppDialog(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(78.dp).scale(pulse).clip(CircleShape).background(p.brush),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Star, null, tint = Color.White, modifier = Modifier.size(42.dp)) }
            Spacer(Modifier.height(14.dp))
            Text(if (pro) "بسته‌ی حرفه‌ای" else "بسته‌ی پایه", style = Ty.title, color = p.text)
            Spacer(Modifier.height(4.dp))
            Text(
                if (pro) "همه‌ی امکانات بسته‌ی پایه، به‌اضافه‌ی حالت پیشرفته. لازم نیست هر دو را بخرید."
                else "پشتیبان‌گیری و بازیابی مخاطبین همیشه رایگان است. بسته‌ی پایه این امکانات را باز می‌کند:",
                style = Ty.small, color = p.textDim, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            val lines = if (pro) listOf("همه‌ی امکانات بسته‌ی پایه") + ProFeatures else BasicFeatures
            lines.forEach {
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(p.success.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Check, null, tint = p.success, modifier = Modifier.size(14.dp)) }
                    Spacer(Modifier.width(10.dp))
                    Text(it, style = Ty.body, color = p.text)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                if (upgrade) plan.upgradePrice else if (pro) plan.proPrice else plan.price,
                style = Ty.big, color = p.text
            )
            Text(
                (if (upgrade) "ارتقا از بسته‌ی پایه • " else "") +
                    (if (Config.USE_SUBSCRIPTION) "اشتراک • پرداخت امن از طریق کافه‌بازار" else "یک‌بار پرداخت • از طریق کافه‌بازار"),
                style = Ty.small, color = p.textDim
            )
            Spacer(Modifier.height(16.dp))
            val sku = if (upgrade) Config.PRO_UPGRADE_SKU else if (pro) Config.PRO_SKU else Config.PREMIUM_SKU
            GradientButton(
                if (billing.working) "در حال اتصال به کافه‌بازار…" else if (pro) "خرید بسته‌ی حرفه‌ای" else "خرید بسته‌ی پایه",
                { billing.buy(sku) }, Modifier.fillMaxWidth(), enabled = !billing.working, icon = Icons.Rounded.Star
            )
            Spacer(Modifier.height(10.dp))
            if (!pro) {
                SoftButton("بسته‌ی حرفه‌ای را ببینید · ${plan.proPrice}", { pro = true }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            } else if (!needPro) {
                SoftButton("بازگشت به بسته‌ی پایه", { pro = false }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
            SoftButton("قبلاً خریده‌ام (بازیابی خرید)", { billing.restore() }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text("فعلاً نه", style = Ty.body, color = p.textDim)
            }
        }
    }
}

/** One-time thank-you shown after a fresh install when Bazaar says this account already owns premium. */
@Composable
fun PremiumThanksDialog(onDismiss: () -> Unit) {
    val p = pal
    val tr = rememberInfiniteTransition(label = "thanks")
    val beat by tr.animateFloat(0.92f, 1.1f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "beat")
    val glow by tr.animateFloat(0.10f, 0.28f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "glow")
    AppDialog(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(118.dp).scale(beat).clip(CircleShape).background(p.g1.copy(alpha = glow)))
                Box(Modifier.size(92.dp).clip(CircleShape).background(p.g2.copy(alpha = glow + 0.08f)))
                Box(
                    Modifier.size(76.dp).scale(beat).clip(CircleShape).background(p.brush),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(40.dp)) }
            }
            Spacer(Modifier.height(16.dp))
            Text("ممنون که کنار ما هستید 💜", style = Ty.title, color = p.text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                "اشتراک پریمیوم شما شناسایی و دوباره فعال شد. همه‌ی امکانات برنامه بدون هیچ محدودیتی در اختیار شماست.",
                style = Ty.body, color = p.textDim, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.clip(CircleShape).background(p.success.copy(alpha = 0.16f)).padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Star, null, tint = p.success, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("پریمیوم فعال است", style = Ty.smallM, color = p.success)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "حمایت شما انگیزه‌ی ما برای بهتر کردن Phone Backup است.",
                style = Ty.small, color = p.textDim, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            GradientButton("شروع", onDismiss, Modifier.fillMaxWidth(), icon = Icons.Rounded.Check)
        }
    }
}

/** Asks where to save: the free default folder, or (premium) any place the user wants. */
@Composable
fun SaveTargetDialog(
    isPaid: Boolean,
    onDownloads: () -> Unit,
    onCustom: () -> Unit,
    onLocked: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = pal
    AppDialog(onDismiss) {
        Column(Modifier.padding(22.dp)) {
            Text("ذخیره در کجا؟", style = Ty.h2, color = p.text)
            Spacer(Modifier.height(14.dp))
            TargetOption(
                Icons.Rounded.Folder, p.info,
                "پوشه‌ی دانلود", "Download/${Config.BACKUP_FOLDER} • رایگان", false, onDownloads
            )
            Spacer(Modifier.height(10.dp))
            TargetOption(
                Icons.Rounded.Storage, p.g1,
                "انتخاب مکان دلخواه", "هر پوشه یا حافظه‌ای که بخواهید",
                !isPaid, if (isPaid) onCustom else onLocked
            )
        }
    }
}

@Composable
private fun TargetOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color,
    title: String, sub: String, locked: Boolean, onClick: () -> Unit
) {
    val p = pal
    AppCard(Modifier.fillMaxWidth().alpha(if (locked) 0.5f else 1f), corner = 18.dp, onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = Ty.bodyM, color = p.text)
                Text(sub, style = Ty.small, color = p.textDim)
            }
            if (locked) Icon(Icons.Rounded.Lock, null, tint = p.warn, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Shown after a backup file was opened. First the phone is scanned (animated radar), then a donut shows how much of the file is
 * ALREADY on the phone and how much is new, every section gets its own card (animated bar, groups, person by person) and the
 * person decides: only the new items (default), or the existing ones again too - for every section or just the ones they pick.
 */
@Composable
fun ImportDialog(
    parsed: ParsedBackup,
    isPaid: Boolean,
    scan: ImportScan?,
    scanning: Boolean,
    onConfirm: (Set<Section>, Set<Section>) -> Unit,
    onCustom: () -> Unit,
    onUpgrade: () -> Unit,
    onCancel: () -> Unit
) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    var chosen by remember { mutableStateOf(if (isPaid) parsed.present else parsed.present.intersect(setOf(Section.CONTACTS))) }
    var again by remember { mutableStateOf(emptySet<Section>()) }
    var open by remember { mutableStateOf<Section?>(null) }
    fun scanOf(s: Section) = scan?.sections?.get(s)?.takeIf { !it.unreadable }
    val present = Section.values().filter { it in parsed.present }
    val newCount = chosen.sumOf { s -> val sc = scanOf(s); if (sc == null) parsed.data.count(s) else if (s in again) sc.total else sc.fresh }
    val hasExisting = scan?.anyExisting == true
    val readable = present.mapNotNull { scanOf(it) }
    val totalAll = readable.sumOf { it.total }
    val exAll = readable.sumOf { it.existing }
    val newAll = totalAll - exAll
    val shownNew by androidx.compose.animation.core.animateIntAsState(newCount, androidx.compose.animation.core.tween(500), label = "newCount")

    AppDialog(onCancel) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("بازیابی از فایل پشتیبان", style = Ty.h2, color = p.text)
            if (parsed.createdAt > 0) Text("ساخته‌شده در ${formatDateTime(parsed.createdAt)}", style = Ty.small, color = p.textDim)
            Spacer(Modifier.height(14.dp))

            // ---- phase 1: the radar scans the phone; phase 2: the donut with the result ----
            androidx.compose.animation.AnimatedContent(
                targetState = scanning || (scan == null),
                transitionSpec = { (androidx.compose.animation.fadeIn(tween(420)) + androidx.compose.animation.scaleIn(tween(420), initialScale = 0.9f)) togetherWith androidx.compose.animation.fadeOut(tween(200)) },
                label = "scanPhase"
            ) { busy ->
                if (busy && scanning) ScanRadar(anim)
                else if (readable.isNotEmpty()) ResultDonut(exAll, newAll, totalAll, anim)
                else Spacer(Modifier.height(1.dp))
            }
            Spacer(Modifier.height(12.dp))

            present.forEachIndexed { idx, s ->
                val on = s in chosen
                val n = parsed.data.count(s)
                val people = parsed.data.people(s)
                val sc = scan?.sections?.get(s)
                Reveal(idx) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(22.dp))
                            .background(Brush.linearGradient(listOf(s.tint().copy(alpha = if (on) 0.14f else 0.05f), p.card)))
                            .border(1.dp, if (on) s.tint().copy(alpha = 0.55f) else p.stroke, RoundedCornerShape(22.dp))
                            .animateContentSize().padding(14.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val lockedS = !isPaid && s != Section.CONTACTS
                            FancyCheck(on, { if (lockedS) onUpgrade() else chosen = if (on) chosen - s else chosen + s }, locked = lockedS)
                            Spacer(Modifier.width(12.dp))
                            IconBadge(s.icon(), s.tint(), 42.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.title, style = Ty.bodyM, color = p.text)
                                Text(
                                    when (s) {
                                        Section.CONTACTS -> "${n.fa()} مخاطب"
                                        Section.CALLS -> "${n.fa()} تماس از ${people.fa()} نفر"
                                        Section.SMS -> "${n.fa()} پیامک از ${people.fa()} نفر"
                                    },
                                    style = Ty.small, color = p.textDim
                                )
                            }
                        }
                        if (sc != null && sc.unreadable) {
                            Spacer(Modifier.height(8.dp))
                            Text("بررسی موارد موجود ممکن نشد (این دسترسی هنوز داده نشده)؛ موارد تکراری هنگام وارد کردن خودکار رد می‌شوند.", style = Ty.small, color = p.textDim)
                        } else if (sc != null) {
                            Spacer(Modifier.height(10.dp))
                            SplitBar(sc.existing, sc.fresh, anim)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (sc.existing > 0) ScanChip("${sc.existing.fa()} از قبل در گوشی هست", p.warn)
                                if (sc.fresh > 0) ScanChip("${sc.fresh.fa()} جدید", p.success)
                            }
                            if (sc.existing == sc.total) {
                                Spacer(Modifier.height(6.dp))
                                Text("همه‌ی موارد این بخش از قبل روی گوشی شما هست.", style = Ty.small, color = p.warn)
                            }
                            if (sc.existing > 0) {
                                val re = s in again
                                val bg by androidx.compose.animation.animateColorAsState(if (re) p.g1.copy(alpha = 0.16f) else p.cardHigh, tween(250), label = "reBg")
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg)
                                        .bounceClick { again = if (re) again - s else again + s }.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FancyCheck(re, { again = if (re) again - s else again + s })
                                    Spacer(Modifier.width(10.dp))
                                    Text("موارد موجود (${sc.existing.fa()}) دوباره هم وارد شوند", style = Ty.small, color = p.text, modifier = Modifier.weight(1f))
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).bounceClick { open = if (open == s) null else s }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (open == s) "بستن جزئیات" else "مشاهده‌ی دقیق موارد", style = Ty.smallM, color = p.g1, modifier = Modifier.weight(1f))
                                val rot by animateFloatAsState(if (open == s) 180f else 0f, tween(300), label = "chev")
                                Icon(Icons.Rounded.ExpandMore, null, tint = p.g1, modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = rot })
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                open == s,
                                enter = androidx.compose.animation.expandVertically(tween(320)) + androidx.compose.animation.fadeIn(tween(320)),
                                exit = androidx.compose.animation.shrinkVertically(tween(240)) + androidx.compose.animation.fadeOut(tween(160))
                            ) {
                                Column {
                                    sc.groups.forEach { g ->
                                        val tint = when (g.state) { 1 -> p.warn; 2 -> p.g2; else -> p.success }
                                        Spacer(Modifier.height(8.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(9.dp).clip(CircleShape).background(tint))
                                            Spacer(Modifier.width(8.dp))
                                            Text(g.title, style = Ty.smallM, color = tint, modifier = Modifier.weight(1f))
                                            Text(g.items.size.fa(), style = Ty.smallM, color = tint)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.07f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                                            g.items.take(30).forEach { it ->
                                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(it.title, style = Ty.small, color = p.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(it.sub, style = Ty.small, color = p.textDim, maxLines = 1)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        when (it.state) { 1 -> "موجود"; 2 -> "نیمه‌جدید"; else -> "جدید" }, style = Ty.small, color = tint,
                                                        modifier = Modifier.clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (g.items.size > 30) Text("و ${(g.items.size - 30).fa()} مورد دیگر…", style = Ty.small, color = p.textDim, modifier = Modifier.padding(vertical = 4.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.g1.copy(alpha = 0.09f)).padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.Info, null, tint = p.g1, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    if (hasExisting)
                        "بخشی از این فایل از قبل روی گوشی شما هست. به‌طور پیش‌فرض فقط موارد جدید وارد می‌شود تا چیزی دوبار ثبت نشود. اگر موارد موجود را هم دوباره می‌خواهید، گزینه‌ی کنار هر بخش را روشن کنید یا «وارد کردن همه» را بزنید."
                    else "موارد تکراری (که از قبل در گوشی هست) وارد نمی‌شوند؛ فقط موارد جدید اضافه می‌شوند و در پایان گزارش کامل می‌بینید.",
                    style = Ty.small, color = p.textDim
                )
            }
            if (Section.SMS in parsed.present) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "برای بازیابی پیامک، اندروید از شما می‌خواهد این برنامه را موقتاً «برنامه‌ی پیش‌فرض پیامک» کنید. " +
                        "بعد از پایان کار دوباره برنامه‌ی قبلی را انتخاب کنید.",
                    style = Ty.small, color = p.warn
                )
            }
            Spacer(Modifier.height(16.dp))
            GradientButton(
                if (hasExisting) "وارد کردن فقط موارد جدید (${shownNew.fa()})" else "بازیابی همه‌ی موارد انتخاب‌شده",
                { onConfirm(chosen, again.intersect(chosen)) },
                Modifier.fillMaxWidth(), enabled = chosen.isNotEmpty() && !scanning && (!hasExisting || newCount > 0), icon = Icons.Rounded.Restore
            )
            if (hasExisting) {
                Spacer(Modifier.height(8.dp))
                SoftButton("وارد کردن همه‌ی موارد، حتی موجودها", { onConfirm(chosen, chosen) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Restore)
            }
            Spacer(Modifier.height(8.dp))
            SoftButton(
                "انتخاب دلخواه افراد و موارد",
                { if (isPaid) onCustom() else onUpgrade() },
                Modifier.fillMaxWidth(), icon = Icons.Rounded.Tune, locked = !isPaid
            )
            Spacer(Modifier.height(8.dp))
            SoftButton("انصراف", onCancel, Modifier.fillMaxWidth())
        }
    }
}

/** Radar while the phone is being checked: expanding rings, a turning beam and the phone in the middle. */
@Composable
private fun ScanRadar(anim: Boolean) {
    val p = pal
    val k = rememberLoop(1800, enabled = anim)
    val sweep = rememberLoop(2400, enabled = anim, from = 0f, to = 360f)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val c = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                val r = size.minDimension / 2
                drawCircle(p.g1.copy(alpha = 0.08f), r, c)
                for (i in 0..2) {
                    val f = (k.value + i / 3f) % 1f
                    drawCircle(p.g1.copy(alpha = (1f - f) * 0.45f), r * (0.3f + 0.7f * f), c, style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
                }
                androidx.compose.ui.graphics.drawscope.rotate(sweep.value, c) {
                    drawArc(
                        Brush.sweepGradient(listOf(Color.Transparent, p.g1.copy(alpha = 0.6f)), c), -70f, 70f, true,
                        androidx.compose.ui.geometry.Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2)
                    )
                }
            }
            Box(Modifier.size(46.dp).clip(CircleShape).background(p.brush), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Search, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("در حال بررسی گوشی شما؛ ببینیم کدام موارد از قبل وجود دارد…", style = Ty.small, color = p.textDim, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** The result of the check: a ring split into "already on the phone" and "new", counting up in the middle. */
@Composable
private fun ResultDonut(existing: Int, fresh: Int, total: Int, anim: Boolean) {
    val p = pal
    val prog by animateFloatAsState(1f, tween(if (anim) 1100 else 0, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "donut")
    val shownFresh by androidx.compose.animation.core.animateIntAsState(fresh, tween(if (anim) 1100 else 0), label = "donutN")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(24.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val st = 14.dp.toPx()
                val tl = androidx.compose.ui.geometry.Offset(st / 2, st / 2)
                val sz = androidx.compose.ui.geometry.Size(size.width - st, size.height - st)
                val e = if (total > 0) existing.toFloat() / total else 0f
                val gap = if (existing > 0 && fresh > 0) 5f else 0f
                drawArc(p.cardHigh, 0f, 360f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(st))
                if (existing > 0) drawArc(p.warn, -90f, (360f * e - gap).coerceAtLeast(1f) * prog, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(st, cap = androidx.compose.ui.graphics.StrokeCap.Butt))
                if (fresh > 0) drawArc(p.success, -90f + 360f * e, (360f * (1f - e) - gap).coerceAtLeast(1f) * prog, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(st, cap = androidx.compose.ui.graphics.StrokeCap.Butt))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(shownFresh.fa(), style = Ty.title, color = p.text)
                Text("جدید", style = Ty.small, color = p.textDim)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("نتیجه‌ی بررسی گوشی", style = Ty.bodyM, color = p.text)
            LegendRow(p.warn, "از قبل در گوشی هست", existing)
            LegendRow(p.success, "جدید (روی گوشی نیست)", fresh)
            Text("از ${total.fa()} مورد داخل فایل", style = Ty.small, color = p.textDim)
        }
    }
}

@Composable
private fun LegendRow(tint: Color, label: String, n: Int) {
    val p = pal
    val shown by androidx.compose.animation.core.animateIntAsState(n, tween(900), label = "legend")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(tint))
        Spacer(Modifier.width(8.dp))
        Text(label, style = Ty.small, color = p.textDim, modifier = Modifier.weight(1f))
        Text(shown.fa(), style = Ty.bodyM, color = tint)
    }
}

/** Thin bar: the amber part is already on the phone, the green part is new; it grows in when the card appears. */
@Composable
private fun SplitBar(existing: Int, fresh: Int, anim: Boolean) {
    val p = pal
    val total = (existing + fresh).coerceAtLeast(1)
    val grow by animateFloatAsState(1f, tween(if (anim) 900 else 0, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "splitGrow")
    Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(p.cardHigh)) {
        if (existing > 0) Box(Modifier.weight(existing.toFloat() / total * grow + 0.0001f).fillMaxHeight().background(p.warn))
        if (fresh > 0) Box(Modifier.weight(fresh.toFloat() / total * grow + 0.0001f).fillMaxHeight().background(p.success))
        if (grow < 1f) Box(Modifier.weight((1f - grow) + 0.0001f).fillMaxHeight())
    }
}

@Composable
private fun ScanChip(text: String, tint: Color) {
    Text(
        text, style = Ty.small, color = tint,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

@Composable
fun ImportDialog(
    parsed: ParsedBackup,
    isPaid: Boolean,
    onConfirm: (Set<Section>) -> Unit,
    onCustom: () -> Unit,
    onUpgrade: () -> Unit,
    onCancel: () -> Unit
) {
    val p = pal
    var chosen by remember { mutableStateOf(if (isPaid) parsed.present else parsed.present.intersect(setOf(Section.CONTACTS))) }
    AppDialog(onCancel) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(22.dp)) {
            Text("بازیابی از فایل پشتیبان", style = Ty.h2, color = p.text)
            if (parsed.createdAt > 0) {
                Text("ساخته‌شده در ${formatDateTime(parsed.createdAt)}", style = Ty.small, color = p.textDim)
            }
            Spacer(Modifier.height(4.dp))
            Text("محتوای این فایل:", style = Ty.small, color = p.textDim)
            Spacer(Modifier.height(10.dp))
            Section.values().filter { it in parsed.present }.forEach { s ->
                val on = s in chosen
                val n = parsed.data.count(s)
                val people = parsed.data.people(s)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lockedS = !isPaid && s != Section.CONTACTS
                    FancyCheck(on, { if (lockedS) onUpgrade() else chosen = if (on) chosen - s else chosen + s }, locked = lockedS)
                    Spacer(Modifier.width(12.dp))
                    IconBadge(s.icon(), s.tint(), 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = Ty.bodyM, color = p.text)
                        Text(
                            when (s) {
                                Section.CONTACTS -> "${n.fa()} مخاطب"
                                Section.CALLS -> "${n.fa()} تماس از ${people.fa()} نفر"
                                Section.SMS -> "${n.fa()} پیامک از ${people.fa()} نفر"
                            },
                            style = Ty.small, color = p.textDim
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "موارد تکراری (که از قبل در گوشی هست) وارد نمی‌شوند؛ فقط موارد جدید اضافه می‌شوند و در پایان گزارش کامل می‌بینید.",
                style = Ty.small, color = p.textDim
            )
            if (Section.SMS in parsed.present) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "برای بازیابی پیامک، اندروید از شما می‌خواهد این برنامه را موقتاً «برنامه‌ی پیش‌فرض پیامک» کنید. " +
                        "بعد از پایان کار دوباره برنامه‌ی قبلی را انتخاب کنید.",
                    style = Ty.small, color = p.warn
                )
            }
            Spacer(Modifier.height(16.dp))
            GradientButton(
                "بازیابی همه‌ی موارد انتخاب‌شده", { onConfirm(chosen) },
                Modifier.fillMaxWidth(), enabled = chosen.isNotEmpty(), icon = Icons.Rounded.Restore
            )
            Spacer(Modifier.height(8.dp))
            SoftButton(
                "انتخاب دلخواه افراد و موارد",
                { if (isPaid) onCustom() else onUpgrade() },
                Modifier.fillMaxWidth(), icon = Icons.Rounded.Tune, locked = !isPaid
            )
            Spacer(Modifier.height(8.dp))
            SoftButton("انصراف", onCancel, Modifier.fillMaxWidth())
        }
    }
}
