package com.example.phonebackuppro

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import java.util.Locale

/**
 * App language: Persian ("fa", right-to-left, Jalali dates, Persian digits) or English ("en").
 * The texts of the screens are written in Persian in the code; in English mode every [Text] goes through [tr], which looks
 * the sentence up in assets/en.tsv (numbers inside a sentence are matched as "#"). A sentence that is not in the file stays as it is.
 */
object Lang {
    private var prefs: SharedPreferences? = null
    private var dict: Map<String, String>? = null

    var code by mutableStateOf("fa"); private set
    /** true once the person picked a language in the first wizard page (or in the settings). */
    var chosen by mutableStateOf(false); private set
    val isFa get() = code == "fa"

    /** The phone's language when it is Persian or English, English for every other language. */
    fun deviceDefault(): String = if (Locale.getDefault().language == "fa") "fa" else "en"

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs = p
        chosen = p.getBoolean("langChosen", false)
        code = p.getString("lang", null) ?: deviceDefault()
        dict = load(ctx.applicationContext) // before the first screen, so nothing is drawn untranslated
    }

    fun set(c: String) {
        code = if (c == "fa") "fa" else "en"
        chosen = true
        prefs?.edit()?.putString("lang", code)?.putBoolean("langChosen", true)?.apply()
    }

    private class Pat(val re: Regex, val out: String, val weight: Int)
    private var pats: List<Pat> = emptyList()
    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val misses: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun load(ctx: Context): Map<String, String> {
        val m = HashMap<String, String>(2048)
        val ps = ArrayList<Pat>()
        runCatching {
            ctx.assets.open("en.tsv").bufferedReader(Charsets.UTF_8).useLines { ls ->
                for (l in ls) {
                    val i = l.indexOf('\t')
                    if (i <= 0) continue
                    // trailing line breaks are dropped: tr() splits multi-line texts and looks up each line without its break
                    val k = l.substring(0, i).replace("\\n", "\n").trimEnd('\n')
                    val v = l.substring(i + 1).replace("\\n", "\n").trimEnd('\n')
                    if (k.contains('#')) {
                        val parts = k.split('#')
                        val rx = parts.joinToString("(.+?)") { Regex.escape(it) }
                        ps.add(Pat(Regex("^$rx$", RegexOption.DOT_MATCHES_ALL), v, parts.sumOf { it.length }))
                    } else m[k] = v
                }
            }
        }
        pats = ps.sortedByDescending { it.weight }
        return m
    }

    internal fun lookup(s: String): String? {
        val d = dict ?: return null
        d[s]?.let { return it }
        cache[s]?.let { return it }
        // remember the misses too: trying every pattern again for each name / size on each redraw made English lists slow
        if (s in misses) return null
        for (p in pats) {
            val mt = p.re.matchEntire(s) ?: continue
            // a pattern that is almost only placeholders (like "# از #") must not swallow whole sentences: every part needs a number
            if (p.weight <= 4 && mt.groupValues.drop(1).any { g -> g.none { it.isDigit() } }) continue
            var i = 1
            val out = buildString { for (ch in p.out) if (ch == '#' && i <= mt.groupValues.size - 1) append(piece(mt.groupValues[i++])) else append(ch) }
            if (cache.size > 4000) cache.clear()
            cache[s] = out
            return out
        }
        if (misses.size > 8000) misses.clear()
        misses.add(s)
        return null
    }

    private fun piece(g: String): String =
        if (NUM.matchEntire(g) != null) g.toLatinDigits().replace('٬', ',').replace('٫', '.') else tr(g)
}

private val NUM = Regex("[0-9۰-۹]+(?:[٬,٫][0-9۰-۹]+)*")

/** Translates a screen text for the current language (Persian = unchanged). */
fun tr(s: String): String {
    if (Lang.code == "fa" || s.isEmpty()) return s
    Lang.lookup(s)?.let { return it }
    if (s.startsWith("• ") && '\n' !in s) return "• " + tr(s.substring(2))
    Regex("^(.*?)( ?)\\(([^()]+)\\)$").matchEntire(s)?.let { m ->
        val head = m.groupValues[1]
        return (if (head.isEmpty()) "" else tr(head)) + m.groupValues[2] + "(" + tr(m.groupValues[3]) + ")"
    }
    // joined texts ("۱. title", "a • b", lines): translate each part
    Regex("^([0-9۰-۹]+)\\. (.+)$").matchEntire(s)?.let { return "${it.groupValues[1].toLatinDigits()}. ${tr(it.groupValues[2])}" }
    for (sep in listOf("\n", " • ", " — ", "، ")) if (sep in s) return s.split(sep).joinToString(sep) { tr(it) }
    return s
}

/** Drop-in replacement of material3 Text: the text is translated when the app is in English. */
@Composable
fun Text(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null, fontWeight: FontWeight? = null, fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE, minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null, style: TextStyle = LocalTextStyle.current
) {
    val code = Lang.code
    val shown = remember(text, code) { tr(text) }
    androidx.compose.material3.Text(
        shown, modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign,
        lineHeight, overflow, softWrap, maxLines, minLines, onTextLayout, style
    )
}

@Composable
fun Text(
    text: AnnotatedString, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null, fontWeight: FontWeight? = null, fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE, minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null, style: TextStyle = LocalTextStyle.current
) {
    androidx.compose.material3.Text(
        text, modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign,
        lineHeight, overflow, softWrap, maxLines, minLines, emptyMap(), onTextLayout ?: {}, style
    )
}

/** The "go on" chevron of a row: points left in Persian (right-to-left) and right in English. */
@Composable
fun chevronForward(): androidx.compose.ui.graphics.vector.ImageVector =
    if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl)
        androidx.compose.material.icons.Icons.Rounded.ChevronLeft else androidx.compose.material.icons.Icons.Rounded.ChevronRight

private val PLACEHOLDERS = setOf("بدون نام", "ناشناس", "نامشخص")

/** For the person's own data (names, file names, message texts): shown as it is; only the app's "no name" words are translated. */
@Composable
fun UserText(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip, maxLines: Int = Int.MAX_VALUE, style: TextStyle = LocalTextStyle.current
) {
    androidx.compose.material3.Text(
        if (text in PLACEHOLDERS) tr(text) else text, modifier, color = color, textAlign = textAlign,
        overflow = overflow, maxLines = maxLines, style = style
    )
}
