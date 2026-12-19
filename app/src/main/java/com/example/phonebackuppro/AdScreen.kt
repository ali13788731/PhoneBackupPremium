package com.example.phonebackuppro

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

private const val SIMPLE_PKG = "ir.mrpc.phonebackuppro"
private const val SIMPLE_URL = "https://cafebazaar.ir/app/$SIMPLE_PKG"

private val SHOTS = listOf(
    R.drawable.shot_home, R.drawable.shot_contacts, R.drawable.shot_calls, R.drawable.shot_sms,
    R.drawable.shot_progress, R.drawable.shot_result, R.drawable.shot_restore, R.drawable.shot_history,
    R.drawable.shot_themes, R.drawable.shot_privacy
)

private val SIMPLE_POINTS = listOf(
    "پشتیبان‌گیری و بازیابی مخاطبین، تماس‌ها و پیامک‌ها",
    "کوچک، سریع و ساده؛ مناسب کسی که فقط همین سه چیز را می‌خواهد",
    "رمزنگاری فایل پشتیبان و تاریخ شمسی",
    "تم روشن و تیره، فارسی و راست‌چین"
)

/** Advertises the separate "simple" app that is already on Cafe Bazaar (instead of a built-in simple mode). */
@Composable
fun SimpleAppAdScreen(onBack: () -> Unit) {
    val p = pal
    val ctx = LocalContext.current
    fun open() {
        val bazaar = Intent(Intent.ACTION_VIEW, Uri.parse("bazaar://details?id=$SIMPLE_PKG")).setPackage("com.farsitel.bazaar")
        val web = Intent(Intent.ACTION_VIEW, Uri.parse(SIMPLE_URL))
        runCatching { ctx.startActivity(bazaar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { runCatching { ctx.startActivity(web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
        TopBar("پشتیبان ساده", onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {
            Reveal(0) { Text("یک برنامه‌ی جدا و سبک‌تر", style = Ty.h2, color = p.text) }
            Spacer(Modifier.height(6.dp))
            Reveal(1) {
                Text(
                    "این برنامه همه‌چیز را پشتیبان می‌گیرد. اگر فقط مخاطبین، تماس‌ها و پیامک‌ها را می‌خواهید، «Phone Backup» ساده را از کافه‌بازار بگیرید.",
                    style = Ty.body, color = p.textDim
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Reveal(2) {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(SHOTS) { res ->
                    Image(
                        painterResource(res), null,
                        modifier = Modifier.height(420.dp).width(200.dp).clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.padding(horizontal = 20.dp)) {
            Reveal(3) {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        SIMPLE_POINTS.forEach { Text("• $it", style = Ty.body, color = p.text, modifier = Modifier.padding(vertical = 3.dp)) }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Reveal(4) { GradientButton("دریافت از کافه‌بازار", { open() }, Modifier.fillMaxWidth()) }
            Spacer(Modifier.height(20.dp))
        }
    }
}
