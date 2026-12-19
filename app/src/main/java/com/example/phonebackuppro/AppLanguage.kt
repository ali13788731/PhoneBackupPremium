package com.example.phonebackuppro

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

enum class AppLanguage(val tag: String, val label: String) {
    PERSIAN("fa", "فارسی"), ENGLISH("en", "English");

    fun text(persian: String, english: String) = if (this == PERSIAN) persian else english
    fun number(value: Int) = if (this == PERSIAN) value.fa() else value.toString()
}

class LanguageSettings(context: Context) {
    private val preferences = context.getSharedPreferences("app_language", Context.MODE_PRIVATE)
    var language by mutableStateOf(
        AppLanguage.entries.firstOrNull { it.tag == preferences.getString("language", null) }
            ?: if (context.resources.configuration.locales[0].language == "fa") AppLanguage.PERSIAN else AppLanguage.ENGLISH
    )
        private set
    var confirmed by mutableStateOf(preferences.contains("language"))
        private set

    fun choose(value: AppLanguage) {
        preferences.edit().putString("language", value.tag).apply()
        language = value
        confirmed = true
    }
}

val LocalLanguage = staticCompositionLocalOf { AppLanguage.PERSIAN }
val LocalLanguageSettings = staticCompositionLocalOf<LanguageSettings?> { null }

@Composable
fun LanguagePicker(initial: AppLanguage, onConfirm: (AppLanguage) -> Unit, onCancel: (() -> Unit)? = null) {
    var selected by androidx.compose.runtime.saveable.rememberSaveable(initial) { mutableStateOf(initial) }
    val colors = pal
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(22.dp)).background(colors.g1.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Language, null, tint = colors.g1, modifier = Modifier.size(32.dp))
        }
        Text(selected.text("زبان برنامه", "App language"), style = Ty.title, color = colors.text)
        Text(selected.text("زبان دلخواهت را انتخاب کن. بعداً می‌توانی آن را در تنظیمات تغییر بدهی.",
            "Choose your language. You can change it in Settings at any time."), style = Ty.body, color = colors.textDim)
        AppLanguage.entries.forEach { option ->
            val active = option == selected
            val shape = RoundedCornerShape(20.dp)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(shape).background(if (active) colors.g1.copy(alpha = .13f) else colors.card)
                    .border(1.dp, if (active) colors.g1 else colors.stroke, shape)
                    .selectable(active, role = Role.RadioButton, onClick = { selected = option }).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(colors.g1.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                    Text(option.tag.uppercase(), style = Ty.smallM, color = colors.g1)
                }
                Text(option.label, Modifier.weight(1f), style = Ty.bodyM, color = colors.text)
                if (active) Text(selected.text("انتخاب‌شده", "Selected"), style = Ty.smallM, color = colors.g1)
            }
        }
        GradientButton(selected.text("ادامه", "Continue"), { onConfirm(selected) }, Modifier.fillMaxWidth())
        if (onCancel != null) SoftButton(selected.text("انصراف", "Cancel"), onCancel, Modifier.fillMaxWidth())
    }
}

@Composable
fun StepTrack(current: Int, total: Int, accent: Color, animate: Boolean) {
    val colors = pal
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(total) { position ->
            val fraction by animateFloatAsState(if (position <= current) 1f else 0f, tween(if (animate) 320 else 0), label = "step-fill")
            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(colors.stroke)) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Brush.horizontalGradient(listOf(accent.copy(alpha = .7f), accent))))
            }
        }
    }
}
