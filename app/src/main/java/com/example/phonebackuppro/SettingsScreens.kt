package com.example.phonebackuppro

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronLeft

/** Screen header: the shared back button at the start (right) and the title next to it. */
@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BackButton(onBack)
        Spacer(Modifier.width(12.dp))
        Text(title, style = Ty.title, color = pal.text, modifier = Modifier.weight(1f))
        GuideButton()
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(text, style = Ty.smallM, color = pal.textDim, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
}

// ---------------------------------------------------------------------------------------------
//  Settings
// ---------------------------------------------------------------------------------------------

@Composable
fun SettingsScreen(
    vm: MainViewModel, onBack: () -> Unit, onOemGuide: () -> Unit = {}, onTransfer: () -> Unit = {}, onSimpleApp: () -> Unit = {},
    onAllFiles: () -> Unit = {}, onPlans: () -> Unit = {}, onPrivacy: () -> Unit = {}, onAbout: () -> Unit = {}, onPermissionWizard: (() -> Unit)? = null
) {
    val p = pal
    val s = vm.settings
    val ctx = LocalContext.current
    var showSetPw by remember { mutableStateOf(false) }
    var confirmRemovePw by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    if (showSetPw) SetPasswordDialog(
        onSave = { vm.setBackupPassword(it); showSetPw = false; note = "رمز ذخیره شد. از این پس پشتیبان‌های جدید رمزنگاری می‌شوند. پشتیبان‌های قدیمی همان‌طور که بودند می‌مانند." },
        onCancel = { showSetPw = false }
    )
    if (confirmRemovePw) AppDialog({ confirmRemovePw = false }) {
        Column(Modifier.padding(22.dp)) {
            Text("حذف رمز پشتیبان؟", style = Ty.bodyM, color = p.text)
            Text(
                "پشتیبان‌های بعدی بدون رمز ذخیره می‌شوند. پشتیبان‌های رمزنگاری‌شده‌ی قبلی همچنان رمزشان را می‌خواهند؛ آن رمز را نگه دارید.",
                style = Ty.small, color = p.warn
            )
            Spacer(Modifier.height(14.dp))
            GradientButton("حذف رمز", { vm.clearBackupPassword(); confirmRemovePw = false }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            SoftButton("انصراف", { confirmRemovePw = false }, Modifier.fillMaxWidth())
        }
    }
    note?.let { MessageDialog(it) { note = null } }
    val open = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>().apply { put("look", true) } }
    fun group(k: String) = open[k] == true
    fun toggle(k: String) { open[k] = !group(k) }
    var tick by remember { mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { tick++ }
    val allFilesOn = run { tick.hashCode(); FileScanner.hasAllFiles() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        val language = LocalLanguage.current
        val languageSettings = LocalLanguageSettings.current
        var showLanguage by remember { mutableStateOf(false) }
        TopBar(language.text("تنظیمات", "Settings"), onBack)
        if (showLanguage && languageSettings != null) AppDialog({ showLanguage = false }) {
            LanguagePicker(language, { languageSettings.choose(it); showLanguage = false }, { showLanguage = false })
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (languageSettings != null) LinkRow(Icons.Rounded.Translate, language.text("زبان برنامه", "App language") + " · " + language.label) { showLanguage = true }
            if (onPermissionWizard != null) LinkRow(Icons.Rounded.Lock, language.text("راهنمای مجوزها", "Permission setup"), onPermissionWizard)
            SettingsGroup(0, language.text("ظاهر و حرکت", "Appearance & motion"), language.text("حالت روشن/تیره، رنگ، انیمیشن و لرزش", "Theme, color, animations and haptics"), Icons.Rounded.Palette, Color(0xFFEC4899), group("look"), { toggle("look") }) {
                Text(language.text("حالت نمایش", "Display mode"), style = Ty.bodyM, color = p.text)
                Spacer(Modifier.height(8.dp))
                Segmented(
                    listOf(language.text("خودکار", "System") to Icons.Rounded.BrightnessMedium, language.text("روشن", "Light") to Icons.Rounded.LightMode, language.text("تیره", "Dark") to Icons.Rounded.DarkMode),
                    s.themeMode, s::updateThemeMode
                )
                Spacer(Modifier.height(14.dp))
                Text(language.text("رنگ برنامه", "Accent color"), style = Ty.bodyM, color = p.text)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Accents.forEachIndexed { i, a -> AccentDot(a, i == s.accent) { s.updateAccent(i) } }
                }
                Spacer(Modifier.height(6.dp))
                SwitchRow(Icons.Rounded.PlayArrow, language.text("انیمیشن‌ها", "Animations"), language.text("افکت‌های حرکتی و لوگوی ورود", "Motion effects and animated launch"), s.animations, s::updateAnimations)
                SwitchRow(Icons.Rounded.Vibration, language.text("لرزش لمسی", "Haptics"), language.text("لرزش کوتاه هنگام لمس دکمه‌ها", "Brief vibration on button presses"), s.haptics, s::updateHaptics)
            }

            SettingsGroup(1, language.text("فایل‌ها و جستجو", "Files & search"), language.text("پیش‌نمایش، مسیر فایل، پوشه‌های مخفی و فهرست‌سازی", "Previews, paths, hidden folders and indexing"), Icons.Rounded.Folder, Color(0xFF14B8A6), group("files"), { toggle("files") }) {
                Text(language.text("کیفیت پیش‌نمایش تصاویر", "Thumbnail quality"), style = Ty.bodyM, color = p.text)
                Text(language.text("«کم» روی گوشی‌های ضعیف سریع‌تر است؛ «زیاد» واضح‌تر.", "Low is faster on slower phones; High shows more detail."), style = Ty.small, color = p.textDim)
                Spacer(Modifier.height(8.dp))
                Segmented(listOf(language.text("کم", "Low") to Icons.Rounded.Image, language.text("معمولی", "Medium") to Icons.Rounded.Image, language.text("زیاد", "High") to Icons.Rounded.Image), s.thumbQuality) {
                    s.updateThumbQuality(it); ThumbCache.cache.evictAll()
                }
                Spacer(Modifier.height(4.dp))
                SwitchRow(Icons.Rounded.LocationOn, language.text("نمایش مسیر فایل", "Show file paths"), language.text("برای دیدن مسیر کامل، نام پوشه را لمس کنید.", "Tap a folder label to reveal its full path."), s.showPaths, s::updateShowPaths)
                SwitchRow(Icons.Rounded.Folder, language.text("فایل‌های پوشه‌های مخفی", "Include hidden folders"), language.text("پوشه‌هایی که با نقطه شروع می‌شوند هم نمایش داده شوند.", "Include files in folders whose names start with a dot."), s.showHidden, s::updateShowHidden)
                SwitchRow(Icons.Rounded.Search, language.text("فهرست‌سازی خودکار پس‌زمینه", "Background indexing"), language.text("با دسترسی همهٔ فایل‌ها، فایل‌ها بدون جستجوی دستی پیدا می‌شوند.", "Find files automatically when all files access is granted."), s.autoIndex, s::updateAutoIndex)
                SwitchRow(Icons.Rounded.DoneAll, language.text("انتخاب همه به‌صورت پیش‌فرض", "Select all by default"), language.text("برای پلن پریمیوم", "Premium plans only"), s.selectAllByDefault, s::updateSelectAllByDefault)
                Spacer(Modifier.height(6.dp))
                Text(language.text("اندازهٔ فایل بزرگ", "Large file threshold"), style = Ty.smallM, color = p.text)
                val mbs = listOf(10, 50, 100, 500).map { it to language.text("${it.fa()} مگابایت", "$it MB") }
                ChipPairs(mbs.map { it.second to (s.largeFileMb == it.first) }) { s.updateLargeFileMb(mbs[it].first) }
                Spacer(Modifier.height(8.dp))
                SoftButton(language.text("پاک کردن حافظهٔ پیش‌نمایش‌ها", "Clear thumbnail cache"), { ThumbCache.cache.evictAll(); note = language.text("حافظهٔ پیش‌نمایش‌ها خالی شد.", "Thumbnail cache cleared.") }, Modifier.fillMaxWidth(), compact = true)
            }

            SettingsGroup(2, language.text("انتقال و بازیابی", "Transfer & restore"), language.text("ارسال، خروجی، تکراری‌ها و صفحهٔ روشن", "Export, duplicates and screen timeout"), Icons.Rounded.Share, Color(0xFF3B82F6), group("transfer"), { toggle("transfer") }) {
                SwitchRow(Icons.Rounded.Check, language.text("رد کردن موارد تکراری", "Skip duplicates"), language.text("هنگام بازیابی، موارد موجود دوباره اضافه نمی‌شوند.", "Do not add existing entries again during restore."), s.skipDuplicates, s::updateSkipDuplicates)
                SwitchRow(Icons.Rounded.PlayArrow, language.text("روشن ماندن صفحه هنگام انتقال", "Keep screen awake"), language.text("هنگام انتقال صفحه خاموش نشود.", "Keep the display on during transfers."), s.keepAwake, s::updateKeepAwake)
                SwitchRow(Icons.Rounded.Info, language.text("پرسش هنگام خروج از انتخاب", "Confirm before leaving the picker"), language.text("وقتی فایلی انتخاب شده، پیش از برگشت تأیید بخواه.", "Ask before going back with files selected."), s.confirmLeave, s::updateConfirmLeave)
                Spacer(Modifier.height(6.dp))
                Text(language.text("فرمت خروجی مخاطبین", "Contact export format"), style = Ty.bodyM, color = p.text)
                Text(language.text("JSON با همین برنامه بازیابی می‌شود؛ VCF در برنامه‌های دیگر هم قابل استفاده است.", "Use this app to restore JSON, or export VCF for other contact apps."), style = Ty.small, color = p.textDim)
                Spacer(Modifier.height(8.dp))
                Segmented(listOf("JSON" to Icons.Rounded.Folder, "VCF" to Icons.Rounded.Share), if (s.contactsVcf) 1 else 0, { s.updateContactsVcf(it == 1) })
                Spacer(Modifier.height(10.dp))
                SoftButton(language.text("انتقال به گوشی دیگر", "Phone-to-phone transfer"), onTransfer, Modifier.fillMaxWidth(), compact = true)
            }

            SettingsGroup(3, "امنیت و حریم خصوصی", "رمز پشتیبان و قفل برنامه", Icons.Rounded.Security, Color(0xFF22C55E), group("security"), { toggle("security") }) {
                Text("رمزنگاری پشتیبان (AES-256)", style = Ty.bodyM, color = p.text)
                Text(
                    if (vm.encOn) "روشن است: فایل پشتیبان، پشتیبان خودکار، تقویم و MMS با رمز شما قفل می‌شوند و بدون آن باز نمی‌شوند."
                    else "خاموش است. پیامک و تماس‌ها اطلاعات حساس‌اند؛ پیشنهاد می‌کنیم رمز بگذارید. رمز بعد از ذخیره‌ی فایل قابل بازگرداندن نیست.",
                    style = Ty.small, color = if (vm.encOn) p.success else p.textDim
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton(if (vm.encOn) "تغییر رمز" else "تنظیم رمز", { showSetPw = true }, Modifier.weight(1f), icon = Icons.Rounded.Lock, compact = true)
                    if (vm.encOn) SoftButton("حذف رمز", { confirmRemovePw = true }, Modifier.weight(1f), compact = true)
                }
                if (vm.encOn) Text("پشتیبان مخاطبین در حالت رمزنگاری همیشه با فرمت خود برنامه ذخیره می‌شود (نه VCF).", style = Ty.small, color = p.textDim)
                SwitchRow(Icons.Rounded.Security, "قفل برنامه", "با قفل صفحه‌ی گوشی (الگو، پین، اثر انگشت). از دفعه‌ی بعد اعمال می‌شود و از نمایش در برنامه‌های اخیر جلوگیری می‌کند.", s.appLock) { on ->
                    val kg = ctx.getSystemService(android.app.KeyguardManager::class.java)
                    if (on && kg?.isDeviceSecure != true) note = "ابتدا در تنظیمات گوشی یک قفل صفحه (الگو، پین یا رمز) بگذارید."
                    else s.updateAppLock(on)
                }
            }

            SettingsGroup(4, "نسخه‌ها و یادآوری", "چند نسخه نگه داشته شود و کی یادآوری شود", Icons.Rounded.Notifications, Color(0xFFF59E0B), group("keep"), { toggle("keep") }) {
                Text("پشتیبان‌های ذخیره‌شده در Downloads", style = Ty.bodyM, color = p.text)
                Text("نسخه‌های قدیمی‌تر خودکار پاک می‌شوند؛ تازه‌ترین نسخه هیچ‌وقت پاک نمی‌شود. (پشتیبان خودکار هم از همین تعداد پیروی می‌کند؛ پیش‌فرضش ۷ است.)", style = Ty.small, color = p.textDim)
                Spacer(Modifier.height(8.dp))
                Text("تعداد نسخه‌ی هر نوع", style = Ty.smallM, color = p.text)
                val counts = listOf(0 to "همه", 3 to "۳ نسخه", 5 to "۵ نسخه", 10 to "۱۰ نسخه")
                ChipPairs(counts.map { it.second to (s.keepBackups == it.first) }) { s.updateKeepBackups(counts[it].first) }
                Spacer(Modifier.height(6.dp))
                Text("حداکثر حجم کل", style = Ty.smallM, color = p.text)
                val sizes = listOf(0 to "نامحدود", 100 to "۱۰۰ مگابایت", 500 to "۵۰۰ مگابایت", 2000 to "۲ گیگابایت")
                ChipPairs(sizes.map { it.second to (s.keepMaxMb == it.first) }) { s.updateKeepMaxMb(sizes[it].first) }
                Spacer(Modifier.height(10.dp))
                Text("یادآوری پشتیبان‌گیری", style = Ty.bodyM, color = p.text)
                Text("اگر مدتی پشتیبان نگیرید، یک اعلان یادآوری می‌آید.", style = Ty.small, color = p.textDim)
                Spacer(Modifier.height(6.dp))
                val days = listOf(0 to "خاموش", 7 to "۷ روز", 14 to "۱۴ روز", 30 to "۳۰ روز")
                ChipPairs(days.map { it.second to (s.staleDays == it.first) }) { s.updateStaleDays(days[it].first) }
                SwitchRow(Icons.Rounded.Notifications, "یادآوری اشتراک", "هر چند ساعت یک‌بار، اگر پریمیوم ندارید و جزئیاتش را می‌بینید", s.reminders, s::updateReminders)
            }

            SettingsGroup(5, "دسترسی‌ها و پایداری", "وضعیت مجوزها، پشتیبان خودکار و گزارش خطا", Icons.Rounded.Lock, Color(0xFF8B5CF6), group("perm"), { toggle("perm") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("دسترسی به همه‌ی فایل‌ها", style = Ty.bodyM, color = p.text)
                        Text(if (allFilesOn) "فعال است؛ جستجوی عمیق و فهرست‌سازی کار می‌کند." else "غیرفعال است؛ برای جستجوی عمیق لازم است.", style = Ty.small, color = if (allFilesOn) p.success else p.warn)
                    }
                    if (!allFilesOn) SoftButton("فعال‌سازی", onAllFiles, compact = true)
                }
                Spacer(Modifier.height(8.dp))
                SoftButton("مدیریت همه‌ی دسترسی‌ها در تنظیمات اندروید", {
                    runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null))) }
                }, Modifier.fillMaxWidth(), compact = true)
                Spacer(Modifier.height(6.dp))
                SoftButton("راهنمای پایداری پشتیبان خودکار (شیائومی، سامسونگ، آنر و…)", onOemGuide, Modifier.fillMaxWidth(), compact = true)
                Spacer(Modifier.height(6.dp))
                SoftButton("ارسال گزارش خطا", { if (!CrashLog.share(ctx)) note = "گزارش خطایی ثبت نشده است." }, Modifier.fillMaxWidth(), compact = true)
                Text("گزارش فقط روی همین گوشی نگه‌داری می‌شود و خودکار به جایی نمی‌رود؛ شما تصمیم می‌گیرید برای چه کسی بفرستید.", style = Ty.small, color = p.textDim)
            }

            SettingsGroup(6, "اشتراک و درباره", "پلن‌ها، حریم خصوصی و برنامه‌ی ساده", Icons.Rounded.Star, Color(0xFFEAB308), group("about"), { toggle("about") }) {
                LinkRow(Icons.Rounded.Star, "اشتراک و تاریخچه‌ی خرید", onPlans)
                LinkRow(Icons.Rounded.Security, "حریم خصوصی و توضیح دسترسی‌ها", onPrivacy)
                LinkRow(Icons.Rounded.Backup, "پشتیبان ساده (برنامه‌ی جدا)", onSimpleApp)
                LinkRow(Icons.Rounded.Info, "درباره‌ی برنامه", onAbout)
            }

            Spacer(Modifier.height(navBottom() + 28.dp))
        }
    }
}

/** One foldable settings category: icon + title + short summary; the settings open with an animation. */
@Composable
private fun SettingsGroup(
    index: Int, title: String, sub: String, icon: ImageVector, color: Color, open: Boolean, onToggle: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val p = pal
    val rot by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, androidx.compose.animation.core.tween(260), label = "sgRot")
    Reveal(index) {
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                Row(Modifier.fillMaxWidth().clickable { onToggle() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlowIcon(icon, color, color.copy(alpha = 0.65f), 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = Ty.bodyM, color = p.text)
                        Text(sub, style = Ty.small, color = p.textDim)
                    }
                    Icon(Icons.Rounded.ExpandMore, null, tint = color, modifier = Modifier.size(26.dp).rotate(rot))
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = open,
                    enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(300)) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260)),
                    exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(240)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))
                ) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(p.stroke))
                        Spacer(Modifier.height(10.dp))
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    val p = pal
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onClick() }.padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.textDim, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronLeft, null, tint = p.textDim, modifier = Modifier.size(22.dp))
    }
}

/** Chips in rows of two (long Persian labels never overflow). */
@Composable
private fun ChipPairs(items: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
    var base = 0
    items.chunked(2).forEach { row ->
        val start = base
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEachIndexed { i, (t, on) -> SelectChip(t, on) { onPick(start + i) } }
        }
        base += row.size
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = pal
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.textDim, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.bodyM, color = p.text)
            Text(sub, style = Ty.small, color = p.textDim)
        }
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = p.g1, checkedThumbColor = Color.White)
        )
    }
}

@Composable
private fun Segmented(items: List<Pair<String, ImageVector>>, selected: Int, onSelect: (Int) -> Unit) {
    val p = pal
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.cardHigh).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEachIndexed { i, (label, icon) ->
            val on = i == selected
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) p.g1 else Color.Transparent)
                    .bounceClick { onSelect(i) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, null, tint = if (on) Color.White else p.textDim, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = Ty.smallM, color = if (on) Color.White else p.text)
            }
        }
    }
}

@Composable
private fun AccentDot(a: Accent, selected: Boolean, onClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) 3.dp else 0.dp, spring(0.6f, 400f), label = "ring")
    Box(
        Modifier
            .size(44.dp)
            .border(ring, if (selected) pal.text else Color.Transparent, CircleShape)
            .padding(ring + 2.dp)
            .clip(CircleShape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(a.c1, a.c2)))
            .bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
}
