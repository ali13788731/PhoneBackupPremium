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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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

/** Four animated steps (prepare → connect → transfer → done) so the person always knows where the transfer is. */
@Composable
private fun PhaseSteps(modifier: Modifier = Modifier) {
    val p = pal
    val idx = when (P2P.phase) {
        P2P.Phase.IDLE, P2P.Phase.PREPARING -> 0
        P2P.Phase.WAITING, P2P.Phase.CONNECTING -> 1
        P2P.Phase.TRANSFERRING -> 2
        P2P.Phase.DONE -> 3
        P2P.Phase.FAILED -> 1
    }
    val failed = P2P.phase == P2P.Phase.FAILED
    val labels = listOf("آماده‌سازی", "اتصال", "انتقال", "پایان")
    Row(modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { i, t ->
            val on = i <= idx
            val c by androidx.compose.animation.animateColorAsState(
                if (failed && i == idx) p.danger else if (on) p.g1 else p.stroke, androidx.compose.animation.core.tween(300), label = "stepC"
            )
            val sc by androidx.compose.animation.core.animateFloatAsState(if (i == idx) 1.18f else 1f, androidx.compose.animation.core.spring(0.5f, 400f), label = "stepS")
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(24.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                    if (i < idx || (i == idx && P2P.phase == P2P.Phase.DONE)) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    else Text((i + 1).fa(), style = Ty.small.copy(fontSize = 11.sp, lineHeight = 13.sp), color = if (on) Color.White else p.textDim)
                }
                Text(t, style = Ty.small.copy(fontSize = 10.sp, lineHeight = 13.sp), color = if (on) p.text else p.textDim, maxLines = 1, softWrap = false)
            }
            if (i < labels.lastIndex) {
                val lc by androidx.compose.animation.animateColorAsState(if (i < idx) p.g1 else p.stroke, androidx.compose.animation.core.tween(300), label = "lineC")
                Box(Modifier.weight(1f).height(3.dp).padding(horizontal = 4.dp).clip(RoundedCornerShape(2.dp)).background(lc))
            }
        }
    }
}

/** Ring + speed + counters while files are moving (shared by sender and receiver). */
@Composable
private fun TransferProgress() {
    val p = pal
    RingProgress(P2P.progress, Modifier.size(200.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(P2P.progress * 100).toInt().fa()}٪", style = Ty.big, color = p.text)
            Text(if (P2P.speed > 0) formatSize(P2P.speed) + "/s" else "…", style = Ty.small, color = p.textDim)
        }
    }
    Spacer(Modifier.height(16.dp))
    Text("${P2P.doneFiles.fa()} از ${P2P.totalFiles.fa()} مورد • ${formatSize(P2P.doneBytes)} از ${formatSize(P2P.totalBytes)}", style = Ty.bodyM, color = p.text)
    Spacer(Modifier.height(4.dp))
    Text(P2P.current, style = Ty.small, color = p.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(12.dp))
    ShimmerBar(P2P.progress, Modifier.fillMaxWidth())
}

@Composable
private fun ResultBlock(onDone: () -> Unit, ok: Boolean, extra: @Composable () -> Unit = {}) {
    val p = pal
    ResultMark(ok, Modifier.size(96.dp))
    Spacer(Modifier.height(14.dp))
    Text(P2P.message, style = Ty.h2, color = p.text, textAlign = TextAlign.Center)
    if (P2P.failedFiles > 0) Text("${P2P.failedFiles.fa()} فایل خوانده نشد و رد شد.", style = Ty.small, color = p.warn)
    extra()
    Spacer(Modifier.height(18.dp))
    GradientButton(if (ok) "پایان" else "بازگشت", onDone, Modifier.fillMaxWidth())
}

// ===================================================================================== sender screen

@Composable
fun SendScreen(onBack: () -> Unit) {
    val p = pal
    KeepScreenOn()
    val back = { P2P.cancel(); P2P.dismiss(); onBack() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        HeroHeader("ارسال", "به گوشی دیگر", back)
        PhaseSteps()
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (P2P.phase) {
                P2P.Phase.PREPARING, P2P.Phase.IDLE -> {
                    Spacer(Modifier.height(40.dp))
                    Radar(Modifier.size(240.dp)) { LogoTile(84.dp) }
                    Spacer(Modifier.height(20.dp))
                    Text(P2P.message.ifEmpty { "در حال آماده‌سازی…" }, style = Ty.bodyM, color = p.text, textAlign = TextAlign.Center)
                }
                P2P.Phase.WAITING, P2P.Phase.CONNECTING -> {
                    Text("QR من را اسکن کنید", style = Ty.h2, color = p.text)
                    Spacer(Modifier.height(4.dp))
                    Text(P2P.message, style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    val link = P2P.link
                    Radar(Modifier.size(300.dp)) {
                        if (link != null) {
                            val bmp = remember(link) { Transfer.qr(link, 600) }
                            Image(bmp.asImageBitmap(), null, Modifier.size(210.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(8.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (P2P.ssidShown.isNotEmpty()) Text("شبکه: ${P2P.ssidShown}", style = Ty.bodyM, color = p.text)
                            Text("کد: ${P2P.codeShown}", style = Ty.bodyM, color = p.g1)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (P2P.peerConnected) "گوشی دیگر وصل شد…" else "در حال جستجوی گیرنده…",
                                style = Ty.small, color = p.textDim
                            )
                            val bctx = LocalContext.current
                            if (P2P.btReady(bctx)) {
                                Spacer(Modifier.height(8.dp))
                                Text("با بلوتوث هم می‌شود وصل شد: در گوشی دیگر «جستجوی بلوتوثی» را بزنید، این گوشی را انتخاب کنید و کد بالا را وارد کنید.", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(8.dp))
                                SoftButton("دیده‌شدن در بلوتوث (۵ دقیقه)", { P2P.requestDiscoverable(bctx) }, compact = true)
                            } else {
                                Spacer(Modifier.height(6.dp))
                                Text("برای اتصال بلوتوثی، بلوتوث را روشن کنید و مجوز «دستگاه‌های نزدیک» را بدهید؛ سپس دوباره «ارسال» را بزنید.", style = Ty.small, color = p.warn, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    SoftButton("لغو", back, Modifier.fillMaxWidth())
                }
                P2P.Phase.TRANSFERRING -> {
                    Spacer(Modifier.height(24.dp))
                    TransferProgress()
                    Spacer(Modifier.height(18.dp))
                    SoftButton("لغو", back, Modifier.fillMaxWidth())
                }
                P2P.Phase.DONE -> { Spacer(Modifier.height(40.dp)); ResultBlock(back, true) }
                P2P.Phase.FAILED -> { Spacer(Modifier.height(40.dp)); ResultBlock(back, false) }
            }
            Spacer(Modifier.height(navBottom() + 28.dp))
        }
    }
}

// =================================================================================== receiver screen

@Composable
fun ReceiveScreen(vm: MainViewModel, cameraGranted: Boolean, onNeedCamera: () -> Unit, onBack: () -> Unit) {
    val p = pal
    val ctx = LocalContext.current
    KeepScreenOn()
    var manual by remember { mutableStateOf(false) }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    var bt by remember { mutableStateOf(false) }
    val back = { P2P.cancel(); P2P.dismiss(); onBack() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        HeroHeader("دریافت", "از گوشی دیگر", back)
        PhaseSteps()
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (if (bt && P2P.phase == P2P.Phase.IDLE) null else P2P.phase) {
                null -> BtReceivePane(onExit = { bt = false })
                P2P.Phase.IDLE -> {
                    Text("QR گوشی فرستنده را اسکن کنید", style = Ty.h2, color = p.text)
                    Spacer(Modifier.height(4.dp))
                    Text("در گوشی دیگر «ارسال» را بزنید، فایل‌ها را انتخاب کنید و QR نمایش‌داده‌شده را اینجا اسکن کنید.", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    if (!manual) {
                        if (cameraGranted) {
                            Box(Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(28.dp)).background(Color.Black)) {
                                QrScanner { text ->
                                    val w = P2P.Wire.parse(text)
                                    if (w != null) { P2P.startReceive(ctx, w); true } else { bad = true; false }
                                }
                                ScanFrameOverlay()
                            }
                            if (bad) Text("این QR مربوط به Phone Backup نیست.", style = Ty.small, color = p.warn)
                        } else {
                            AppCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "برای اسکن QR به دوربین نیاز داریم. تصویر دوربین فقط روی صفحه تحلیل می‌شود تا QR خوانده شود؛ هیچ عکسی ذخیره یا ارسال نمی‌شود.",
                                        style = Ty.body, color = p.text, textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    GradientButton("اجازه‌ی دوربین", onNeedCamera, Modifier.fillMaxWidth())
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SoftButton("ورود دستی (هر دو گوشی به یک Wi-Fi)", { manual = true }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        SoftButton("جستجوی بلوتوثی با رادار", { bt = true }, Modifier.fillMaxWidth())
                    } else {
                        OutlinedTextField(host, { host = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("آدرس گوشی فرستنده") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(port, { port = it.filter { c -> c.isDigit() }.take(5) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("درگاه") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(code, { code = it.take(12) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("کد ۸ نویسه‌ای") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                        Spacer(Modifier.height(12.dp))
                        GradientButton("اتصال", {
                            val w = P2P.Wire.parse("pbp://t?s=&k=&h=${host.trim()}&p=${port.trim()}&c=${code.trim().uppercase()}")
                            if (w != null) P2P.startReceive(ctx, w) else bad = true
                        }, Modifier.fillMaxWidth())
                        if (bad) Text("آدرس، درگاه یا کد درست نیست.", style = Ty.small, color = p.warn)
                        Spacer(Modifier.height(8.dp))
                        SoftButton("بازگشت به اسکن QR", { manual = false; bad = false }, Modifier.fillMaxWidth())
                    }
                }
                P2P.Phase.PREPARING, P2P.Phase.WAITING, P2P.Phase.CONNECTING -> {
                    Spacer(Modifier.height(40.dp))
                    Radar(Modifier.size(240.dp)) { LogoTile(84.dp) }
                    Spacer(Modifier.height(20.dp))
                    Text(P2P.message, style = Ty.bodyM, color = p.text, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    SoftButton("لغو", back, Modifier.fillMaxWidth())
                }
                P2P.Phase.TRANSFERRING -> {
                    Spacer(Modifier.height(24.dp))
                    TransferProgress()
                    Spacer(Modifier.height(18.dp))
                    SoftButton("لغو", back, Modifier.fillMaxWidth())
                }
                P2P.Phase.DONE -> {
                    Spacer(Modifier.height(30.dp))
                    val data = P2P.receivedData
                    ResultBlock({ P2P.dismiss(); onBack() }, true) {
                        Spacer(Modifier.height(6.dp))
                        Text(P2P.savedNote, style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                        if (data != null) {
                            Spacer(Modifier.height(12.dp))
                            GradientButton("بازیابی مخاطبین / تماس‌ها / پیامک‌های دریافت‌شده", {
                                vm.acceptReceived(data); P2P.receivedData = null; P2P.dismiss(); onBack()
                            }, Modifier.fillMaxWidth())
                        }
                    }
                }
                P2P.Phase.FAILED -> { Spacer(Modifier.height(40.dp)); ResultBlock({ P2P.dismiss() }, false) }
            }
            Spacer(Modifier.height(navBottom() + 28.dp))
        }
    }
}

// ============================================================================================ scanner

/** Camera preview that decodes QR codes with ZXing (no Google services needed). Reports the first code only once. */
@Composable
fun QrScanner(onResult: (String) -> Boolean) {
    val owner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val fired = remember { AtomicBoolean(false) }
    val reader = remember {
        MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE), DecodeHintType.TRY_HARDER to true))
        }
    }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    DisposableEffect(Unit) {
        onDispose {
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
                try {
                    val cp = fut.get()
                    provider = cp
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
                    val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    analysis.setAnalyzer(executor) { img: ImageProxy ->
                        try {
                            if (!fired.get()) {
                                val plane = img.planes[0]
                                val buf = plane.buffer
                                val data = ByteArray(buf.remaining())
                                buf.get(data)
                                val src = PlanarYUVLuminanceSource(data, plane.rowStride, img.height, 0, 0, img.width, img.height, false)
                                val res = try { reader.decodeWithState(BinaryBitmap(HybridBinarizer(src))) } catch (_: NotFoundException) { null }
                                if (res != null && fired.compareAndSet(false, true)) {
                                    pv.post { if (!onResult(res.text)) fired.set(false) }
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


// ================================================================================ Bluetooth radar (receiver)

@Composable
private fun BtReceivePane(onExit: () -> Unit) {
    val p = pal
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    var picked by remember { mutableStateOf<BtNearby.Dev?>(null) }
    var code by remember { mutableStateOf("") }
    val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { tick++ }
    val enableLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { tick++ }
    val ready = run { tick.hashCode(); P2P.btReady(ctx) }
    val granted = run { tick.hashCode(); P2P.btGranted(ctx) }
    androidx.compose.runtime.DisposableEffect(ready) {
        if (ready) BtNearby.start(ctx)
        onDispose { BtNearby.stop(ctx) }
    }

    Text("رادار بلوتوث", style = Ty.h2, color = p.text)
    Spacer(Modifier.height(4.dp))
    Text("در گوشی فرستنده «ارسال» را بزنید و «دیده‌شدن در بلوتوث» را فعال کنید؛ آن گوشی اینجا روی رادار پیدا می‌شود.", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    when {
        !granted -> AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("برای پیداکردن گوشی‌های اطراف، اندروید مجوز «دستگاه‌های نزدیک» را می‌خواهد. موقعیت مکانی شما خوانده نمی‌شود.", style = Ty.body, color = p.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                GradientButton("اعطای مجوز", { permLauncher.launch(P2P.btPermissions()) }, Modifier.fillMaxWidth())
            }
        }
        !ready -> AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("بلوتوث خاموش است.", style = Ty.body, color = p.text)
                Spacer(Modifier.height(12.dp))
                GradientButton("روشن کردن بلوتوث", { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }, Modifier.fillMaxWidth())
            }
        }
        else -> {
            Radar(Modifier.size(260.dp), blips = BtNearby.devices.map { it.name }) { LogoTile(64.dp) }
            Spacer(Modifier.height(8.dp))
            Text(
                if (BtNearby.scanning) "در حال جستجو… ${BtNearby.devices.size.fa()} دستگاه" else "${BtNearby.devices.size.fa()} دستگاه پیدا شد",
                style = Ty.smallM, color = p.textDim
            )
            Spacer(Modifier.height(8.dp))
            BtNearby.devices.forEach { d ->
                AppCard(Modifier.fillMaxWidth().padding(vertical = 3.dp), onClick = { picked = d; code = "" }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, style = Ty.bodyM, color = p.text, maxLines = 1)
                            Text(d.address, style = Ty.small, color = p.textDim)
                        }
                        if (d.paired) Text("جفت‌شده", style = Ty.small, color = p.g1)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SoftButton("جستجوی دوباره", { BtNearby.start(ctx) }, Modifier.fillMaxWidth(), compact = true)
        }
    }
    Spacer(Modifier.height(10.dp))
    SoftButton("بازگشت", onExit, Modifier.fillMaxWidth())

    picked?.let { d ->
        AppDialog(onDismiss = { picked = null }) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("اتصال به ${d.name}", style = Ty.h2, color = p.text)
                Spacer(Modifier.height(8.dp))
                Text("کد ۸ نویسه‌ای را که روی صفحه‌ی گوشی فرستنده است وارد کنید.", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(code, { code = it.take(12) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("کد") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                Spacer(Modifier.height(12.dp))
                GradientButton("اتصال", { P2P.startReceiveBt(ctx, d.address, code); picked = null }, Modifier.fillMaxWidth())
            }
        }
    }
}


/** Corner brackets + a moving scan line over the camera picture, so it is clear where to hold the QR code. */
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
