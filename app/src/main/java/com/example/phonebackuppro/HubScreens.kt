package com.example.phonebackuppro

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// =============================================================================================
//  Home: goes straight into the advanced backup (the simple app is only advertised in Settings)
// =============================================================================================

@Composable
fun HubScreen(
    tier: Int,
    onTransfer: () -> Unit,
    onReset: () -> Unit,
    onPlans: () -> Unit,
    onSettings: () -> Unit,
    onPrivacy: () -> Unit,
    onAbout: () -> Unit
) {
    val p = pal
    val language = LocalLanguage.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoTile(46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Phone Backup Ultra", style = Ty.h2, color = p.text)
                Text(language.text("طراحی شده توسط ${Config.DEVELOPER}", "By ${Config.DEVELOPER}"), style = Ty.small, color = p.textDim)
            }
            Text(
                when (tier) { 2 -> language.text("پیشرفته", "Pro"); 1 -> language.text("ساده", "Basic"); else -> language.text("رایگان", "Free") },
                style = Ty.smallM.copy(fontSize = 11.sp), color = if (tier > 0) Color.White else p.textDim,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(if (tier > 0) p.brush else androidx.compose.ui.graphics.SolidColor(p.cardHigh))
                    .bounceClick(onClick = onPlans).padding(horizontal = 12.dp, vertical = 5.dp)
            )
            GuideButton()
        }
        Spacer(Modifier.height(16.dp))
        Reveal(0) { HubHero() }
        Spacer(Modifier.height(18.dp))
        Reveal(1) {
            ActionCard(
                language.text("انتقال به گوشی دیگر", "Phone-to-phone transfer"), language.text("ارسال و دریافت مستقیم بین دو گوشی، بدون اینترنت", "Send and receive files directly, without internet"),
                Icons.Rounded.SwapHoriz, primary = true, locked = false,
                chips = listOf("QR", "Wi-Fi Direct", language.text("بلوتوث", "Bluetooth")), anchor = "home-transfer", onClick = onTransfer
            )
        }
        Spacer(Modifier.height(12.dp))
        Reveal(2) {
            ActionCard(
                language.text("پیش از ریست فکتوری", "Before a factory reset"), language.text("پشتیبان بگیرید و بعد از ریست، با جستجوی عمیق پیدایش کنید", "Create a backup and find it again after resetting"),
                Icons.Rounded.RestartAlt, primary = false, locked = tier < 2,
                chips = listOf(language.text("پشتیبان", "Backup"), language.text("جستجوی عمیق", "Deep search")), anchor = "home-reset", onClick = onReset
            )
        }
        Spacer(Modifier.height(16.dp))
        Reveal(3) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeaturePill(Icons.Rounded.Shield, language.text("رمزنگاری AES-256", "AES-256 encryption"))
                FeaturePill(Icons.Rounded.Search, language.text("جستجوی عمیق", "Deep search"))
                FeaturePill(Icons.Rounded.ContentCopy, language.text("حذف تکراری‌ها", "Duplicate filtering"))
                FeaturePill(Icons.Rounded.Wifi, language.text("بدون اینترنت", "Works offline"))
            }
        }
        Spacer(Modifier.height(18.dp))
        Reveal(4) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(26.dp)).padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                BottomAction(Icons.Rounded.Star, language.text("پلن‌ها", "Plans"), onPlans)
                BottomAction(Icons.Rounded.Security, language.text("حریم خصوصی", "Privacy"), onPrivacy)
                BottomAction(Icons.Rounded.Settings, language.text("تنظیمات", "Settings"), onSettings)
                BottomAction(Icons.Rounded.Info, language.text("درباره", "About"), onAbout)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/** Gradient banner with slowly drifting light orbs and the logo. */
@Composable
private fun HubHero() {
    val p = pal
    val language = LocalLanguage.current
    val anim = LocalSettings.current?.animations != false
    val t by rememberInfiniteTransition(label = "hero").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "heroT")
    val k = if (anim) t else 0f
    val shape = RoundedCornerShape(32.dp)
    // A fixed slate-indigo banner (NOT the accent gradient): the two action cards below use the accent gradient,
    // so the info banner must not look like a third button.
    val infoBrush = Brush.linearGradient(
        if (p.dark) listOf(Color(0xFF1B2540), Color(0xFF2A3560)) else listOf(Color(0xFF3B4A7A), Color(0xFF5566A8))
    )
    Box(Modifier.fillMaxWidth().height(170.dp).clip(shape).background(infoBrush)) {
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0 until 7) {
                val a = (k + i / 7f) * 2f * PI.toFloat()
                val x = size.width * (0.12f + 0.76f * ((i * 0.37f) % 1f)) + cos(a) * 18f
                val y = size.height * (0.15f + 0.7f * ((i * 0.53f) % 1f)) + sin(a) * 14f
                drawCircle(Color.White.copy(alpha = 0.10f + 0.04f * (i % 3)), radius = 26f + (i % 4) * 14f, center = Offset(x, y))
            }
            for (r in 1..3) drawCircle(Color.White.copy(alpha = 0.10f), radius = size.height * (0.25f * r + 0.04f * sin(k * 6.28f)), center = Offset(size.width * 0.18f, size.height * 0.5f), style = Stroke(2f))
        }
        Row(Modifier.fillMaxSize().padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(language.text("پشتیبان پیشرفته", "Advanced backup"), style = Ty.title.copy(fontSize = 24.sp), color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(language.text("عکس، ویدیو، موسیقی، اسناد، برنامه‌ها، مخاطبین، تماس‌ها و پیامک‌ها؛ همه در یک جا.", "Photos, videos, music, documents, apps, contacts, calls and messages in one place."), style = Ty.small, color = Color.White.copy(alpha = 0.88f))
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(84.dp).clip(RoundedCornerShape(28.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                LogoCanvas(Modifier.size(84.dp), glow = 0f)
            }
        }
    }
}

@Composable
private fun ActionCard(title: String, sub: String, icon: ImageVector, primary: Boolean, locked: Boolean, chips: List<String>, anchor: String, onClick: () -> Unit) {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val float by rememberInfiniteTransition(label = "actFloat").animateFloat(-4f, 4f, infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "actFloatY")
    val shape = RoundedCornerShape(28.dp)
    val fg = if (primary) Color.White else p.text
    val dim = if (primary) Color.White.copy(alpha = 0.85f) else p.textDim
    Box(
        Modifier.fillMaxWidth().guideAnchor(anchor).clip(shape)
            .background(if (primary) p.brush else androidx.compose.ui.graphics.SolidColor(p.card))
            .border(1.dp, if (primary) Color.Transparent else p.stroke, shape)
            .bounceClick(onClick = onClick)
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(70.dp).offset(y = (if (anim) float else 0f).dp).clip(RoundedCornerShape(24.dp))
                    .background(if (primary) Color.White.copy(alpha = 0.22f) else p.g1.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = if (primary) Color.White else p.g1, modifier = Modifier.size(38.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = Ty.h2.copy(fontSize = 18.sp), color = fg)
                    if (locked) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.Lock, null, tint = dim, modifier = Modifier.size(15.dp)) }
                }
                Text(sub, style = Ty.small, color = dim)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chips.forEach {
                        Text(
                            it, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 14.sp), color = fg,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (primary) Color.White.copy(alpha = 0.2f) else p.cardHigh).padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Icon(Icons.Rounded.ChevronLeft, null, tint = dim, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun FeaturePill(icon: ImageVector, text: String) {
    val p = pal
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = p.g1, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = Ty.smallM, color = p.text, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun BottomAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val p = pal
    Column(Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).bounceClick(onClick = onClick).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(p.cardHigh), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = p.g1, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 14.sp), color = p.textDim, textAlign = TextAlign.Center, maxLines = 1)
    }
}

// =============================================================================================
//  Transfer to another phone
// =============================================================================================

@Composable
fun TransferHomeScreen(onBack: () -> Unit, onSend: () -> Unit, onReceive: () -> Unit) {
    val p = pal
    val language = LocalLanguage.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
        HeroHeader(language.text("انتقال به گوشی دیگر", "Phone-to-phone transfer"), language.text("مستقیم، بدون آپلود فایل", "Direct transfer, no uploads"), onBack)
        Column(Modifier.padding(horizontal = 18.dp)) {
            Reveal(0) { PhoneLinkHero() }
            Spacer(Modifier.height(16.dp))
            Reveal(1) {
                BigAction(language.text("ارسال", "Send"), language.text("فایل‌ها را انتخاب کنید", "Choose files to send"), Icons.AutoMirrored.Rounded.Send,
                    Brush.linearGradient(listOf(Color(0xFF1F564B), Color(0xFF103632))), "transfer-send", onSend)
            }
            Spacer(Modifier.height(10.dp))
            Reveal(2) {
                BigAction(language.text("دریافت", "Receive"), language.text("کد اتصال را به فرستنده نشان دهید", "Show a pairing code to the sender"), Icons.Rounded.FileDownload,
                    Brush.linearGradient(listOf(Color(0xFF29515E), Color(0xFF132E3A))), "transfer-receive", onReceive)
            }
            Spacer(Modifier.height(18.dp))
            Reveal(3) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeaturePill(Icons.Rounded.QrCodeScanner, language.text("اتصال با QR", "QR pairing"))
                    FeaturePill(Icons.Rounded.Wifi, "Wi-Fi Direct")
                    FeaturePill(Icons.Rounded.Bluetooth, language.text("بلوتوث", "Bluetooth"))
                    FeaturePill(Icons.Rounded.Lock, "AES-256-GCM")
                }
            }
            Spacer(Modifier.height(18.dp))
            Reveal(4) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(p.card).border(1.dp, p.stroke, RoundedCornerShape(26.dp)).padding(18.dp)
                ) {
                    Text(language.text("چطور کار می‌کند؟", "How it works"), style = Ty.h2, color = p.text)
                    Spacer(Modifier.height(12.dp))
                    StepLine(1, Icons.Rounded.PhoneAndroid, language.text("آماده شوید", "Open the app"), language.text("در گوشی مبدأ «ارسال» و در گوشی مقصد «دریافت» را بزنید.", "Tap Send on the source phone and Receive on the destination phone."), last = false)
                    StepLine(2, Icons.Rounded.QrCodeScanner, language.text("گوشی‌ها را وصل کنید", "Pair the phones"), language.text("QR گیرنده را اسکن کنید یا نام گوشی را در رادار بزنید.", "Scan the receiver QR or tap the phone’s name on the radar."), last = false)
                    StepLine(3, Icons.Rounded.Shield, language.text("نتیجه را ببینید", "Check the result"), language.text("وضعیت هر فایل در صفحهٔ انتقال نمایش داده می‌شود.", "The transfer screen shows the status of each file."), last = true)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun BigAction(title: String, sub: String, icon: ImageVector, brush: Brush, anchor: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val rtl = LocalLanguage.current == AppLanguage.PERSIAN
    Row(
        Modifier.fillMaxWidth().guideAnchor(anchor).clip(shape).background(brush).border(1.dp, Color.White.copy(alpha = .14f), shape)
            .bounceClick(onClick = onClick).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color(0xFFC9FBEA), modifier = Modifier.size(28.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.h2, color = Color.White)
            Text(sub, style = Ty.small, color = Color(0xFFE4F5F2))
        }
        Icon(Icons.Rounded.ChevronLeft, null, tint = Color.White, modifier = Modifier.graphicsLayer { scaleX = if (rtl) 1f else -1f })
    }
}

@Composable
private fun StepLine(n: Int, icon: ImageVector, title: String, text: String, last: Boolean) {
    val p = pal
    Row(Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(p.brush), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp))
            }
            if (!last) Box(Modifier.width(2.dp).height(26.dp).background(p.g1.copy(alpha = 0.35f)))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 10.dp)) {
            Text("${LocalLanguage.current.number(n)}. $title", style = Ty.bodyM, color = p.text)
            Text(text, style = Ty.small, color = p.textDim)
        }
    }
}

/** Two phones with data packets flying from one to the other. */
@Composable
private fun PhoneLinkHero() {
    val p = pal
    val anim = LocalSettings.current?.animations != false
    val t by rememberInfiniteTransition(label = "link").animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "linkT")
    val k = if (anim) t else 0.4f
    val shape = RoundedCornerShape(30.dp)
    Box(Modifier.fillMaxWidth().height(190.dp).clip(shape).background(p.card).border(1.dp, p.stroke, shape)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pw = h * 0.30f
            val ph = pw * 1.8f
            val left = Offset(w * 0.17f, h * 0.5f)
            val right = Offset(w * 0.83f, h * 0.5f)
            // soft glow behind the phones
            for (c in listOf(left, right)) drawCircle(Brush.radialGradient(listOf(p.g1.copy(alpha = 0.28f), Color.Transparent), c, ph), radius = ph, center = c)
            // dotted track
            val dots = 14
            for (i in 0..dots) {
                val f = i / dots.toFloat()
                val x = left.x + (right.x - left.x) * f
                val y = h * 0.5f - sin(f * PI.toFloat()) * h * 0.18f
                drawCircle(p.g1.copy(alpha = 0.22f), radius = 4f, center = Offset(x, y))
            }
            // packets travelling from the right phone (sender) to the left one
            for (i in 0 until 4) {
                val f = 1f - ((k + i / 4f) % 1f)
                val x = left.x + (right.x - left.x) * f
                val y = h * 0.5f - sin(f * PI.toFloat()) * h * 0.18f
                val a = sin(f * PI.toFloat())
                drawCircle(p.g2.copy(alpha = 0.35f * a), radius = 17f, center = Offset(x, y))
                drawCircle(Color.White.copy(alpha = a), radius = 7f, center = Offset(x, y))
                drawCircle(p.g1.copy(alpha = a), radius = 5f, center = Offset(x, y))
            }
            // phones
            for ((c, on) in listOf(left to false, right to true)) {
                val tl = Offset(c.x - pw / 2, c.y - ph / 2)
                drawRoundRect(p.cardHigh, tl, Size(pw, ph), CornerRadius(14f))
                drawRoundRect(if (on) p.g1 else p.textDim, tl, Size(pw, ph), CornerRadius(14f), style = Stroke(4f))
                drawLine(p.textDim.copy(alpha = 0.7f), Offset(c.x - pw * 0.16f, tl.y + 12f), Offset(c.x + pw * 0.16f, tl.y + 12f), 4f, StrokeCap.Round)
                // little screen lines
                for (r in 0..2) drawLine((if (on) p.g1 else p.textDim).copy(alpha = 0.45f), Offset(c.x - pw * 0.3f, c.y - ph * 0.12f + r * 16f), Offset(c.x + pw * (0.3f - 0.12f * r), c.y - ph * 0.12f + r * 16f), 5f, StrokeCap.Round)
            }
        }
    }
}
