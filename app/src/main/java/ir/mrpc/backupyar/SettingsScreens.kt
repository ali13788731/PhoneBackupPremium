package ir.mrpc.backupyar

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
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
fun TopBar(title: String, onBack: () -> Unit, trailing: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BackButton(onBack)
        Spacer(Modifier.width(12.dp))
        Text(title, style = Ty.title, color = pal.text, modifier = Modifier.weight(1f))
        trailing()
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
    onAllFiles: () -> Unit = {}, onPlans: () -> Unit = {}, onPrivacy: () -> Unit = {}, onAbout: () -> Unit = {}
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
    val open = vm.settingsOpen
    // coming back: draw the groups at once (no entrance animation), otherwise the old scroll position is lost
    val returning = remember { vm.settingsSeen.also { vm.settingsSeen = true } }
    fun group(k: String) = open[k] == true
    fun toggle(k: String) { open[k] = !group(k) }
    var tick by remember { mutableStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { tick++ }
    val allFilesOn = run { tick.hashCode(); FileScanner.hasAllFiles() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopBar("تنظیمات", onBack) { TourHelp("settings", { settingsSteps() }) }
        androidx.compose.runtime.CompositionLocalProvider(LocalNoReveal provides returning) {
        Column(
            Modifier.weight(1f).verticalScroll(vm.settingsScroll).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsGroup(0, "ظاهر و حرکت", "حالت روشن/تیره، رنگ، انیمیشن و لرزش", Icons.Rounded.Palette, Color(0xFFEC4899), group("look"), { toggle("look") }) {
                Text("زبان / Language", style = Ty.bodyM, color = p.text)
                Spacer(Modifier.height(8.dp))
                // the two languages keep their places (فارسی right, English left) when the app's direction flips
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
                    Segmented(listOf("فارسی" to Icons.Rounded.Palette, "English" to Icons.Rounded.Palette), if (Lang.isFa) 0 else 1) { Lang.set(if (it == 0) "fa" else "en") }
                }
                Spacer(Modifier.height(14.dp))
                Text("حالت نمایش", style = Ty.bodyM, color = p.text)
                Spacer(Modifier.height(8.dp))
                Segmented(
                    listOf("خودکار" to Icons.Rounded.BrightnessMedium, "روشن" to Icons.Rounded.LightMode, "تیره" to Icons.Rounded.DarkMode),
                    s.themeMode, s::updateThemeMode
                )
                Spacer(Modifier.height(14.dp))
                Text("رنگ برنامه", style = Ty.bodyM, color = p.text)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Accents.forEachIndexed { i, a -> AccentDot(a, i == s.accent) { if (i == 0 || vm.plan.isPro) s.updateAccent(i) else onPlans() } }
                }
                Spacer(Modifier.height(6.dp))
                SwitchRow(Icons.Rounded.PlayArrow, "انیمیشن‌ها", "افکت‌های حرکتی و لوگوی ورود", s.animations, onChange = s::updateAnimations)
                SwitchRow(Icons.Rounded.Vibration, "لرزش لمسی", "یک ضربه‌ی ریز هنگام لمس دکمه‌ها", s.haptics, onChange = s::updateHaptics)
            }

            SettingsGroup(1, "فایل‌ها و جستجو", "پیش‌نمایش، مسیر فایل، پوشه‌های مخفی و فهرست‌سازی", Icons.Rounded.Folder, Color(0xFF14B8A6), group("files"), { toggle("files") }) {
                Text("کیفیت پیش‌نمایش تصاویر", style = Ty.bodyM, color = p.text)
                Text("«کم» روی گوشی‌های ضعیف سریع‌تر است؛ «زیاد» واضح‌تر.", style = Ty.small, color = p.textDim)
                Spacer(Modifier.height(8.dp))
                Segmented(listOf("کم" to Icons.Rounded.Image, "معمولی" to Icons.Rounded.Image, "زیاد" to Icons.Rounded.Image), s.thumbQuality) {
                    if (it < 2 || vm.plan.isPro) { s.updateThumbQuality(it); ThumbCache.cache.evictAll() } else onPlans()
                }
                Spacer(Modifier.height(4.dp))
                SwitchRow(Icons.Rounded.LocationOn, "نمایش مسیر فایل", "پوشه‌ی هر فایل زیر نامش؛ با لمس، آدرس کامل نمایش داده می‌شود", s.showPaths && vm.plan.isPro, locked = !vm.plan.isPro, onLocked = onPlans, onChange = s::updateShowPaths)
                SwitchRow(Icons.Rounded.Folder, "فایل‌های پوشه‌های مخفی", "فایل‌های داخل پوشه‌هایی که با نقطه شروع می‌شوند هم فهرست شوند", s.showHidden && vm.plan.isPro, locked = !vm.plan.isPro, onLocked = onPlans, onChange = s::updateShowHidden)
                SwitchRow(Icons.Rounded.Search, "فهرست‌سازی خودکار پس‌زمینه", "اگر دسترسی «همه‌ی فایل‌ها» داده شده باشد، اسناد و فایل‌ها بدون جستجوی دستی پیدا می‌شوند", s.autoIndex && vm.plan.isPro, locked = !vm.plan.isPro, onLocked = onPlans, onChange = s::updateAutoIndex)
                SwitchRow(Icons.Rounded.DoneAll, "انتخاب همه به‌صورت پیش‌فرض", "برای پلن پریمیوم", s.selectAllByDefault && vm.plan.isPro, locked = !vm.plan.isPro, onLocked = onPlans, onChange = s::updateSelectAllByDefault)
                Spacer(Modifier.height(6.dp))
                Text("فایل «بزرگ» از چند مگابایت به بالا حساب شود؟", style = Ty.smallM, color = p.text)
                val mbs = listOf(10 to "۱۰ مگابایت", 50 to "۵۰ مگابایت", 100 to "۱۰۰ مگابایت", 500 to "۵۰۰ مگابایت")
                ChipPairs(mbs.map { it.second to (s.largeFileMb == it.first) }) { s.updateLargeFileMb(mbs[it].first) }
                Spacer(Modifier.height(8.dp))
                SoftButton("پاک کردن حافظه‌ی پیش‌نمایش‌ها", { ThumbCache.cache.evictAll(); note = "حافظه‌ی پیش‌نمایش‌ها خالی شد." }, Modifier.fillMaxWidth(), compact = true)
            }

            SettingsGroup(2, "انتقال و بازیابی", "ارسال، خروجی، تکراری‌ها و صفحه‌ی روشن", Icons.Rounded.Share, Color(0xFF3B82F6), group("transfer"), { toggle("transfer") }) {
                SwitchRow(Icons.Rounded.Check, "رد کردن موارد تکراری", "هنگام بازیابی، موارد موجود دوباره اضافه نمی‌شوند", s.skipDuplicates, onChange = s::updateSkipDuplicates)
                SwitchRow(Icons.Rounded.PlayArrow, "روشن ماندن صفحه هنگام انتقال", "تا انتقال‌های طولانی وسط کار قطع نشوند", s.keepAwake, onChange = s::updateKeepAwake)
                SwitchRow(Icons.Rounded.Info, "پرسش هنگام خروج از انتخاب", "اگر مواردی انتخاب شده باشد، قبل از برگشتن می‌پرسد", s.confirmLeave, onChange = s::updateConfirmLeave)
                Spacer(Modifier.height(6.dp))
                Text("فرمت خروجی مخاطبین", style = Ty.bodyM, color = p.text)
                Text("JSON با همین برنامه بازیابی می‌شود؛ VCF را هر گوشی و برنامه‌ای می‌خواند.", style = Ty.small, color = p.textDim)
                Spacer(Modifier.height(8.dp))
                Segmented(listOf("JSON" to Icons.Rounded.Folder, "VCF" to Icons.Rounded.Share), if (s.contactsVcf) 1 else 0, { s.updateContactsVcf(it == 1) })
                Spacer(Modifier.height(10.dp))
                SoftButton("انتقال مستقیم به گوشی دیگر (QR)", onTransfer, Modifier.fillMaxWidth(), compact = true)
            }

            SettingsGroup(3, "امنیت و حریم خصوصی", "رمز پشتیبان و قفل برنامه", Icons.Rounded.Security, Color(0xFF22C55E), group("security"), { toggle("security") }) {
                Text("رمزنگاری پشتیبان (AES-256)", style = Ty.bodyM, color = p.text)
                Text(
                    if (vm.encOn) "روشن است: فایل پشتیبان، پشتیبان خودکار، تقویم و MMS با رمز شما قفل می‌شوند و بدون آن باز نمی‌شوند. عکس و فایل‌های داخل ZIP رمز نمی‌شوند."
                    else "خاموش است. پیامک و تماس‌ها اطلاعات حساس‌اند؛ پیشنهاد می‌کنیم رمز بگذارید. رمز بعد از ذخیره‌ی فایل قابل بازگرداندن نیست.",
                    style = Ty.small, color = if (vm.encOn) p.success else p.textDim
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton(if (vm.encOn) "تغییر رمز" else "تنظیم رمز", { if (vm.plan.isPro) showSetPw = true else onPlans() }, Modifier.weight(1f), icon = Icons.Rounded.Lock, compact = true)
                    if (vm.encOn) SoftButton("حذف رمز", { confirmRemovePw = true }, Modifier.weight(1f), compact = true)
                }
                if (vm.encOn) Text("پشتیبان مخاطبین در حالت رمزنگاری همیشه با فرمت خود برنامه ذخیره می‌شود (نه VCF).", style = Ty.small, color = p.textDim)
                SwitchRow(Icons.Rounded.Security, "قفل برنامه", "با قفل صفحه‌ی گوشی (الگو، پین، اثر انگشت). از دفعه‌ی بعد اعمال می‌شود و از نمایش در برنامه‌های اخیر جلوگیری می‌کند.", s.appLock && vm.plan.isPro, locked = !vm.plan.isPro, onLocked = onPlans) { on ->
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
                ChipPairs(counts.map { it.second to (s.keepBackups == it.first) }) { if (vm.plan.isPro) s.updateKeepBackups(counts[it].first) else onPlans() }
                Spacer(Modifier.height(6.dp))
                Text("حداکثر حجم کل", style = Ty.smallM, color = p.text)
                val sizes = listOf(0 to "نامحدود", 100 to "۱۰۰ مگابایت", 500 to "۵۰۰ مگابایت", 2000 to "۲ گیگابایت")
                ChipPairs(sizes.map { it.second to (s.keepMaxMb == it.first) }) { if (vm.plan.isPro) s.updateKeepMaxMb(sizes[it].first) else onPlans() }
                Spacer(Modifier.height(10.dp))
                Text("یادآوری پشتیبان‌گیری", style = Ty.bodyM, color = p.text)
                Text("اگر مدتی پشتیبان نگیرید، یک اعلان یادآوری می‌آید.", style = Ty.small, color = p.textDim)
                Spacer(Modifier.height(6.dp))
                val days = listOf(0 to "خاموش", 7 to "۷ روز", 14 to "۱۴ روز", 30 to "۳۰ روز")
                ChipPairs(days.map { it.second to (s.staleDays == it.first) }) { s.updateStaleDays(days[it].first) }
                SwitchRow(Icons.Rounded.Notifications, "یادآوری اشتراک", "هفته‌ای یک‌بار، اگر پریمیوم ندارید", s.reminders, onChange = s::updateReminders)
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
            TourScrollRoom("settings", vm.settingsScroll)
        }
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
    Box(Modifier.tourTarget("set_$index")) { Reveal(index) {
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
    } }
}

@Composable
private fun LinkRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    val p = pal
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onClick() }.padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.textDim, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = Ty.bodyM, color = p.text, modifier = Modifier.weight(1f))
        Icon(chevronForward(), null, tint = p.textDim, modifier = Modifier.size(22.dp))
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
private fun SwitchRow(icon: ImageVector, title: String, sub: String, checked: Boolean, locked: Boolean = false, onLocked: () -> Unit = {}, onChange: (Boolean) -> Unit) {
    val p = pal
    Row(Modifier.fillMaxWidth().clickable(enabled = locked) { onLocked() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.textDim, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.bodyM, color = p.text)
            Text(sub, style = Ty.small, color = p.textDim)
        }
        if (locked) Icon(Icons.Rounded.Lock, null, tint = p.g1, modifier = Modifier.size(20.dp).clip(CircleShape).clickable { onLocked() })
        else Switch(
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

internal fun settingsSteps() = listOf(
    TourStep("set_0", "ظاهر و حرکت", "زبان، حالت روشن یا تیره، رنگ برنامه، انیمیشن و لرزش را اینجا تنظیم کنید."),
    TourStep("set_1", "فایل‌ها و جستجو", "کیفیت پیش‌نمایش، نمایش مسیر فایل و پوشه‌های مخفی در این بخش است."),
    TourStep("set_2", "انتقال و بازیابی", "رفتار بازیابی، روشن ماندن صفحه و فرمت خروجی مخاطبین را انتخاب کنید."),
    TourStep("set_3", "امنیت و حریم خصوصی", "برای فایل پشتیبان رمز بگذارید و برنامه را قفل کنید."),
    TourStep("set_4", "نسخه‌ها و یادآوری", "تعداد نسخه‌های نگه‌داری‌شده و زمان یادآوری را مشخص کنید."),
    TourStep("set_5", "دسترسی‌ها و پایداری", "وضعیت مجوزها را ببینید و گزارش خطا بفرستید."),
    TourStep("set_6", "اشتراک و درباره", "اشتراک پریمیوم، تاریخچه‌ی خرید و اطلاعات برنامه اینجاست. موارد قفل‌دار با پریمیوم باز می‌شوند.")
)
