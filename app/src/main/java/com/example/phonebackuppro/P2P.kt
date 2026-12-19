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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.lang.AutoCloseable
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
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume

/**
 * Phone-to-phone transfer of files, apps and data (contacts / calls / SMS) without internet — the same idea as SHAREit:
 *
 *  1. The receiver listens on local Wi-Fi and Bluetooth, and can create a Wi-Fi Direct group or local-only hotspot.
 *  2. The sender scans the receiver's QR or chooses a radar result and enters its pairing code.
 *  3. Everything is sent in AES-256-GCM frames keyed from the one-time code (PBKDF2), so neither a wrong code nor somebody
 *     else on the network can read or change the data. Nothing goes through the internet.
 *
 * SHAREit's own protocol is proprietary and not documented; this is the public Android equivalent (Wi-Fi Direct / hotspot +
 * QR + TCP), described in the in-app privacy page.
 */
object P2P {
    enum class Phase { IDLE, PREPARING, WAITING, CONNECTING, TRANSFERRING, DONE, FAILED }

    /** What the QR code carries. */
    class Wire(val ssid: String?, val pass: String?, val hosts: List<String>, val port: Int, val code: String) {
        fun link(): String =
            "pbp://receive?s=${Uri.encode(ssid.orEmpty())}&k=${Uri.encode(pass.orEmpty())}&h=${hosts.joinToString(",")}&p=$port&c=$code"

        companion object {
            fun parse(text: String?): Wire? {
                if (text.isNullOrBlank()) return null
                val u = try { Uri.parse(text.trim()) } catch (_: Exception) { return null }
                if (u.scheme != "pbp" || u.host != "receive") return null
                val port = u.getQueryParameter("p")?.toIntOrNull() ?: return null
                val code = pairingCode(u.getQueryParameter("c") ?: return null)
                val hosts = (u.getQueryParameter("h") ?: "").split(",").map { it.trim() }.filter { localAddress(it) != null }.take(8)
                if (!validCode(code) || port !in 1..65535 || hosts.isEmpty()) return null
                return Wire(u.getQueryParameter("s")?.ifEmpty { null }, u.getQueryParameter("k")?.ifEmpty { null }, hosts, port, code)
            }
        }
    }

    private val MAGIC = "PBP2".toByteArray(Charsets.US_ASCII)
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val CHUNK = 60 * 1024
    private const val WAIT_MS = 10 * 60_000L
    private const val MAX_BACKUP_BYTES = 32 * 1024 * 1024

    var phase by mutableStateOf(Phase.IDLE); private set
    var message by mutableStateOf(""); private set
    var link by mutableStateOf<String?>(null); private set
    var ssidShown by mutableStateOf(""); private set
    var codeShown by mutableStateOf(""); private set
    var peerConnected by mutableStateOf(false); private set
    var totalBytes by mutableLongStateOf(0L); private set
    var doneBytes by mutableLongStateOf(0L); private set
    var totalFiles by mutableIntStateOf(0); private set
    var doneFiles by mutableIntStateOf(0); private set
    var current by mutableStateOf(""); private set
    var speed by mutableLongStateOf(0L); private set
    var receivedData by mutableStateOf<ParsedBackup?>(null)
    var savedNote by mutableStateOf(""); private set
    var failedFiles by mutableIntStateOf(0); private set
    data class FileStatus(val name: String, val bytes: Long, val size: Long, val finished: Boolean = false, val skipped: Boolean = false)
    val files = androidx.compose.runtime.mutableStateListOf<FileStatus>()

    val busy: Boolean get() = phase == Phase.PREPARING || phase == Phase.WAITING || phase == Phase.CONNECTING || phase == Phase.TRANSFERRING
    val progress: Float get() = if (totalBytes <= 0L) 0f else (doneBytes.toFloat() / totalBytes).coerceIn(0f, 1f)

    @Volatile private var stop = false
    @Volatile private var server: ServerSocket? = null
    @Volatile private var conn: Conn? = null
    @Volatile private var btServer: BluetoothServerSocket? = null
    @Volatile private var openSocket: Socket? = null
    @Volatile private var openBluetooth: BluetoothSocket? = null
    private var session: Job? = null
    private var preparation = 0
    private var discovery: AutoCloseable? = null

    /** One open connection to the other phone, whatever carries it (Wi-Fi / hotspot socket or Bluetooth RFCOMM). */
    class Conn(val input: InputStream, val output: OutputStream, val closer: () -> Unit, val prepare: () -> Unit = {})
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())

    fun pairingCode(value: String) = value.trim().uppercase().filterNot { it == ' ' || it == '-' }
    fun validCode(value: String) = pairingCode(value).let { it.length == 8 && it.all { char -> char in ALPHABET } }
    private fun newCode(): String {
        val r = SecureRandom()
        return (1..8).map { ALPHABET[r.nextInt(ALPHABET.length)] }.joinToString("")
    }

    private fun reset() {
        phase = Phase.IDLE; message = ""; link = null; ssidShown = ""; codeShown = ""; peerConnected = false
        totalBytes = 0L; doneBytes = 0L; totalFiles = 0; doneFiles = 0; current = ""; speed = 0L; receivedData = null
        savedNote = ""; failedFiles = 0; stop = false; files.clear()
    }

    fun dismiss() { if (!busy && session?.isCompleted != false) reset() }

    suspend fun readyForScreen() {
        if (stop || !busy) session?.join()
        if (stop) reset()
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

    /** Makes this phone visible to other phones' Bluetooth radar for 5 minutes (the system asks the user once). */
    fun requestDiscoverable(ctx: Context) {
        val i = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }

    @SuppressLint("MissingPermission")
    fun startBluetoothListener(ctx: Context) {
        val q = incoming ?: return
        if (btServer != null || phase !in setOf(Phase.PREPARING, Phase.WAITING)) return
        if (!btReady(ctx)) return
        val ad = btAdapter(ctx) ?: return
        val srv = try { ad.listenUsingInsecureRfcommWithServiceRecord("PhoneBackupUltra", BT_UUID) } catch (_: Exception) { return }
        btServer = srv
        Thread {
            while (!stop) {
                val s: BluetoothSocket = try { srv.accept() } catch (_: IOException) { break }
                val candidate = Conn(s.inputStream, s.outputStream, { runCatching { s.close() } })
                if (srv != btServer || !q.offer(candidate)) candidate.closer()
            }
        }.also { it.isDaemon = true }.start()
    }

    @SuppressLint("MissingPermission")
    private fun connectBluetooth(app: Context, address: String): Conn? {
        val adapter = btAdapter(app) ?: return null
        if (!btReady(app)) return null
        runCatching { adapter.cancelDiscovery() }
        val socket = runCatching { adapter.getRemoteDevice(address).createInsecureRfcommSocketToServiceRecord(BT_UUID) }.getOrNull() ?: return null
        openBluetooth = socket
        return try {
            if (stop) throw IOException("stopped")
            socket.connect()
            Conn(socket.inputStream, socket.outputStream, { runCatching { socket.close() } })
        } catch (_: Exception) { runCatching { socket.close() }; null }
    }

    /** Runtime permissions the sender needs for Wi-Fi Direct (Android 13+: nearby devices; older: location). */
    fun senderPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        else arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)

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
    private var ownsDirectGroup = false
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
    private fun tryP2p(ctx: Context, ticket: Int, ok: (String, String) -> Unit, fail: () -> Unit) {
        try {
            val wm = ctx.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager ?: return fail()
            val ch = wm.initialize(ctx, Looper.getMainLooper(), null) ?: return fail()
            p2pMgr = wm; p2pCh = ch
            fun readInfo(tries: Int) {
                if (ticket != preparation) return
                try {
                    wm.requestGroupInfo(ch) { g ->
                        if (ticket != preparation) return@requestGroupInfo
                        val ssid = g?.networkName
                        val pass = g?.passphrase
                        if (!ssid.isNullOrEmpty() && !pass.isNullOrEmpty()) ok(ssid, pass)
                        else if (tries > 0) main.postDelayed({ readInfo(tries - 1) }, 500)
                        else fail()
                    }
                } catch (_: Exception) { fail() }
            }
            fun create() {
                if (ticket != preparation) return
                try {
                    wm.createGroup(ch, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() {
                            if (ticket == preparation) { ownsDirectGroup = true; readInfo(12) }
                            else runCatching { wm.removeGroup(ch, null); ch.close() }
                        }
                        override fun onFailure(reason: Int) { fail() }
                    })
                } catch (_: Exception) { fail() }
            }
            create()
        } catch (_: Exception) { fail() }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun tryLocalHotspot(ctx: Context, ticket: Int, ok: (String, String) -> Unit, fail: () -> Unit) {
        try {
            val wm = ctx.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return fail()
            wm.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                    if (ticket != preparation) { reservation.close(); return }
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
        preparation++
        discovery?.close(); discovery = null
        val manager = p2pMgr
        val channel = p2pCh
        if (channel != null) {
            if (ownsDirectGroup && manager != null) runCatching {
                manager.removeGroup(channel, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() { channel.close() }
                    override fun onFailure(reason: Int) { channel.close() }
                })
            }.onFailure { runCatching { channel.close() } }
            else runCatching { channel.close() }
        }
        runCatching { hotspot?.close() }
        p2pMgr = null; p2pCh = null; hotspot = null; ownsDirectGroup = false
    }

    // ----------------------------------------------------------------------------------------- sender

    @Volatile private var incoming: LinkedBlockingQueue<Conn>? = null
    private var directTicket = -1

    fun prepareReceiver(ctx: Context) {
        if (busy || session?.isCompleted == false) return
        reset()
        val app = ctx.applicationContext
        val ticket = ++preparation
        phase = Phase.PREPARING
        message = "در حال آماده‌سازی مسیرهای اتصال…"
        val pairing = newCode()
        codeShown = pairing
        val listener = try { ServerSocket(0) } catch (_: IOException) {
            phase = Phase.FAILED; message = "آماده‌سازی اتصال ممکن نشد."; return
        }
        server = listener
        val queue = LinkedBlockingQueue<Conn>(3)
        incoming = queue
        startBluetoothListener(app)
        discovery = ReceiverRadar.advertise(app, listener.localPort)
        publishReceiver(ticket, null, null)
        Thread {
            while (!listener.isClosed) {
                val socket = try { listener.accept() } catch (_: IOException) { break }
                val candidate = runCatching { socket.asConnection() }.getOrNull()
                if (candidate == null) { runCatching { socket.close() }; continue }
                if (listener.isClosed || !queue.offer(candidate)) candidate.closer()
            }
        }.apply { isDaemon = true }.start()
        phase = Phase.WAITING
        receive(app, pairing, queue, ticket)
        prepareDirect(app)
    }

    private fun publishReceiver(ticket: Int, ssid: String?, password: String?) {
        if (ticket != preparation || phase !in setOf(Phase.WAITING, Phase.PREPARING)) return
        val listener = server ?: return
        val hosts = lanIps().ifEmpty { if (ssid != null) listOf("192.168.49.1") else emptyList() }
        link = if (hosts.isNotEmpty()) Wire(ssid, password, hosts, listener.localPort, codeShown).link() else null
        ssidShown = ssid.orEmpty()
        message = if (link != null) "QR را با گوشی فرستنده اسکن کنید یا از رادار انتخاب کنید."
            else "Wi-Fi را روشن کنید یا این گوشی را با بلوتوث قابل مشاهده کنید."
    }

    fun prepareDirect(ctx: Context) {
        val ticket = preparation
        if (phase != Phase.WAITING || ticket == directTicket) return
        val app = ctx.applicationContext
        if (senderPermissions().all { ContextCompat.checkSelfPermission(app, it) == PackageManager.PERMISSION_GRANTED }) {
            directTicket = ticket
            val publish: (String, String) -> Unit = { ssid, password -> publishReceiver(ticket, ssid, password) }
            tryP2p(app, ticket, publish) {
                if (ticket == preparation && phase == Phase.WAITING) {
                    if (ownsDirectGroup) runCatching { p2pMgr?.removeGroup(p2pCh, null) }
                    tryLocalHotspot(app, ticket, publish) { publishReceiver(ticket, null, null) }
                }
            }
        }
    }

    fun refreshReceiverNetwork() {
        if (phase == Phase.WAITING && ssidShown.isEmpty()) publishReceiver(preparation, null, null)
    }

    private fun Socket.asConnection() = Conn(getInputStream(), getOutputStream(), { runCatching { close() } }) {
        soTimeout = 60_000; tcpNoDelay = true
    }

    fun startSend(ctx: Context, items: List<PickItem>, data: ByteArray?, wire: Wire? = null, bluetooth: String? = null, code: String = wire?.code.orEmpty()): Boolean {
        if (busy || session?.isCompleted == false || !validCode(code) || (wire == null && bluetooth == null)) return false
        reset()
        if (data != null && data.size > MAX_BACKUP_BYTES) {
            message = "حجم اطلاعات این انتقال زیاد است. مخاطبین، تماس‌ها یا پیامک‌ها را در چند نوبت بفرستید."
            phase = Phase.FAILED
            return true
        }
        val app = ctx.applicationContext
        totalFiles = items.size + if (data != null) 1 else 0
        totalBytes = items.sumOf { it.size } + (data?.size ?: 0)
        phase = Phase.CONNECTING
        message = "در حال اتصال به گوشی گیرنده…"
        session = scope.launch {
            var peer: Conn? = null
            val ok = try {
                val socket = wire?.let { target ->
                    tryHosts(target, null, if (target.ssid == null) 2200 else 700) ?: target.ssid?.let { ssid ->
                        if (stop) throw IOException("stopped")
                        message = "اگر اندروید درخواست اتصال Wi-Fi داد، آن را تأیید کنید."
                        requestWifi(app, ssid, target.pass)?.let { network -> tryHosts(target, network, 2400) }
                    }
                }
                peer = socket?.asConnection() ?: bluetooth?.let { connectBluetooth(app, it) }
                conn = peer
                val active = peer
                if (active == null || stop) false else {
                    val timeout = scope.launch { delay(15_000); if (phase == Phase.CONNECTING) active.closer() }
                    try { serve(app, active, items, data, pairingCode(code)) } finally { timeout.cancel() }
                }
            } catch (_: Exception) { false }
            finally {
                peer?.closer?.invoke(); conn = null
                runCatching { openSocket?.close() }; openSocket = null
                runCatching { openBluetooth?.close() }; openBluetooth = null
                releaseWifi(app)
            }
            if (peerConnected) Notifier.transfer(app, true, ok)
            message = if (ok) "ارسال کامل شد" else if (stop) "ارسال لغو شد" else "ارسال کامل نشد؛ کد، Wi-Fi و آمادگی گیرنده را بررسی کنید."
            phase = if (ok) Phase.DONE else if (stop) Phase.IDLE else Phase.FAILED
        }
        return true
    }

    private class TransferMeter(private val ctx: Context, private val sending: Boolean) {
        private var last = SystemClock.elapsedRealtime()
        private var publishedBytes = 0L
        private var transferred = 0L
        private var entryBytes = 0L
        private var lastNotification = 0L

        fun begin(index: Int) {
            current = files[index].name
            entryBytes = 0L
        }

        fun add(index: Int, amount: Int) {
            transferred += amount
            entryBytes += amount
            val now = SystemClock.elapsedRealtime()
            if (now - last >= 160) {
                doneBytes = transferred
                speed = (transferred - publishedBytes) * 1000 / (now - last)
                publishedBytes = transferred
                last = now
                files[index] = files[index].copy(bytes = entryBytes)
                if (now - lastNotification >= 1000) {
                    Notifier.transfer(ctx, sending, null)
                    lastNotification = now
                }
            }
        }

        fun complete(index: Int, skipped: Boolean = false) {
            files[index] = files[index].copy(bytes = entryBytes, finished = true, skipped = skipped)
            doneBytes = transferred
            doneFiles++
            if (skipped) failedFiles++
        }
    }

    private const val DATA_LABEL = "مخاطبین، تماس‌ها و پیامک‌ها"

    private fun serve(ctx: Context, s: Conn, items: List<PickItem>, data: ByteArray?, code: String): Boolean {
        s.prepare()
        phase = Phase.CONNECTING
        message = "گوشی دیگر وصل شد؛ در حال برقراری ارتباط امن…"
        val out = DataOutputStream(BufferedOutputStream(s.output, 64 * 1024))
        val inp = DataInputStream(BufferedInputStream(s.input, 64 * 1024))
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        out.write(MAGIC); out.write(salt); out.flush()
        val ch = Chan(derive(code, salt), 0)
        val hello = try { ch.open(readFrame(inp)) } catch (e: Exception) { null }
        if (hello == null || hello.isEmpty() || hello[0].toInt() != 1) return false
        peerConnected = true
        // manifest
        val arr = JSONArray()
        items.forEachIndexed { i, it ->
            arr.put(JSONObject().put("i", i).put("n", it.name).put("s", it.size).put("c", it.cat.name).put("f", it.folder).put("d", it.date))
        }
        if (data != null) arr.put(JSONObject().put("i", items.size).put("n", "phonebackup-data.json").put("s", data.size).put("c", "FILES").put("f", "").put("d", 0).put("x", 1))
        val man = JSONObject().put("items", arr).toString().toByteArray(Charsets.UTF_8)
        if (man.size > (1 shl 20) - 17) throw IOException("manifest too large")
        writeFrame(out, ch.seal(1, man, 0, man.size)); out.flush()
        val acc = ch.open(readFrame(inp))
        if (acc.isEmpty() || acc[0].toInt() != 2) throw IOException("not accepted")

        files.addAll(items.map { FileStatus(it.name, 0, it.size) })
        if (data != null) files.add(FileStatus(DATA_LABEL, 0, data.size.toLong()))
        phase = Phase.TRANSFERRING
        message = "در حال ارسال…"
        Notifier.transfer(ctx, true, null)
        val meter = TransferMeter(ctx, true)
        val buf = ByteArray(4 + CHUNK)
        items.forEachIndexed { i, it ->
            if (stop) throw IOException("stopped")
            meter.begin(i)
            buf[0] = (i ushr 24).toByte(); buf[1] = (i ushr 16).toByte(); buf[2] = (i ushr 8).toByte(); buf[3] = i.toByte()
            val src = it.open(ctx)
            if (src == null) {
                val idx = buf.copyOfRange(0, 4)
                writeFrame(out, ch.seal(6, idx, 0, 4))
            } else {
                src.use { st ->
                    while (true) {
                        val n = st.read(buf, 4, CHUNK)
                        if (n < 0) break
                        if (n == 0) continue
                        writeFrame(out, ch.seal(3, buf, 0, 4 + n))
                        meter.add(i, n)
                        if (stop) throw IOException("stopped")
                    }
                }
                writeFrame(out, ch.seal(4, buf, 0, 4))
            }
            meter.complete(i, src == null)
        }
        if (data != null) {
            val i = items.size
            meter.begin(i)
            buf[0] = (i ushr 24).toByte(); buf[1] = (i ushr 16).toByte(); buf[2] = (i ushr 8).toByte(); buf[3] = i.toByte()
            var off = 0
            while (off < data.size) {
                val n = minOf(CHUNK, data.size - off)
                if (stop) throw IOException("stopped")
                System.arraycopy(data, off, buf, 4, n)
                writeFrame(out, ch.seal(3, buf, 0, 4 + n))
                off += n; meter.add(i, n)
            }
            writeFrame(out, ch.seal(4, buf, 0, 4))
            meter.complete(i)
        }
        writeFrame(out, ch.seal(9, buf, 0, 0)); out.flush()
        val fin = ch.open(readFrame(inp))
        return fin.isNotEmpty() && fin[0].toInt() == 10
    }

    // --------------------------------------------------------------------------------------- receiver

    private fun localAddress(host: String): InetAddress? {
        if (!Regex("""\d{1,3}(\.\d{1,3}){3}""").matches(host)) return null
        val a = try { InetAddress.getByName(host) } catch (e: Exception) { return null }
        return if (a is Inet4Address && (a.isSiteLocalAddress || a.isLinkLocalAddress)) a else null
    }

    private fun tryHosts(w: Wire, net: Network?, timeout: Int): Socket? {
        for (h in w.hosts.take(8)) {
            if (stop) return null
            val addr = localAddress(h) ?: continue
            val s = try { if (net != null) net.socketFactory.createSocket() else Socket() } catch (_: Exception) { continue }
            openSocket = s
            try {
                if (stop) throw IOException("stopped")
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
            out.close()
            if (uri != null) {
                val updated = ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                if (updated == 0) throw IOException("save incomplete")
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

    private data class IncomingPeer(val connection: Conn, val input: DataInputStream, val output: DataOutputStream, val channel: Chan, val manifest: ByteArray)

    private fun waitForPeer(code: String, queue: LinkedBlockingQueue<Conn>): IncomingPeer? {
        val deadline = SystemClock.elapsedRealtime() + WAIT_MS
        while (!stop && SystemClock.elapsedRealtime() < deadline) {
            val candidate = queue.poll(250, TimeUnit.MILLISECONDS) ?: continue
            conn = candidate
            val timeout = scope.launch { delay(15_000); candidate.closer() }
            try {
                if (stop) throw IOException("cancelled")
                phase = Phase.CONNECTING
                message = "در حال تأیید کد اتصال…"
                candidate.prepare()
                val input = DataInputStream(BufferedInputStream(candidate.input, 64 * 1024))
                val output = DataOutputStream(BufferedOutputStream(candidate.output, 64 * 1024))
                val magic = ByteArray(4).also { input.readFully(it) }
                if (!magic.contentEquals(MAGIC)) throw IOException("not a Phone Backup sender")
                val salt = ByteArray(16).also { input.readFully(it) }
                val channel = Chan(derive(code, salt), 1)
                writeFrame(output, channel.seal(1, ByteArray(2), 0, 2)); output.flush()
                val manifest = channel.open(readFrame(input))
                if (manifest.firstOrNull()?.toInt() != 1) throw IOException("manifest")
                return IncomingPeer(candidate, input, output, channel, manifest)
            } catch (_: Exception) {
                candidate.closer()
                conn = null
                if (!stop) { message = "در انتظار فرستنده؛ QR را اسکن کنید یا کد روی این گوشی را وارد کنید."; phase = Phase.WAITING }
            } finally { timeout.cancel() }
        }
        return null
    }

    private fun receive(ctx: Context, code: String, queue: LinkedBlockingQueue<Conn>, ticket: Int) {
        val app = ctx.applicationContext
        session = scope.launch {
            var link: Conn? = null
            var sink: Sink? = null
            var ok = false
            try {
                val accepted = waitForPeer(code, queue) ?: throw IOException("no sender")
                link = accepted.connection
                val inp = accepted.input
                val out = accepted.output
                val ch = accepted.channel
                val hi = ByteArray(2)
                val man = accepted.manifest
                peerConnected = true
                val root = JSONObject(String(man, 1, man.size - 1, Charsets.UTF_8))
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
                totalFiles = metas.size; totalBytes = total
                files.addAll(metas.map { FileStatus(if (it.isData) DATA_LABEL else it.name, 0, it.size) })
                writeFrame(out, ch.seal(2, hi, 0, 0)); out.flush()
                phase = Phase.TRANSFERRING
                message = "در حال دریافت…"
                Notifier.transfer(app, false, null)
                val meter = TransferMeter(app, false)
                var dataBytes: ByteArray? = null
                var next = 0
                while (!stop) {
                    val f = ch.open(readFrame(inp))
                    val type = f.firstOrNull()?.toInt() ?: throw IOException("empty frame")
                    if (type == 9 && next == metas.size) break
                    if (f.size < 5 || next !in metas.indices) throw IOException("index")
                    val index = java.nio.ByteBuffer.wrap(f, 1, 4).int
                    if (index != next) throw IOException("order")
                    if (type == 6 && sink == null) { meter.begin(index); meter.complete(index, true); next++; continue }
                    if (type != 3 && type != 4) throw IOException("unknown frame")
                    val meta = metas[index]
                    val active = sink ?: run {
                        meter.begin(index)
                        if (meta.isData) {
                            val buffer = ByteArrayOutputStream()
                            Sink(buffer, null, app, buffer)
                        } else openSink(app, meta.name, meta.cat, meta.folder)
                    }.also { sink = it }
                    if (type == 3) {
                        if (active.mem != null && active.mem.size().toLong() + f.size - 5 > MAX_BACKUP_BYTES) throw IOException("backup size")
                        active.out.write(f, 5, f.size - 5)
                        meter.add(index, f.size - 5)
                    } else {
                        active.finish()
                        if (active.mem != null) dataBytes = active.mem.toByteArray()
                        sink = null
                        meter.complete(index)
                        next++
                    }
                }
                if (stop) throw IOException("stopped")
                val d = dataBytes
                if (d != null) receivedData = Codec.read(String(d, Charsets.UTF_8))
                writeFrame(out, ch.seal(10, hi, 0, 0)); out.flush()
                savedNote = "فایل‌ها در پوشه‌های PhoneBackupPro (تصاویر، فیلم‌ها، موسیقی و Download/PhoneBackupPro/Received) ذخیره شدند."
                ok = true
            } catch (_: Exception) {
                sink?.abort()
            } finally {
                link?.closer?.invoke()
                conn = null
                closeListeners()
                while (true) (queue.poll() ?: break).closer()
                main.post { if (ticket == preparation) closeNetwork() }
            }
            if (peerConnected) Notifier.transfer(app, false, if (stop) false else ok)
            message = if (ok) "دریافت کامل شد" else if (stop) "دریافت لغو شد" else "دریافت کامل نشد؛ برای اتصال دوباره تلاش کنید."
            phase = if (ok) Phase.DONE else if (stop) Phase.IDLE else Phase.FAILED
        }
    }

    private fun closeListeners() {
        runCatching { server?.close() }; server = null
        runCatching { btServer?.close() }; btServer = null
        incoming = null
    }

    fun cancel() {
        if (!busy && session?.isCompleted != false) return
        stop = true
        closeListeners()
        runCatching { conn?.closer?.invoke() }
        runCatching { openSocket?.close() }
        runCatching { openBluetooth?.close() }
        session?.cancel()
        closeNetwork()
    }
}
