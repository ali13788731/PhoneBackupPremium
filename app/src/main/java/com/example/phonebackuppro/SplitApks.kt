package com.example.phonebackuppro

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Many apps are installed as several APK files (base + splits); the base alone does not install.
 * Such an app travels as ONE ".apks" file (a zip of all its parts), so sending and backup need nothing special.
 */
object SplitApks {
    /** Replaces every selected split app by its ".apks" bundle. Slow (copies the APKs): call off the main thread. */
    fun bundle(ctx: Context, items: List<PickItem>): List<PickItem> {
        val dir = File(ctx.cacheDir, "apks")
        dir.deleteRecursively()                       // bundles of the last run
        return items.map { item ->
            if (item.pkg.isEmpty()) return@map item
            val info = runCatching { ctx.packageManager.getApplicationInfo(item.pkg, 0) }.getOrNull() ?: return@map item
            val splits = info.splitSourceDirs
            if (splits == null || splits.isEmpty()) return@map item
            dir.mkdirs()
            val out = File(dir, "${item.pkg}.apks")
            try {
                ZipOutputStream(out.outputStream().buffered(256 * 1024)).use { zip ->
                    zip.setLevel(Deflater.NO_COMPRESSION)
                    (listOf(info.sourceDir) + splits).forEachIndexed { i, path ->
                        zip.putNextEntry(ZipEntry(if (i == 0) "base.apk" else "split_$i.apk"))
                        File(path).inputStream().use { it.copyTo(zip, 256 * 1024) }
                        zip.closeEntry()
                    }
                }
                item.copy(name = item.name.removeSuffix(".apk") + ".apks", size = out.length(), file = out)
            } catch (e: Exception) {                  // no free space: send what there is, as before
                out.delete(); item
            }
        }
    }

    /** Starts installing an .apk or .apks; Android asks the person to confirm. Returns an error text, or null. */
    fun install(ctx: Context, app: ReadyApp): String? {
        val pm = ctx.packageManager
        if (!pm.canRequestPackageInstalls()) {
            val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(i) }
            return "برای نصب برنامه‌ها ابتدا «اجازه‌ی نصب برنامه‌ها» را برای Phone Backup روشن کنید و دوباره امتحان کنید."
        }
        val installer = pm.packageInstaller
        var id = -1
        return try {
            id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
            installer.openSession(id).use { session ->
                ctx.contentResolver.openInputStream(Uri.parse(app.uri))!!.use { input ->
                    var parts = 0
                    fun write(src: java.io.InputStream) {
                        session.openWrite("part${parts++}.apk", 0, -1).use { out -> src.copyTo(out, 256 * 1024); session.fsync(out) }
                    }
                    if (app.split) {
                        val zip = ZipInputStream(input.buffered(256 * 1024))
                        while (true) { val e = zip.nextEntry ?: break; if (e.name.endsWith(".apk")) write(zip) }
                    } else write(input)
                    check(parts > 0)
                }
                val done = PendingIntent.getBroadcast(
                    ctx, id, Intent(ctx, InstallResultReceiver::class.java).setAction(ApkInstaller.ACTION).putExtra("label", app.label),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(done.intentSender)
            }
            null
        } catch (e: Exception) {
            if (id >= 0) runCatching { installer.abandonSession(id) }
            "نصب شروع نشد: ${e.message ?: "خطای نامشخص"}"
        }
    }
}

class ReadyApp(val label: String, val uri: String, val split: Boolean)

/** Apps that arrived (from the other phone or from a backup) and can be installed. Remembered until cleared. */
object ReadyApps {
    val list = mutableStateListOf<ReadyApp>()
    var hidden by mutableStateOf(false)
    private var appCtx: Context? = null

    private fun prefs() = appCtx?.getSharedPreferences("readyApps", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        if (appCtx != null) return
        appCtx = ctx.applicationContext
        runCatching {
            val a = JSONArray(prefs()?.getString("list", "[]"))
            for (i in 0 until a.length()) a.getJSONObject(i).let { list.add(ReadyApp(it.getString("l"), it.getString("u"), it.getBoolean("s"))) }
        }
    }

    fun add(ctx: Context, apps: List<ReadyApp>) {
        if (apps.isEmpty()) return
        load(ctx)
        apps.forEach { new -> list.removeAll { it.uri == new.uri }; list.add(new) }
        hidden = false
        save()
    }

    fun installed(label: String) { list.removeAll { it.label == label }; save() }
    fun clear() { list.clear(); save() }

    private fun save() {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("l", it.label).put("u", it.uri).put("s", it.split)) }
        prefs()?.edit()?.putString("list", a.toString())?.apply()
    }
}

@Composable
fun ReadyAppsDialog() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { ReadyApps.load(ctx) }
    if (ReadyApps.list.isEmpty() || ReadyApps.hidden || JobRunner.busy != null || P2P.phase == P2P.Phase.TRANSFERRING) return
    val p = pal
    AppDialog(onDismiss = { ReadyApps.hidden = true }) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("برنامه‌های آماده‌ی نصب", style = Ty.h2, color = p.text)
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadyApps.list.toList().forEach { app ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserText(app.label, style = Ty.bodyM, color = p.text, maxLines = 1, modifier = Modifier.weight(1f))
                        SoftButton("نصب", { SplitApks.install(ctx, app)?.let { JobRunner.result = it } }, compact = true)
                    }
                }
            }
            SoftButton("بعداً", { ReadyApps.hidden = true }, Modifier.fillMaxWidth())
            SoftButton("پاک کردن فهرست", { ReadyApps.clear() }, Modifier.fillMaxWidth())
        }
    }
}
