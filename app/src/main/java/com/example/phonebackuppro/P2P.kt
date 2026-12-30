package com.example.phonebackuppro

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Intent
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.compose.runtime.mutableStateListOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Job

/**
 * Phone-to-phone transfer of files, apps and data (contacts / calls / SMS) without internet — the same idea as SHAREit:
 *
 *  1. The RECEIVER (exactly like SHAREit) prepares everything itself: it opens a private Wi-Fi Direct group (or, if the phone
 *     can't, a local-only hotspot; if that fails too the two phones may simply share a Wi-Fi) and shows a QR code with the
 *     network name, password, address, port and a one-time code.
 *  2. The SENDER opens its camera, scans that QR code, joins the network with the Android Wi-Fi dialog and connects a TCP socket.
 *  3. Everything is sent in AES-256-GCM frames keyed from the one-time code (PBKDF2), so neither a wrong code nor somebody
 *     else on the network can read or change the data. Nothing goes through the internet.
 *
 * SHAREit's own protocol is proprietary and not documented; this is the public Android equivalent (Wi-Fi Direct / hotspot +
 * QR + TCP), described in the in-app privacy page.
 */
object P2P {
    enum class Phase { IDLE, PREPARING, WAITING, CONNECTING, TRANSFERRING, DONE, FAILED }
    enum class Role { NONE, SEND, RECEIVE }

    /** One file of the running transfer: a card with its own progress bar on both phones. */
    class FileRow(val name: String, val size: Long, val cat: PCat) {
        var done by mutableLongStateOf(0L)
        var state by mutableIntStateOf(0)      // 0 waiting, 1 moving, 2 finished, 3 skipped
        @Volatile var raw: Long = 0L
    }

    /** What the QR code (shown by the RECEIVER) carries. */
    class Wire(val ssid: String?, val pass: String?, val hosts: List<String>, val port: Int, val code: String, val name: String = "") {
        fun link(): String =
            "pbp://t?s=${Uri.encode(ssid.orEmpty())}&k=${Uri.encode(pass.orEmpty())}&h=${hosts.joinToString(",")}&p=$port&c=$code&n=${Uri.encode(name)}"

        companion object {
            fun parse(text: String?): Wire? {
                if (text.isNullOrBlank()) return null
                val u = try { Uri.parse(text.trim()) } catch (_: Exception) { return null }
                if (u.scheme != "pbp" || u.host != "t") return null
                val port = u.getQueryParameter("p")?.toLatinDigits()?.toIntOrNull() ?: return null
                val code = clean(u.getQueryParameter("c") ?: return null)
                val hosts = (u.getQueryParameter("h") ?: "").split(",").map { it.trim().toLatinDigits().replace('٫', '.') }.filter { it.isNotEmpty() }
                if (code.length != 8 || port !in 1..65535 || hosts.isEmpty()) return null
                return Wire(
                    u.getQueryParameter("s")?.ifEmpty { null }, u.getQueryParameter("k")?.ifEmpty { null },
                    hosts, port, code, u.getQueryParameter("n").orEmpty()
                )
            }
        }
    }

    private val MAGIC = "PBP2".toByteArray(Charsets.US_ASCII)
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val CHUNK = 60 * 1024
    private const val WAIT_MS = 10 * 60_000L
    private const val NOTIF_ID = 103
    private const val NOTIF_CH = "transfer"

    var phase by mutableStateOf(Phase.IDLE); private set
    var role by mutableStateOf(Role.NONE); private set
    var message by mutableStateOf(""); private set
    var link by mutableStateOf<String?>(null); private set
    var ssidShown by mutableStateOf(""); private set
    var codeShown by mutableStateOf(""); private set
    var hostAddr by mutableStateOf(""); private set
    var peerConnected by mutableStateOf(false); private set
    var peerName by mutableStateOf(""); private set
    var myName by mutableStateOf(""); private set
    var totalBytes by mutableLongStateOf(0L); private set
    var doneBytes by mutableLongStateOf(0L); private set
    var totalFiles by mutableIntStateOf(0); private set
    var doneFiles by mutableIntStateOf(0); private set
    var current by mutableStateOf(""); private set
    var speed by mutableLongStateOf(0L); private set
    var etaSec by mutableIntStateOf(-1); private set
    var elapsedSec by mutableIntStateOf(0); private set
    var receivedData by mutableStateOf<ParsedBackup?>(null)
    var savedNote by mutableStateOf(""); private set
    var failedFiles by mutableIntStateOf(0); private set
    val files = mutableStateListOf<FileRow>()

    val busy: Boolean get() = phase == Phase.PREPARING || phase == Phase.WAITING || phase == Phase.CONNECTING || phase == Phase.TRANSFERRING
    val progress: Float get() = if (totalBytes <= 0L) 0f else (doneBytes.toFloat() / totalBytes).coerceIn(0f, 1f)

    @Volatile private var stop = false
    @Volatile private var session = 0
    private var server: ServerSocket? = null
    private var conn: Conn? = null
    private var btServer: BluetoothServerSocket? = null
    private var job: Job? = null
    private var appCtx: Context? = null
    private var sendItems: List<PickItem> = emptyList()
    private var sendData: ByteArray? = null

    /** One open connection to the other phone, whatever carries it (Wi-Fi / hotspot socket or Bluetooth RFCOMM). */
    class Conn(val input: InputStream, val output: OutputStream, val closer: () -> Unit, val prepare: () -> Unit = {})
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())

    private fun clean(s: String) = s.toLatinDigits().uppercase().filter { it in ALPHABET }
    private fun newCode(): String {
        val r = SecureRandom()
        return (1..8).map { ALPHABET[r.nextInt(ALPHABET.length)] }.joinToString("")
    }

    fun deviceName(ctx: Context): String {
        val n = try { android.provider.Settings.Global.getString(ctx.contentResolver, "device_name") } catch (_: Exception) { null }
        return (n?.takeIf { it.isNotBlank() } ?: Build.MODEL ?: "Android").take(24)
    }

    private fun reset() {
        session++
        phase = Phase.IDLE; role = Role.NONE; message = ""; link = null; ssidShown = ""; codeShown = ""; hostAddr = ""
        peerConnected = false; peerName = ""
        totalBytes = 0L; doneBytes = 0L; totalFiles = 0; doneFiles = 0; current = ""; speed = 0L; etaSec = -1; elapsedSec = 0
        receivedData = null; savedNote = ""; failedFiles = 0; stop = false
        files.clear(); live = 0L; lastPub = 0L
    }

    fun dismiss() {
        if (busy) return
        reset()
        appCtx?.let { runCatching { NotificationManagerCompat.from(it).cancel(NOTIF_ID) } }
    }

    /** The files (and optional contacts/calls/SMS blob) the SENDER will push as soon as it has scanned a receiver. */
    fun prepareSend(items: List<PickItem>, data: ByteArray?) { sendItems = items; sendData = data }

    // ------------------------------------------------------------------------------------ live numbers

    @Volatile private var live = 0L
    private var lastPub = 0L
    private var speedT0 = 0L
    private var speedB0 = 0L
    private var startedAt = 0L
    private var lastNotify = 0L

    private fun startClock() {
        live = 0L; lastPub = 0L
        speedT0 = System.currentTimeMillis(); speedB0 = 0L; startedAt = speedT0
        speed = 0L; etaSec = -1
    }

    /** Publishes the counters to the screen at most ~8 times a second, so a fast transfer never makes the UI heavy. */
    private fun pub(row: FileRow?, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastPub < 120) return
        lastPub = now
        doneBytes = live
        if (row != null) row.done = row.raw
        val dt = now - speedT0
        if (dt >= 700) {
            val inst = (live - speedB0) * 1000 / dt
            speed = if (speed == 0L) inst else (speed * 6 + inst * 4) / 10
            speedT0 = now; speedB0 = live
            etaSec = if (speed > 0) ((totalBytes - live) / speed).toInt().coerceAtLeast(0) else -1
        }
        notifyProgress(false)
    }

    private fun finish(ok: Boolean) {
        elapsedSec = ((System.currentTimeMillis() - startedAt) / 1000).toInt().coerceAtLeast(0)
        doneBytes = if (ok) totalBytes.coerceAtLeast(doneBytes) else doneBytes
        notifyFinished(ok)
    }

    // ------------------------------------------------------------------------------------ notification

    private fun postNotif(ctx: Context, fill: (NotificationCompat.Builder) -> Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        try {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(NOTIF_CH, tr("انتقال فایل"), NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(
                ctx, 2, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val b = NotificationCompat.Builder(ctx, NOTIF_CH).setSmallIcon(R.drawable.ic_stat).setOnlyAlertOnce(true).setContentIntent(open)
            fill(b)
            NotificationManagerCompat.from(ctx).notify(NOTIF_ID, b.build())
        } catch (_: Exception) { }
    }

    private fun notifyProgress(force: Boolean) {
        val ctx = appCtx ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastNotify < 1000) return
        lastNotify = now
        val sending = role == Role.SEND
        postNotif(ctx) { b ->
            b.setContentTitle(tr(if (sending) "در حال ارسال…" else "در حال دریافت…"))
                .setContentText(formatSize(doneBytes) + tr(" از ") + formatSize(totalBytes) + (if (etaSec >= 0) " • " + etaSec.fa() + tr(" ثانیه مانده") else ""))
                .setProgress(100, (progress * 100).toInt(), false)
                .setOngoing(true)
        }
    }

    private fun notifyFinished(ok: Boolean) {
        val ctx = appCtx ?: return
        val sending = role == Role.SEND
        postNotif(ctx) { b ->
            b.setContentTitle(tr(if (ok) (if (sending) "ارسال کامل شد ✓" else "دریافت کامل شد ✓") else "انتقال ناموفق بود"))
                .setContentText(if (ok) totalFiles.fa() + tr(" مورد • ") + formatSize(totalBytes) else tr("دوباره تلاش کنید."))
                .setProgress(0, 0, false).setOngoing(false).setAutoCancel(true)
        }
    }

    // ------------------------------------------------------------------------------------------ Bluetooth

    /** Same app id on both phones; only Phone Backup Ultra answers on it. */
    private val BT_UUID: UUID = UUID.fromString("5b1e0c3a-6d1f-4c52-9a77-7f2c5e0b4a11")

    fun btPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 31) arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE
        ) else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    fun btGranted(ctx: Context) = btPermissions().all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

    fun btAdapter(ctx: Context): BluetoothAdapter? =
        (ctx.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun btReady(ctx: Context): Boolean = btGranted(ctx) && btAdapter(ctx)?.isEnabled == true

    /** While a phone is receiving, its Bluetooth name starts with this mark: the sender's radar shows only those phones. */
    const val BT_PREFIX = "PBU·"

    @SuppressLint("MissingPermission")
    fun markReceiver(ctx: Context) {
        if (!btReady(ctx)) return
        val ad = btAdapter(ctx) ?: return
        val name = runCatching { ad.name }.getOrNull() ?: return
        if (name.startsWith(BT_PREFIX)) return
        ctx.getSharedPreferences("bt", Context.MODE_PRIVATE).edit().putString("name", name).apply()
        runCatching { ad.setName(BT_PREFIX + name) }
    }

    /** Gives the phone its own Bluetooth name back (also after a crash: called again at app start). */
    @SuppressLint("MissingPermission")
    fun unmarkReceiver(ctx: Context) {
        val prefs = ctx.getSharedPreferences("bt", Context.MODE_PRIVATE)
        val old = prefs.getString("name", null) ?: return
        if (!btReady(ctx)) return
        if (runCatching { btAdapter(ctx)?.setName(old) == true }.getOrDefault(false)) prefs.edit().remove("name").apply()
    }

    /** Makes this phone visible to other phones' Bluetooth radar for 5 minutes (the system asks the user once). */
    fun requestDiscoverable(ctx: Context) {
        markReceiver(ctx)
        val i = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }

    @SuppressLint("MissingPermission")
    private fun startBtAccept(ctx: Context, q: LinkedBlockingQueue<Conn>) {
        if (!btReady(ctx)) return
        val ad = btAdapter(ctx) ?: return
        val srv = try { ad.listenUsingInsecureRfcommWithServiceRecord("PhoneBackupUltra", BT_UUID) } catch (_: Exception) { return }
        btServer = srv
        Thread {
            while (!stop) {
                val s: BluetoothSocket = try { srv.accept() } catch (_: IOException) { break }
                q.add(Conn(s.inputStream, s.outputStream, { runCatching { s.close() } }))
            }
        }.also { it.isDaemon = true }.start()
    }

    /** Runtime permissions needed to build / join the private Wi-Fi (Wi-Fi Direct) (Android 13+: nearby devices; older: location). */
    fun senderPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    // ------------------------------------------------------------------------------------------ crypto

    private class Chan(val key: SecretKeySpec, val sendDir: Int) {
        var sc = 0L
        var rc = 0L
        private fun nonce(dir: Int, c: Long): ByteArray {
            val n = ByteArray(12)
            n[0] = dir.toByte()
            for (i in 0..7) n[4 + i] = (c shr (56 - 8 * i)).toByte()
            return n
        }

        fun seal(type: Int, p: ByteArray, off: Int, len: Int): ByteArray {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce(sendDir, sc++)))
            val pt = ByteArray(len + 1)
            pt[0] = type.toByte()
            System.arraycopy(p, off, pt, 1, len)
            return c.doFinal(pt)
        }

        fun open(ct: ByteArray): ByteArray {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce(1 - sendDir, rc++)))
            return c.doFinal(ct)
        }
    }

    private fun derive(code: String, salt: ByteArray): SecretKeySpec {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val k = f.generateSecret(PBEKeySpec(code.toCharArray(), salt, 100_000, 256)).encoded
        return SecretKeySpec(k, "AES")
    }

    private fun writeFrame(out: DataOutputStream, ct: ByteArray) { out.writeInt(ct.size); out.write(ct); }

    private fun readFrame(inp: DataInputStream): ByteArray {
        val n = inp.readInt()
        if (n < 17 || n > (1 shl 20)) throw IOException("bad frame")
        val b = ByteArray(n)
        inp.readFully(b)
        return b
    }

    // ----------------------------------------------------------------------------------- network (sender)

    private var p2pMgr: WifiP2pManager? = null
    private var p2pCh: WifiP2pManager.Channel? = null
    private var hotspot: WifiManager.LocalOnlyHotspotReservation? = null

    /** Private IPv4 addresses of this phone; the Wi-Fi Direct / hotspot interface first. */
    fun lanIps(): List<String> {
        val found = ArrayList<Pair<Int, String>>()
        try {
            for (ni in NetworkInterface.getNetworkInterfaces()) {
                if (!ni.isUp || ni.isLoopback) continue
                val n = ni.name.lowercase()
                val rank = if (n.startsWith("p2p") || n.startsWith("ap") || n.startsWith("swlan")) 0 else if (n.startsWith("wlan")) 1 else 2
                for (a in ni.inetAddresses) {
                    if (a is Inet4Address && a.isSiteLocalAddress) found.add(rank to (a.hostAddress ?: continue))
                }
            }
        } catch (_: Exception) { }
        return found.sortedBy { it.first }.map { it.second }.distinct()
    }

    @SuppressLint("MissingPermission")
    private fun tryP2p(ctx: Context, ok: (String, String) -> Unit, fail: () -> Unit) {
        try {
            val wm = ctx.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager ?: return fail()
            val ch = wm.initialize(ctx, Looper.getMainLooper(), null) ?: return fail()
            p2pMgr = wm; p2pCh = ch
            fun readInfo(tries: Int) {
                try {
                    wm.requestGroupInfo(ch) { g ->
                        val ssid = g?.networkName
                        val pass = g?.passphrase
                        if (!ssid.isNullOrEmpty() && !pass.isNullOrEmpty()) ok(ssid, pass)
                        else if (tries > 0) main.postDelayed({ readInfo(tries - 1) }, 500)
                        else fail()
                    }
                } catch (_: Exception) { fail() }
            }
            fun create() {
                try {
                    wm.createGroup(ch, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() { readInfo(12) }
                        override fun onFailure(reason: Int) { fail() }
                    })
                } catch (_: Exception) { fail() }
            }
            wm.removeGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { create() }
                override fun onFailure(reason: Int) { create() }
            })
        } catch (_: Exception) { fail() }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun tryLocalHotspot(ctx: Context, ok: (String, String) -> Unit, fail: () -> Unit) {
        try {
            val wm = ctx.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return fail()
            wm.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                    hotspot = reservation
                    var ssid: String? = null
                    var pass: String? = null
                    if (Build.VERSION.SDK_INT >= 30) {
                        val c = reservation.softApConfiguration
                        ssid = c.ssid; pass = c.passphrase
                    } else {
                        val c = reservation.wifiConfiguration
                        ssid = c?.SSID?.trim('"'); pass = c?.preSharedKey?.trim('"')
                    }
                    if (!ssid.isNullOrEmpty() && !pass.isNullOrEmpty()) ok(ssid, pass) else fail()
                }
                override fun onFailed(reason: Int) { fail() }
            }, main)
        } catch (_: Exception) { fail() }
    }

    private fun closeNetwork() {
        runCatching { p2pMgr?.removeGroup(p2pCh, null) }
        runCatching { hotspot?.close() }
        p2pMgr = null; p2pCh = null; hotspot = null
    }

    private fun localAddress(host: String): InetAddress? {
        if (!Regex("""\d{1,3}(\.\d{1,3}){3}""").matches(host)) return null
        val a = try { InetAddress.getByName(host) } catch (e: Exception) { return null }
        return if (a is Inet4Address && (a.isSiteLocalAddress || a.isLinkLocalAddress)) a else null
    }

    private fun tryHosts(w: Wire, net: Network?, timeout: Int): Socket? {
        for (h in w.hosts) {
            val addr = localAddress(h) ?: continue
            val s = try { if (net != null) net.socketFactory.createSocket() else Socket() } catch (_: Exception) { continue }
            try {
                s.connect(InetSocketAddress(addr, w.port), timeout)
                return s
            } catch (_: IOException) {
                runCatching { s.close() }
            }
        }
        return null
    }

    private var netCb: ConnectivityManager.NetworkCallback? = null

    private suspend fun requestWifi(ctx: Context, ssid: String, pass: String?): Network? =
        suspendCancellableCoroutine { cont ->
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val b = WifiNetworkSpecifier.Builder().setSsid(ssid)
            if (!pass.isNullOrEmpty()) b.setWpa2Passphrase(pass)
            val req = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .setNetworkSpecifier(b.build())
                .build()
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { if (cont.isActive) cont.resume(network) }
                override fun onUnavailable() { if (cont.isActive) cont.resume(null) }
            }
            netCb = cb
            try { cm.requestNetwork(req, cb, 40_000) } catch (e: Exception) { if (cont.isActive) cont.resume(null) }
            cont.invokeOnCancellation { runCatching { cm.unregisterNetworkCallback(cb) } }
        }

    private fun releaseWifi(ctx: Context) {
        val cb = netCb ?: return
        runCatching { ctx.getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(cb) }
        netCb = null
    }

    private class Sink(val out: OutputStream, val uri: Uri?, val ctx: Context, val mem: ByteArrayOutputStream? = null) {
        fun finish() {
            runCatching { out.close() }
            val u = uri
            if (u != null) runCatching {
                ctx.contentResolver.update(u, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            }
        }
        fun abort() {
            runCatching { out.close() }
            val u = uri
            if (u != null) runCatching { ctx.contentResolver.delete(u, null, null) }
        }
    }

    private fun safe(s: String) = s.replace(Regex("""[\\/:*?"<>|\u0000-\u001f]"""), "_").trim().trim('.').take(120)

    private fun openSink(ctx: Context, name: String, cat: PCat, folder: String): Sink {
        val r = ctx.contentResolver
        val clean = safe(name).ifEmpty { "file" }
        val dir = safe(folder).ifEmpty { "Other" }
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(clean.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"
        fun attempt(base: Uri, rel: String, m: String): Sink? = try {
            val v = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, clean)
                put(MediaStore.MediaColumns.MIME_TYPE, m)
                put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = r.insert(base, v)
            val os = if (uri != null) r.openOutputStream(uri) else null
            if (uri != null && os != null) Sink(BufferedOutputStream(os, 128 * 1024), uri, ctx) else null
        } catch (_: Exception) { null }

        val special = when (cat) {
            PCat.PHOTOS -> attempt(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/PhoneBackupPro/$dir", if (mime.startsWith("image/")) mime else "image/jpeg")
            PCat.VIDEOS -> attempt(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/PhoneBackupPro/$dir", if (mime.startsWith("video/")) mime else "video/mp4")
            PCat.MUSIC -> attempt(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "Music/PhoneBackupPro/$dir", if (mime.startsWith("audio/")) mime else "audio/mpeg")
            else -> null
        }
        return special
            ?: attempt(MediaStore.Downloads.EXTERNAL_CONTENT_URI, "Download/PhoneBackupPro/Received/$dir", mime)
            ?: throw IOException("cannot create $clean")
    }

    // ======================================================================================== RECEIVER (host)
    // Like SHAREit: the phone that RECEIVES builds the private Wi-Fi and shows the QR code; the sender scans it.

    private fun fail(sid: Int, text: String) {
        if (sid != session) return
        phase = Phase.FAILED; message = text
        main.post { closeNetwork() }
        notifyFinished(false)
    }

    /** Receiver: opens its own Wi-Fi Direct group (else a local hotspot, else the shared Wi-Fi), a TCP door, and the QR code. */
    fun startHost(ctx: Context) {
        if (busy) return
        reset()
        val sid = session
        role = Role.RECEIVE
        val app = ctx.applicationContext
        appCtx = app
        myName = deviceName(app)
        phase = Phase.PREPARING
        message = "در حال ساخت نقطه‌ی اتصال امن…"
        val code = newCode()
        var started = false

        fun go(ssid: String?, pass: String?) {
            if (started) return
            started = true
            if (sid != session) { main.post { closeNetwork() }; return }
            val ips = lanIps()
            if (ssid == null && ips.isEmpty() && !btReady(app)) {
                fail(sid, "ساخت نقطه‌ی اتصال ممکن نشد و گوشی به Wi-Fi هم وصل نیست. Wi-Fi و موقعیت‌مکانی را روشن کنید یا هر دو گوشی را به یک Wi-Fi وصل کنید.")
                return
            }
            val srv = try { ServerSocket(0) } catch (e: Exception) { fail(sid, "باز کردن درگاه شبکه ممکن نشد."); return }
            server = srv
            val q = LinkedBlockingQueue<Conn>()
            srv.soTimeout = 1000
            Thread {
                while (!stop) {
                    val s = try { srv.accept() } catch (_: SocketTimeoutException) { continue } catch (_: IOException) { break }
                    q.add(Conn(s.getInputStream(), s.getOutputStream(), { runCatching { s.close() } }) { s.soTimeout = 60_000; s.tcpNoDelay = true })
                }
            }.also { it.isDaemon = true }.start()
            markReceiver(app)
            startBtAccept(app, q)
            val hostIps = ips.ifEmpty { listOf("192.168.49.1") }
            val wire = Wire(ssid, pass, hostIps, srv.localPort, code, myName)
            link = wire.link(); ssidShown = ssid ?: ""; codeShown = code; hostAddr = hostIps.first() + ":" + srv.localPort
            message = if (ssid != null) "QR را روی گوشی فرستنده اسکن کنید."
            else "هر دو گوشی به یک Wi-Fi وصل‌اند؛ گوشی فرستنده QR را اسکن کند."
            phase = Phase.WAITING
            job = scope.launch {
                val ok = try { hostLoop(app, q, code, sid) } catch (e: Exception) { false }
                runCatching { srv.close() }
                runCatching { btServer?.close() }
                if (sid == session) unmarkReceiver(app)
                server = null; btServer = null
                main.post { closeNetwork() }
                if (sid != session) return@launch
                if (ok) { phase = Phase.DONE; message = "دریافت کامل شد ✓"; finish(true) }
                else if (stop) { phase = Phase.IDLE; message = "لغو شد." }
                else if (phase != Phase.FAILED) { phase = Phase.FAILED; message = "دریافت ناموفق بود یا زمان انتظار تمام شد."; finish(false) }
            }
        }

        tryP2p(app, { s, k -> go(s, k) }, {
            tryLocalHotspot(app, { s, k -> go(s, k) }, { go(null, null) })
        })
    }

    private fun hostLoop(ctx: Context, q: LinkedBlockingQueue<Conn>, code: String, sid: Int): Boolean {
        val deadline = System.currentTimeMillis() + WAIT_MS
        while (!stop && sid == session && System.currentTimeMillis() < deadline) {
            val s = q.poll(1, TimeUnit.SECONDS) ?: continue
            conn = s
            try {
                s.prepare()
                if (receiveOver(ctx, s, code)) return true
            } catch (e: Exception) {
                if (stop || sid != session) return false
                peerConnected = false; peerName = ""
                phase = Phase.WAITING
                message = "ارتباط قطع شد؛ منتظر اسکن دوباره‌ی QR…"
                files.clear(); doneBytes = 0L; doneFiles = 0; totalFiles = 0; totalBytes = 0L; failedFiles = 0
            } finally {
                s.closer()
                conn = null
            }
        }
        return false
    }

    /** The receiving half of the protocol on an already open connection. Throws when the link breaks. */
    private fun receiveOver(app: Context, link: Conn, code: String): Boolean {
        val sinks = HashMap<Int, Sink>()
        val arrived = ArrayList<ReadyApp>()
        try {
            val inp = DataInputStream(BufferedInputStream(link.input, 64 * 1024))
            val out = DataOutputStream(BufferedOutputStream(link.output, 64 * 1024))
            val magic = ByteArray(4); inp.readFully(magic)
            if (!magic.contentEquals(MAGIC)) throw IOException("not a Phone Backup sender")
            val salt = ByteArray(16); inp.readFully(salt)
            val ch = Chan(derive(code, salt), 1)
            peerConnected = true
            phase = Phase.CONNECTING
            message = "گوشی فرستنده وصل شد؛ در حال برقراری ارتباط امن…"
            val hi = ByteArray(2)
            writeFrame(out, ch.seal(1, hi, 0, 2)); out.flush()
            val man = ch.open(readFrame(inp))
            if (man.isEmpty() || man[0].toInt() != 1) throw IOException("manifest")
            val root = JSONObject(String(man, 1, man.size - 1, Charsets.UTF_8))
            peerName = root.optString("from", "").ifBlank { "گوشی فرستنده" }
            val arr = root.getJSONArray("items")
            class Meta(val name: String, val size: Long, val cat: PCat, val folder: String, val isData: Boolean)
            val metas = ArrayList<Meta>()
            var total = 0L
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val c = runCatching { PCat.valueOf(o.getString("c")) }.getOrDefault(PCat.FILES)
                metas.add(Meta(o.getString("n"), o.getLong("s"), c, o.optString("f", ""), o.optInt("x", 0) == 1))
                total += o.getLong("s")
            }
            files.clear()
            metas.forEach { files.add(FileRow(if (it.isData) "مخاطبین / تماس‌ها / پیامک‌ها" else it.name, it.size, it.cat)) }
            totalFiles = metas.size; totalBytes = total; doneFiles = 0; failedFiles = 0
            writeFrame(out, ch.seal(2, hi, 0, 0)); out.flush()
            phase = Phase.TRANSFERRING
            message = "در حال دریافت…"
            startClock()
            var dataBytes: ByteArray? = null
            while (!stop) {
                val f = ch.open(readFrame(inp))
                when (f[0].toInt()) {
                    3 -> {
                        val idx = ((f[1].toInt() and 255) shl 24) or ((f[2].toInt() and 255) shl 16) or ((f[3].toInt() and 255) shl 8) or (f[4].toInt() and 255)
                        val m = metas.getOrNull(idx) ?: throw IOException("index")
                        val row = files.getOrNull(idx)
                        var sk = sinks[idx]
                        if (sk == null) {
                            current = m.name
                            row?.state = 1
                            sk = if (m.isData) { val bo = ByteArrayOutputStream(); Sink(bo, null, app, bo) } else openSink(app, m.name, m.cat, m.folder)
                            sinks[idx] = sk
                        }
                        val n = f.size - 5
                        sk.out.write(f, 5, n)
                        live += n
                        if (row != null) row.raw += n
                        pub(row)
                    }
                    4 -> {
                        val idx = ((f[1].toInt() and 255) shl 24) or ((f[2].toInt() and 255) shl 16) or ((f[3].toInt() and 255) shl 8) or (f[4].toInt() and 255)
                        val sk = sinks.remove(idx)
                        if (sk != null) {
                            val meta = metas.getOrNull(idx)
                            val saved = sk.uri
                            if (meta != null && saved != null && meta.cat == PCat.APPS && (meta.name.endsWith(".apk") || meta.name.endsWith(".apks")))
                                arrived.add(ReadyApp(meta.name.substringBeforeLast('.'), saved.toString(), meta.name.endsWith(".apks")))
                            if (sk.mem != null) { dataBytes = sk.mem.toByteArray(); sk.finish() } else sk.finish()
                        }
                        val row = files.getOrNull(idx)
                        if (row != null) { row.done = row.raw; row.state = 2 }
                        doneFiles++
                        pub(null, true)
                    }
                    6 -> {
                        val idx = ((f[1].toInt() and 255) shl 24) or ((f[2].toInt() and 255) shl 16) or ((f[3].toInt() and 255) shl 8) or (f[4].toInt() and 255)
                        sinks.remove(idx)?.abort()
                        files.getOrNull(idx)?.state = 3
                        failedFiles++; doneFiles++
                    }
                    9 -> break
                    else -> throw IOException("unknown frame")
                }
            }
            if (stop) throw IOException("stopped")
            writeFrame(out, ch.seal(10, hi, 0, 0)); out.flush()
            pub(null, true)
            ReadyApps.add(app, arrived)
            val d = dataBytes
            if (d != null) receivedData = runCatching { Codec.read(String(d, Charsets.UTF_8)) }.getOrNull()
            savedNote = "فایل‌ها در پوشه‌های PhoneBackupPro (تصاویر، فیلم‌ها، موسیقی و Download/PhoneBackupPro/Received) ذخیره شدند."
            return true
        } catch (e: Exception) {
            sinks.values.forEach { it.abort() }
            throw e
        }
    }

    // ============================================================================================ SENDER
    // The phone that SENDS scans the receiver's QR code (camera on top, radar below), joins its Wi-Fi and pushes the files.

    /** Sender: the QR code of the receiver was scanned (or typed). */
    fun startSend(ctx: Context, wire: Wire) {
        send(ctx, wire.code, wire.name.ifBlank { "گوشی گیرنده" }) { app ->
            val sock = if (wire.ssid == null) tryHosts(wire, null, 6000)
            else tryHosts(wire, null, 1200) ?: run {
                message = "در حال پیوستن به Wi-Fi گوشی گیرنده… (اگر پنجره‌ای آمد، «اتصال» را بزنید)"
                val net = requestWifi(app, wire.ssid, wire.pass)
                if (net == null) null else tryHosts(wire, net, 8000)
            }
            sock?.let { so -> Conn(so.getInputStream(), so.getOutputStream(), { runCatching { so.close() } }) { so.soTimeout = 60_000; so.tcpNoDelay = true } }
        }
    }

    /** Sender: connect to a receiver picked on the Bluetooth radar; [code] is the 8-character code shown on the receiver. */
    @SuppressLint("MissingPermission")
    fun startSendBt(ctx: Context, address: String, code: String) {
        val c = clean(code)
        if (c.length != 8) { if (!busy) { reset(); phase = Phase.FAILED; message = "کد باید ۸ نویسه باشد." }; return }
        send(ctx, c, "گوشی گیرنده") { app ->
            val ad = btAdapter(app) ?: return@send null
            if (!btReady(app)) return@send null
            runCatching { ad.cancelDiscovery() }
            val dev = try { ad.getRemoteDevice(address) } catch (_: Exception) { return@send null }
            val s = try { dev.createInsecureRfcommSocketToServiceRecord(BT_UUID) } catch (_: Exception) { return@send null }
            try { s.connect() } catch (_: IOException) { runCatching { s.close() }; return@send null }
            Conn(s.inputStream, s.outputStream, { runCatching { s.close() } })
        }
    }

    private fun send(ctx: Context, code: String, peer: String, connect: suspend (Context) -> Conn?) {
        if (busy) return
        val items = sendItems
        val data = sendData
        reset()
        val sid = session
        role = Role.SEND
        val app = ctx.applicationContext
        appCtx = app
        myName = deviceName(app)
        peerName = peer
        phase = Phase.CONNECTING
        message = "در حال اتصال به $peer…"
        codeShown = code
        job = scope.launch {
            var link: Conn? = null
            try {
                link = connect(app)
                if (link == null) {
                    if (sid == session) { phase = Phase.FAILED; message = "اتصال برقرار نشد. نزدیک‌تر شوید و دوباره QR را اسکن کنید." }
                    return@launch
                }
                conn = link
                link.prepare()
                val ok = sendOver(app, link, items, data, code)
                if (sid == session) {
                    if (ok) { phase = Phase.DONE; message = "ارسال کامل شد ✓"; finish(true) }
                    else { phase = Phase.FAILED; message = "ارسال کامل نشد."; finish(false) }
                }
            } catch (e: Exception) {
                if (sid == session) {
                    if (stop) { phase = Phase.IDLE; message = "لغو شد." }
                    else {
                        phase = Phase.FAILED
                        message = if (e.message == "code") "کد اتصال درست نبود. دوباره QR گیرنده را اسکن کنید."
                        else "ارسال ناموفق بود؛ ارتباط قطع شد. دوباره تلاش کنید."
                        finish(false)
                    }
                }
            } finally {
                link?.closer?.invoke()
                conn = null
                if (sid == session) releaseWifi(app)
            }
        }
    }

    /** The sending half of the protocol on an already open connection. Throws when the link breaks. */
    private fun sendOver(ctx: Context, s: Conn, items: List<PickItem>, data: ByteArray?, code: String): Boolean {
        val out = DataOutputStream(BufferedOutputStream(s.output, 64 * 1024))
        val inp = DataInputStream(BufferedInputStream(s.input, 64 * 1024))
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        out.write(MAGIC); out.write(salt); out.flush()
        val ch = Chan(derive(code, salt), 0)
        val hello = try { ch.open(readFrame(inp)) } catch (e: Exception) { throw IOException("code") }
        if (hello.isEmpty() || hello[0].toInt() != 1) throw IOException("code")
        peerConnected = true
        message = "در حال برقراری ارتباط امن…"

        files.clear()
        items.forEach { files.add(FileRow(it.name, it.size, it.cat)) }
        if (data != null) files.add(FileRow("مخاطبین / تماس‌ها / پیامک‌ها", data.size.toLong(), PCat.FILES))
        totalFiles = files.size
        totalBytes = items.sumOf { it.size } + (data?.size ?: 0)
        doneFiles = 0; failedFiles = 0

        val arr = JSONArray()
        items.forEachIndexed { i, it ->
            arr.put(JSONObject().put("i", i).put("n", it.name).put("s", it.size).put("c", it.cat.name).put("f", it.folder).put("d", it.date))
        }
        if (data != null) arr.put(JSONObject().put("i", items.size).put("n", "phonebackup-data.json").put("s", data.size).put("c", "FILES").put("f", "").put("d", 0).put("x", 1))
        val man = JSONObject().put("from", myName).put("items", arr).toString().toByteArray(Charsets.UTF_8)
        writeFrame(out, ch.seal(1, man, 0, man.size)); out.flush()
        val acc = ch.open(readFrame(inp))
        if (acc.isEmpty() || acc[0].toInt() != 2) throw IOException("not accepted")

        phase = Phase.TRANSFERRING
        message = "در حال ارسال…"
        startClock()
        val buf = ByteArray(4 + CHUNK)
        items.forEachIndexed { i, it ->
            if (stop) throw IOException("stopped")
            current = it.name
            val row = files.getOrNull(i)
            row?.state = 1
            buf[0] = (i ushr 24).toByte(); buf[1] = (i ushr 16).toByte(); buf[2] = (i ushr 8).toByte(); buf[3] = i.toByte()
            val src = it.open(ctx)
            if (src == null) {
                failedFiles++
                row?.state = 3
                writeFrame(out, ch.seal(6, buf.copyOfRange(0, 4), 0, 4))
            } else {
                src.use { st ->
                    while (true) {
                        val n = st.read(buf, 4, CHUNK)
                        if (n < 0) break
                        if (n == 0) continue
                        writeFrame(out, ch.seal(3, buf, 0, 4 + n))
                        live += n
                        if (row != null) row.raw += n
                        pub(row)
                        if (stop) throw IOException("stopped")
                    }
                }
                writeFrame(out, ch.seal(4, buf, 0, 4))
                if (row != null) { row.done = row.raw; row.state = 2 }
            }
            doneFiles++
            pub(null, true)
        }
        if (data != null) {
            val i = items.size
            val row = files.getOrNull(i)
            row?.state = 1
            current = "مخاطبین / تماس‌ها / پیامک‌ها"
            var off = 0
            while (off < data.size) {
                val n = minOf(CHUNK, data.size - off)
                buf[0] = (i ushr 24).toByte(); buf[1] = (i ushr 16).toByte(); buf[2] = (i ushr 8).toByte(); buf[3] = i.toByte()
                System.arraycopy(data, off, buf, 4, n)
                writeFrame(out, ch.seal(3, buf, 0, 4 + n))
                off += n; live += n
                if (row != null) row.raw += n
                pub(row)
            }
            writeFrame(out, ch.seal(4, buf, 0, 4))
            if (row != null) { row.done = row.raw; row.state = 2 }
            doneFiles++
        }
        writeFrame(out, ch.seal(9, buf, 0, 0)); out.flush()
        pub(null, true)
        val fin = ch.open(readFrame(inp))
        return fin.isNotEmpty() && fin[0].toInt() == 10
    }

    fun cancel() {
        appCtx?.let { unmarkReceiver(it) }
        stop = true
        job?.cancel()
        runCatching { server?.close() }
        runCatching { btServer?.close() }
        runCatching { conn?.closer?.invoke() }
        if (busy) { phase = Phase.IDLE; message = "لغو شد." }
        main.post { closeNetwork() }
        appCtx?.let { runCatching { NotificationManagerCompat.from(it).cancel(NOTIF_ID) } }
    }
}
