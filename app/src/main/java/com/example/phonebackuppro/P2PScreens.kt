package com.example.phonebackuppro

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.zxing.BarcodeFormat
import androidx.compose.ui.graphics.drawscope.rotate as rotateDraw
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch

/** Expanding rings: "searching for receivers", like the radar of SHAREit. */
@Composable
private fun Radar(modifier: Modifier = Modifier, blips: List<String> = emptyList(), content: @Composable () -> Unit = {}) {
    val p = pal
    val inf = rememberInfiniteTransition(label = "radar")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "radarT")
    val sweep by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "radarSweep")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2
            // fixed range circles
            for (k in 1..3) drawCircle(p.g1.copy(alpha = 0.16f), radius = maxR * k / 3f, center = Offset(center.x, center.y), style = Stroke(2f))
            // rotating sweep (a fading wedge)
            rotateDraw(sweep, Offset(center.x, center.y)) {
                drawArc(
                    brush = androidx.compose.ui.graphics.Brush.sweepGradient(
                        listOf(androidx.compose.ui.graphics.Color.Transparent, p.g1.copy(alpha = 0.5f)), Offset(center.x, center.y)
                    ),
                    startAngle = -70f, sweepAngle = 70f, useCenter = true,
                    topLeft = Offset(center.x - maxR, center.y - maxR), size = androidx.compose.ui.geometry.Size(maxR * 2, maxR * 2)
                )
            }
            // nearby phones: a dot per device, placed by its name so it stays at the same spot
            blips.forEach { n ->
                val h = n.hashCode()
                val ang = Math.toRadians((h and 0x1FF) * 360.0 / 512.0)
                val rad = maxR * (0.35f + 0.55f * (((h ushr 9) and 0xFF) / 255f))
                val c = Offset(center.x + (rad * Math.cos(ang)).toFloat(), center.y + (rad * Math.sin(ang)).toFloat())
                drawCircle(p.success.copy(alpha = 0.25f), radius = 16f, center = c)
                drawCircle(p.success, radius = 7f, center = c)
            }
            for (i in 0..2) {
                val f = (t + i / 3f) % 1f
                drawCircle(p.g1.copy(alpha = (1f - f) * 0.45f), radius = maxR * (0.35f + 0.65f * f), center = Offset(center.x, center.y), style = Stroke(3f))
            }
        }
        content()
    }
}

@Composable
private fun KeepScreenOn() {
    val v = LocalView.current
    val on = remember { v.context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE).getBoolean("keepAwake", true) }
    DisposableEffect(on) { v.keepScreenOn = on; onDispose { v.keepScreenOn = false } }
}

@Composable
private fun TransferStatus(onBack: () -> Unit, retry: () -> Unit, extra: @Composable () -> Unit = {}) {
    val colors = pal
    val phase = P2P.phase
    val active = phase == P2P.Phase.TRANSFERRING
    val done = phase == P2P.Phase.DONE
    val failed = phase == P2P.Phase.FAILED
    val listState = rememberLazyListState()
    LaunchedEffect(P2P.doneFiles, active) {
        if (active && P2P.doneFiles in P2P.files.indices && P2P.doneFiles >= listState.firstVisibleItemIndex + 2) {
            listState.scrollToItem(P2P.doneFiles)
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (done && P2P.failedFiles > 0) "انتقال با موارد ردشده پایان یافت" else P2P.message, style = Ty.h2, color = colors.text)
                if (active || done || failed && P2P.totalFiles > 0) {
                    val seconds = if (active && P2P.speed > 0) (P2P.totalBytes - P2P.doneBytes).coerceAtLeast(0) / P2P.speed else 0L
                    Text("${P2P.doneFiles.fa()} از ${P2P.totalFiles.fa()} مورد  ·  ${formatSize(P2P.doneBytes)} / ${formatSize(P2P.totalBytes)}", style = Ty.smallM, color = colors.textDim)
                    if (active && P2P.speed > 0) Text("${formatSize(P2P.speed)}/s  ·  حدود ${seconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().fa()} ثانیه مانده", style = Ty.small, color = colors.textDim)
                    LinearProgressIndicator(progress = { if (done && P2P.failedFiles == 0) 1f else P2P.progress }, modifier = Modifier.fillMaxWidth(), color = colors.g1, trackColor = colors.stroke)
                } else if (!failed) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.g1, trackColor = colors.stroke)
                }
            }
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(P2P.files.size, key = { index -> index }) { index ->
                val file = P2P.files[index]
                val moving = active && index == P2P.doneFiles
                val status = when {
                    file.skipped -> "رد شد"
                    file.finished -> "کامل شد"
                    failed -> "ناتمام"
                    moving -> "در حال انتقال"
                    else -> "در صف"
                }
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(file.name, style = Ty.bodyM, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$status  ·  ${formatSize(file.bytes)} / ${formatSize(file.size)}", style = Ty.small, color = if (file.skipped) colors.warn else colors.textDim)
                        if (moving && file.size <= 0) LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) else {
                            val progress = if (file.finished && !file.skipped) 1f else if (file.size <= 0) 0f else (file.bytes.toFloat() / file.size).coerceIn(0f, 1f)
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = colors.g1, trackColor = colors.stroke)
                        }
                    }
                }
            }
        }
        if (done) extra()
        if (failed) SoftButton("تلاش دوباره", retry, Modifier.fillMaxWidth())
        GradientButton(if (done) "تمام شد" else if (failed) "بازگشت" else "لغو انتقال", onBack, Modifier.fillMaxWidth())
    }
}

private data class RadarPeer(val name: String, val lan: ReceiverRadar.Receiver? = null, val bluetooth: String? = null)

@Composable
fun SendScreen(
    items: List<PickItem>, data: ByteArray?, cameraGranted: Boolean, onNeedCamera: () -> Unit,
    onBack: () -> Unit
) {
    val colors = pal
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    KeepScreenOn()
    var nearby by remember { mutableStateOf(emptyList<ReceiverRadar.Receiver>()) }
    var target by remember { mutableStateOf<RadarPeer?>(null) }
    var typedCode by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf(false) }
    var scanAgain by remember { mutableIntStateOf(0) }
    var radioTick by remember { mutableIntStateOf(0) }
    var legacyWarning by remember { mutableStateOf(false) }
    val waiting = P2P.phase == P2P.Phase.IDLE
    val btReady = radioTick.let { P2P.btReady(context) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { radioTick++ }
    val enable = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { radioTick++ }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { radioTick++ }
    DisposableEffect(waiting, scanAgain, btReady) {
        val search = if (waiting) ReceiverRadar.discover(context) { nearby = it } else null
        if (waiting && btReady) runCatching { BtNearby.start(context) }
        onDispose {
            search?.close()
            BtNearby.stop(context)
        }
    }
    LaunchedEffect(Unit) { P2P.readyForScreen() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 12.dp)) {
        HeroHeader("ارسال", "اسکن و اتصال به گوشی دریافت‌کننده", onBack)
        if (waiting) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Box(Modifier.fillMaxWidth().height(290.dp).guideAnchor("send-camera").clip(RoundedCornerShape(28.dp)).background(if (cameraGranted) Color.Black else colors.card), contentAlignment = Alignment.Center) {
                        if (cameraGranted) {
                            QrScanner { text ->
                                val wire = P2P.Wire.parse(text)
                                scanError = wire == null
                                wire != null && P2P.startSend(context, items, data, wire = wire)
                            }
                            ScanFrameOverlay()
                            Text("QR گیرنده را در کادر بگیرید", color = Color.White, style = Ty.smallM,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(CircleShape).background(Color.Black.copy(alpha = .62f)).padding(horizontal = 14.dp, vertical = 7.dp))
                        } else Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("اسکن QR", style = Ty.h2, color = colors.text)
                            Text("QR روی گوشی گیرنده نمایش داده می‌شود.", style = Ty.small, color = colors.textDim)
                            SoftButton("فعال کردن دوربین", onNeedCamera)
                        }
                    }
                    if (scanError) Text("این QR برای دریافت در Phone Backup نیست.", style = Ty.small, color = colors.warn)
                }
                item {
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().guideAnchor("send-radar").padding(15.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("رادار گیرنده‌ها", style = Ty.h2, color = colors.text)
                            Text("اگر QR در دسترس نیست، گوشی گیرنده را انتخاب کنید.", style = Ty.small, color = colors.textDim)
                            Radar(Modifier.size(126.dp), blips = nearby.map { it.name } + BtNearby.devices.map { it.name }) { LogoTile(42.dp) }
                            if (nearby.isEmpty() && (!btReady || BtNearby.devices.isEmpty())) Text("در جستجوی گوشی‌های نزدیک…", style = Ty.small, color = colors.textDim)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SoftButton("جستجوی دوباره", { nearby = emptyList(); scanAgain++ }, compact = true)
                                if (!btReady) SoftButton("بلوتوث", {
                                if (!P2P.btGranted(context)) {
                                    val needed = P2P.btPermissions().filterNot { context.needsPermissionSettings(it) || ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }.toTypedArray()
                                    if (needed.isEmpty()) context.openPermissionSettings() else { context.recordPermissions(needed); permissions.launch(needed) }
                                }
                                    else if (P2P.btAdapter(context) != null) runCatching { enable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                                }, compact = true)
                            }
                            if (nearby.isEmpty()) SoftButton("تنظیمات Wi-Fi", {
                                runCatching { context.startActivity(Intent(android.provider.Settings.Panel.ACTION_WIFI)) }
                            }, compact = true)
                            if (legacyWarning) Text("گیرنده باید Phone Backup را در حالت دریافت باز نگه دارد.", style = Ty.small, color = colors.textDim)
                        }
                    }
                }
                items(nearby.size, key = { index -> nearby[index].address + ":" + nearby[index].port }) { index ->
                    val device = nearby[index]
                    SoftButton("${device.name}  ·  Wi‑Fi", { target = RadarPeer(device.name, lan = device); typedCode = "" }, Modifier.fillMaxWidth())
                }
                if (btReady) items(BtNearby.devices.size, key = { index -> BtNearby.devices[index].address }) { index ->
                    val device = BtNearby.devices[index]
                    SoftButton("${device.name}  ·  بلوتوث", { target = RadarPeer(device.name, bluetooth = device.address); typedCode = ""; legacyWarning = true }, Modifier.fillMaxWidth())
                }
            }
        } else TransferStatus(onBack, retry = { scope.launch { P2P.readyForScreen(); P2P.dismiss(); scanError = false } })
    }
    val peer = target
    if (peer != null) AlertDialog(
        onDismissRequest = { target = null }, title = { Text(peer.name) },
        text = {
            OutlinedTextField(typedCode, { typedCode = it.take(10) }, singleLine = true, label = { Text("کد ۸ نویسه‌ای گیرنده") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
        },
        confirmButton = {
            TextButton(enabled = P2P.validCode(typedCode), onClick = {
                val wire = peer.lan?.let { P2P.Wire(null, null, listOf(it.address), it.port, P2P.pairingCode(typedCode)) }
                if (P2P.startSend(context, items, data, wire, peer.bluetooth, typedCode)) target = null
            }) { Text("اتصال و ارسال") }
        }, dismissButton = { TextButton(onClick = { target = null }) { Text("انصراف") } }
    )
}

@Composable
fun ReceiveScreen(vm: MainViewModel, onBack: () -> Unit, onNeedNearby: () -> Unit) {
    val colors = pal
    val context = LocalContext.current
    KeepScreenOn()
    var radioTick by remember { mutableIntStateOf(0) }
    var restart by remember { mutableIntStateOf(0) }
    val nearbyGranted = radioTick.let { P2P.senderPermissions().all { ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED } }
    val btGranted = radioTick.let { P2P.btGranted(context) }
    val btReady = radioTick.let { P2P.btReady(context) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { radioTick++ }
    val enable = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { radioTick++ }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { radioTick++; P2P.refreshReceiverNetwork() }
    LaunchedEffect(restart) {
        P2P.readyForScreen()
        if (P2P.phase == P2P.Phase.IDLE || P2P.phase == P2P.Phase.FAILED) P2P.prepareReceiver(context)
    }
    LaunchedEffect(btReady, P2P.phase) {
        if (btReady && P2P.phase == P2P.Phase.WAITING) P2P.startBluetoothListener(context)
    }
    LaunchedEffect(nearbyGranted, P2P.phase) {
        if (nearbyGranted && P2P.phase == P2P.Phase.WAITING) P2P.prepareDirect(context)
    }
    val link = P2P.link
    val qr by produceState<android.graphics.Bitmap?>(null, link) {
        value = link?.let { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Transfer.qr(it, 512) } }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 12.dp)) {
        HeroHeader("دریافت", "نقطهٔ اتصال این گوشی", onBack)
        if (P2P.phase in setOf(P2P.Phase.PREPARING, P2P.Phase.WAITING, P2P.Phase.IDLE)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReceiveSearchTip(!LocalGuideVisible.current)
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().guideAnchor("receive-qr").padding(17.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("آمادهٔ دریافت", style = Ty.h2, color = colors.text)
                        Text(P2P.message, style = Ty.small, color = colors.textDim, textAlign = TextAlign.Center)
                        val bitmap = qr
                        if (bitmap != null && link != null) {
                            Image(bitmap.asImageBitmap(), "QR گوشی گیرنده", Modifier.size(207.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(9.dp))
                        } else if (P2P.phase == P2P.Phase.PREPARING) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (P2P.ssidShown.isNotEmpty()) Text(P2P.ssidShown, style = Ty.small, color = colors.textDim, maxLines = 1)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("کد اتصال رادار", style = Ty.small, color = colors.textDim)
                            Text(P2P.codeShown, style = Ty.h2, color = colors.g1)
                        }
                    }
                }
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().guideAnchor("receive-paths").padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("مسیرهای اتصال", style = Ty.bodyM, color = colors.text)
                        Text("مسیر Wi‑Fi موجود و اتصال مستقیم آماده می‌شوند؛ برای روشن کردن رادیو یا اتصال به نقطهٔ دسترسی، ممکن است اندروید تأیید بخواهد.", style = Ty.small, color = colors.textDim)
                        if (!nearbyGranted) SoftButton("اجازهٔ دستگاه‌های نزدیک", onNeedNearby, Modifier.fillMaxWidth(), compact = true)
                        if (link == null || P2P.ssidShown.isEmpty()) SoftButton("تنظیمات Wi‑Fi", {
                            runCatching { context.startActivity(Intent(android.provider.Settings.Panel.ACTION_WIFI)) }
                        }, Modifier.fillMaxWidth(), compact = true)
                        if (P2P.btAdapter(context) != null) SoftButton(if (btReady) "قابل مشاهده شدن در بلوتوث" else "آماده‌سازی بلوتوث", {
                            when {
                                !btGranted -> {
                                    val needed = P2P.btPermissions().filterNot { context.needsPermissionSettings(it) || ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }.toTypedArray()
                                    if (needed.isEmpty()) context.openPermissionSettings() else { context.recordPermissions(needed); permissions.launch(needed) }
                                }
                                !btReady -> runCatching { enable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                                else -> P2P.requestDiscoverable(context)
                            }
                        }, Modifier.fillMaxWidth(), compact = true)
                        SoftButton("آماده‌سازی دوباره", { P2P.cancel(); restart++ }, Modifier.fillMaxWidth(), compact = true)
                    }
                }
            }
        } else TransferStatus(onBack, retry = { restart++ }) {
            if (P2P.doneFiles > P2P.failedFiles) Text(P2P.savedNote, style = Ty.small, color = colors.textDim)
            P2P.receivedData?.let { backup ->
                SoftButton("بازیابی اطلاعات دریافت‌شده", { vm.acceptReceived(backup); onBack() }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** Camera preview that decodes QR codes with ZXing (no Google services needed). Reports the first code only once. */
@Composable
fun QrScanner(onResult: (String) -> Boolean) {
    val owner = LocalLifecycleOwner.current
    val callback by rememberUpdatedState(onResult)
    val executor = remember { Executors.newSingleThreadExecutor() }
    val fired = remember { AtomicBoolean(false) }
    val disposed = remember { AtomicBoolean(false) }
    val reader = remember {
        MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
        }
    }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            disposed.set(true)
            runCatching { provider?.unbindAll() }
            executor.shutdown()
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { c ->
            val pv = PreviewView(c)
            val fut = ProcessCameraProvider.getInstance(c)
            fut.addListener({
                if (disposed.get()) return@addListener
                try {
                    val cp = fut.get()
                    provider = cp
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
                    val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    var lastFrame = 0L
                    analysis.setAnalyzer(executor) { img: ImageProxy ->
                        try {
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (!fired.get() && now - lastFrame >= 150) {
                                lastFrame = now
                                val plane = img.planes[0]
                                val buf = plane.buffer
                                val data = ByteArray(buf.remaining())
                                buf.get(data)
                                val src = PlanarYUVLuminanceSource(data, plane.rowStride, img.height, 0, 0, img.width, img.height, false)
                                val res = try { reader.decodeWithState(BinaryBitmap(HybridBinarizer(src))) } catch (_: NotFoundException) { null }
                                if (res != null && fired.compareAndSet(false, true)) {
                                    pv.post { if (!disposed.get() && !callback(res.text)) fired.set(false) }
                                }
                            }
                        } catch (_: Exception) {
                        } finally {
                            reader.reset()
                            img.close()
                        }
                    }
                    cp.unbindAll()
                    cp.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) { }
            }, ContextCompat.getMainExecutor(c))
            pv
        }
    )
}


@Composable
private fun ScanFrameOverlay() {
    val p = pal
    val t by rememberInfiniteTransition(label = "scanLine").animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Reverse), label = "scanLineT")
    Canvas(Modifier.fillMaxSize()) {
        val side = size.minDimension * 0.66f
        val tl = Offset((size.width - side) / 2, (size.height - side) / 2)
        val len = side * 0.18f
        val w = 7f
        val c = p.g1
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(c, Offset(x, y), Offset(x + dx * len, y), w, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(c, Offset(x, y), Offset(x, y + dy * len), w, androidx.compose.ui.graphics.StrokeCap.Round)
        }
        corner(tl.x, tl.y, 1f, 1f)
        corner(tl.x + side, tl.y, -1f, 1f)
        corner(tl.x, tl.y + side, 1f, -1f)
        corner(tl.x + side, tl.y + side, -1f, -1f)
        val y = tl.y + side * t
        drawLine(
            androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, c, Color.Transparent), tl.x, tl.x + side),
            Offset(tl.x + 8f, y), Offset(tl.x + side - 8f, y), 5f, androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}
