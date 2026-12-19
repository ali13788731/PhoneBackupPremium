package com.example.phonebackuppro

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.absoluteOffset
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
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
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

@Composable
private fun RadarField(modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    val mint = Color(0xFF79E4C4)
    val moving = LocalSettings.current?.animations != false
    val sweep = if (moving) rememberInfiniteTransition(label = "radar").animateFloat(
        0f, 360f, infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart), label = "sweep"
    ) else null
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(Brush.radialGradient(listOf(Color(0xFF17463F), Color(0xFF0B2027)))), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * .43f
            for (ring in 1..4) drawCircle(mint.copy(alpha = .22f), radius * ring / 4f, style = Stroke(1.dp.toPx()))
            drawLine(mint.copy(alpha = .17f), center - Offset(radius, 0f), center + Offset(radius, 0f))
            drawLine(mint.copy(alpha = .17f), center - Offset(0f, radius), center + Offset(0f, radius))
            rotateDraw(sweep?.value ?: 0f, center) {
                for (slice in 0..15) drawArc(mint.copy(alpha = .29f * (slice + 1) / 16), -80f + slice * 5f, 5.1f, true,
                    topLeft = center - Offset(radius, radius), size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2))
                drawLine(mint, center, center + Offset(radius, 0f), 1.5.dp.toPx())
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
    val language = LocalLanguage.current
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
                val title = when {
                    done && P2P.failedFiles > 0 -> language.text("انتقال با موارد ردشده پایان یافت", "Transfer ended with skipped files")
                    language == AppLanguage.PERSIAN -> P2P.message
                    done -> "Transfer complete"
                    failed -> "Transfer interrupted"
                    active -> "Transferring files"
                    else -> "Connecting…"
                }
                Text(title, style = Ty.h2, color = colors.text)
                if (failed && language == AppLanguage.ENGLISH) Text("Check the pairing code, Wi‑Fi and whether the other phone is still open.", style = Ty.small, color = colors.textDim)
                if (active || done || failed && P2P.totalFiles > 0) {
                    val seconds = if (active && P2P.speed > 0) (P2P.totalBytes - P2P.doneBytes).coerceAtLeast(0) / P2P.speed else 0L
                    val count = language.text("${P2P.doneFiles.fa()} از ${P2P.totalFiles.fa()} مورد", "${P2P.doneFiles} of ${P2P.totalFiles} files")
                    Text("$count  ·  ${formatSize(P2P.doneBytes, language)} / ${formatSize(P2P.totalBytes, language)}", style = Ty.smallM, color = colors.textDim)
                    if (active && P2P.speed > 0) Text("${formatSize(P2P.speed, language)}/s  ·  " + language.text("حدود ${seconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().fa()} ثانیه مانده", "About $seconds s left"), style = Ty.small, color = colors.textDim)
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
                    file.skipped -> language.text("رد شد", "Skipped")
                    file.finished -> language.text("کامل شد", "Complete")
                    failed -> language.text("ناتمام", "Incomplete")
                    moving -> language.text("در حال انتقال", "Transferring")
                    else -> language.text("در صف", "Queued")
                }
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(file.name, style = Ty.bodyM, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$status  ·  ${formatSize(file.bytes, language)} / ${formatSize(file.size, language)}", style = Ty.small, color = if (file.skipped) colors.warn else colors.textDim)
                        if (moving && file.size <= 0) LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) else {
                            val progress = if (file.finished && !file.skipped) 1f else if (file.size <= 0) 0f else (file.bytes.toFloat() / file.size).coerceIn(0f, 1f)
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = colors.g1, trackColor = colors.stroke)
                        }
                    }
                }
            }
        }
        if (done) extra()
        if (failed) SoftButton(language.text("تلاش دوباره", "Try again"), retry, Modifier.fillMaxWidth())
        GradientButton(if (done) language.text("تمام شد", "Done") else if (failed) language.text("بازگشت", "Back") else language.text("لغو انتقال", "Cancel transfer"), onBack, Modifier.fillMaxWidth())
    }
}

private data class RadarPeer(val name: String, val lan: ReceiverRadar.Receiver? = null, val bluetooth: String? = null) {
    val id get() = lan?.let { "wifi:${it.address}:${it.port}" } ?: "bt:$bluetooth"
}

@Composable
private fun PeerRadar(peers: List<RadarPeer>, choose: (RadarPeer) -> Unit) {
    val positions = listOf(.27f to .23f, .73f to .23f, .82f to .53f, .72f to .8f, .28f to .8f, .18f to .53f)
    val slots = remember(peers) {
        val used = arrayOfNulls<RadarPeer>(positions.size)
        peers.sortedBy { it.id }.take(used.size).forEach { peer ->
            val start = Math.floorMod(peer.id.hashCode(), used.size)
            val slot = (used.indices).map { (start + it) % used.size }.first { used[it] == null }
            used[slot] = peer
        }
        used
    }
    val textColor = Color(0xFFDAFFF5)
    RadarField(Modifier.fillMaxWidth().heightIn(min = 264.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(264.dp), contentAlignment = Alignment.Center) {
            LogoTile(48.dp)
            val chipWidth = minOf(maxWidth * .30f, 112.dp)
            slots.forEachIndexed { index, peer ->
                if (peer != null) androidx.compose.runtime.key(peer.id) {
                    val (horizontal, vertical) = positions[index]
                    val shape = RoundedCornerShape(14.dp)
                    Column(Modifier.align(AbsoluteAlignment.TopLeft)
                        .absoluteOffset(maxWidth * horizontal - chipWidth / 2, maxHeight * vertical - 24.dp)
                        .width(chipWidth).heightIn(min = 48.dp).clip(shape).background(Color(0xFF163B3C))
                        .border(1.dp, Color(0xFF4D9F8F), shape).bounceClick { choose(peer) }.padding(horizontal = 5.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(if (peer.lan != null) Icons.Rounded.Wifi else Icons.Rounded.Bluetooth, null, tint = textColor, modifier = Modifier.size(15.dp))
                        Text(peer.name, style = Ty.smallM, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun SendScreen(
    items: List<PickItem>, data: ByteArray?, cameraGranted: Boolean, onNeedCamera: () -> Unit,
    onBack: () -> Unit
) {
    val colors = pal
    val language = LocalLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    KeepScreenOn()
    var nearby by remember { mutableStateOf(emptyList<ReceiverRadar.Receiver>()) }
    var target by remember { mutableStateOf<RadarPeer?>(null) }
    var typedCode by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf(false) }
    var scanAgain by remember { mutableIntStateOf(0) }
    var radioTick by remember { mutableIntStateOf(0) }
    var showScanner by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val waiting = P2P.phase == P2P.Phase.IDLE
    val btReady = radioTick.let { P2P.btReady(context) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { radioTick++ }
    val enable = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { radioTick++ }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { radioTick++ }
    DisposableEffect(waiting, scanAgain) {
        nearby = emptyList()
        val search = if (waiting) ReceiverRadar.discover(context) { nearby = it } else null
        onDispose { search?.close() }
    }
    DisposableEffect(waiting, scanAgain, btReady) {
        if (waiting && btReady) runCatching { BtNearby.start(context) }
        onDispose { BtNearby.stop(context) }
    }
    LaunchedEffect(Unit) { P2P.readyForScreen() }
    val peers = (nearby.map { RadarPeer(it.name, lan = it) } +
        (if (btReady) BtNearby.devices.map { RadarPeer(it.name, bluetooth = it.address) } else emptyList())).distinctBy { it.id }
    val choose: (RadarPeer) -> Unit = { target = it; typedCode = "" }
    fun enableBluetooth() {
        if (!P2P.btGranted(context)) {
            val needed = P2P.btPermissions().filterNot { context.needsPermissionSettings(it) || ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }.toTypedArray()
            if (needed.isEmpty()) context.openPermissionSettings() else { context.recordPermissions(needed); permissions.launch(needed) }
        } else if (P2P.btAdapter(context) != null) runCatching { enable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 12.dp)) {
        HeroHeader(language.text("ارسال", "Send files"), language.text("یک گیرنده انتخاب کنید", "Choose a receiving phone"), onBack)
        if (waiting) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().guideAnchor("send-radar").padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(language.text("رادار گیرنده‌ها", "Receiver radar"), style = Ty.h2, color = colors.text)
                            PeerRadar(peers, choose)
                            Text(if (peers.isEmpty()) language.text("در حال جستجو… در گوشی مقصد «دریافت» را باز بگذارید.", "Searching… Keep Receive open on the other phone.")
                                else language.text("روی نام گوشی مقصد بزنید. جای نشان‌ها بیانگر فاصله یا جهت نیست.", "Tap the receiving phone. Positions do not indicate distance or direction."), style = Ty.small, color = colors.textDim)
                            if (peers.any { it.bluetooth != null }) Text(language.text("نشان بلوتوث لزوماً به معنی آمادگی برای دریافت نیست.", "Bluetooth devices may not be running Receive."), style = Ty.small, color = colors.textDim)
                            SoftButton(language.text("جستجوی دوباره", "Scan again"), { nearby = emptyList(); scanAgain++ }, Modifier.fillMaxWidth(), compact = true)
                            if (!btReady && P2P.btAdapter(context) != null) SoftButton(language.text("فعال کردن بلوتوث", "Enable Bluetooth"), ::enableBluetooth, Modifier.fillMaxWidth(), icon = Icons.Rounded.Bluetooth, compact = true)
                            if (nearby.isEmpty()) SoftButton(language.text("تنظیمات Wi‑Fi", "Wi‑Fi settings"), {
                                runCatching { context.startActivity(Intent(android.provider.Settings.Panel.ACTION_WIFI)) }
                            }, Modifier.fillMaxWidth(), compact = true)
                        }
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().guideAnchor("send-camera"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradientButton(if (showScanner) language.text("بستن اسکنر", "Close scanner") else language.text("اسکن QR گیرنده", "Scan receiver QR"),
                            { showScanner = !showScanner; scanError = false; if (showScanner) scope.launch { listState.animateScrollToItem(1) } },
                            Modifier.fillMaxWidth(), icon = Icons.Rounded.QrCodeScanner)
                        AnimatedVisibility(showScanner, enter = fadeIn(), exit = fadeOut()) {
                            Box(Modifier.fillMaxWidth().height(if (cameraGranted) 264.dp else 120.dp).clip(RoundedCornerShape(24.dp))
                                .background(if (cameraGranted) Color(0xFF0B2027) else colors.card), contentAlignment = Alignment.Center) {
                                if (cameraGranted) {
                                    if (showScanner) QrScanner { text ->
                                        val wire = P2P.Wire.parse(text)
                                        scanError = wire == null
                                        wire != null && P2P.startSend(context, items, data, wire = wire)
                                    }
                                    ScanFrameOverlay()
                                } else SoftButton(language.text("فعال کردن دوربین", "Enable camera"), onNeedCamera)
                            }
                        }
                        if (showScanner && scanError) Text(language.text("این QR برای دریافت در Phone Backup نیست.", "This isn’t a Phone Backup receiver QR."), style = Ty.small, color = colors.warn)
                    }
                }
                items(peers.size, key = { peers[it].id }) { index ->
                    val peer = peers[index]
                    AppCard(Modifier.fillMaxWidth(), onClick = { choose(peer) }) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (peer.lan != null) Icons.Rounded.Wifi else Icons.Rounded.Bluetooth, null, tint = colors.g1)
                            Text(peer.name, Modifier.weight(1f), style = Ty.bodyM, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(language.text("اتصال", "Pair"), style = Ty.smallM, color = colors.g1)
                        }
                    }
                }
            }
        } else TransferStatus(onBack, retry = { scope.launch { P2P.readyForScreen(); P2P.dismiss(); scanError = false } })
    }
    val peer = target
    if (peer != null) AlertDialog(
        onDismissRequest = { target = null }, title = { Text(peer.name) },
        text = {
            OutlinedTextField(typedCode, { typedCode = it.take(10) }, singleLine = true, label = { Text(language.text("کد ۸ نویسه‌ای گیرنده", "Receiver’s 8-character code")) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
        },
        confirmButton = {
            TextButton(enabled = P2P.validCode(typedCode), onClick = {
                val wire = peer.lan?.let { P2P.Wire(null, null, listOf(it.address), it.port, P2P.pairingCode(typedCode)) }
                if (P2P.startSend(context, items, data, wire, peer.bluetooth, typedCode)) target = null
            }) { Text(language.text("اتصال و ارسال", "Pair and send")) }
        }, dismissButton = { TextButton(onClick = { target = null }) { Text(language.text("انصراف", "Cancel")) } }
    )
}

@Composable
fun ReceiveScreen(vm: MainViewModel, onBack: () -> Unit, onNeedNearby: () -> Unit) {
    val colors = pal
    val language = LocalLanguage.current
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
        HeroHeader(language.text("دریافت", "Receive files"), language.text("این صفحه را باز نگه دارید", "Keep this screen open"), onBack)
        if (P2P.phase in setOf(P2P.Phase.PREPARING, P2P.Phase.WAITING, P2P.Phase.IDLE)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReceiveSearchTip(!LocalGuideVisible.current)
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().guideAnchor("receive-qr").padding(17.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val ready = P2P.phase == P2P.Phase.WAITING
                        Text(if (ready) language.text("در انتظار فرستنده", "Waiting for sender") else language.text("در حال آماده‌سازی", "Preparing receiver"), style = Ty.h2, color = colors.text)
                        Text(if (link != null) language.text("فرستنده می‌تواند این QR را اسکن کند یا کد را پس از انتخاب گوشی وارد کند.", "The sender can scan this QR or enter the code after selecting your phone.")
                        else language.text("برای دریافت از رادار، فرستنده باید این گوشی را پیدا کند.", "For radar pairing, the sender needs to discover this phone."), style = Ty.small, color = colors.textDim, textAlign = TextAlign.Center)
                        val bitmap = qr
                        RadarField(Modifier.fillMaxWidth().height(246.dp)) {
                            if (bitmap != null && link != null) Image(bitmap.asImageBitmap(), language.text("QR گوشی گیرنده", "Receiver QR code"),
                                Modifier.padding(16.dp).size(190.dp).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(10.dp))
                            else LogoTile(66.dp)
                        }
                        if (!ready) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        if (P2P.ssidShown.isNotEmpty()) Text(P2P.ssidShown, style = Ty.small, color = colors.textDim, maxLines = 1)
                        if (P2P.codeShown.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(colors.g1.copy(alpha = .10f)).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(language.text("کد اتصال رادار", "RADAR PAIRING CODE"), style = Ty.smallM, color = colors.textDim)
                            Text(P2P.codeShown, style = Ty.h2.copy(letterSpacing = 4.sp, textDirection = androidx.compose.ui.text.style.TextDirection.Ltr), color = colors.g1)
                        }
                    }
                }
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().guideAnchor("receive-paths").padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(language.text("مسیرهای اتصال", "Connection options"), style = Ty.bodyM, color = colors.text)
                        Text(language.text("برای Wi‑Fi Direct یا بلوتوث، ممکن است اندروید تأیید بخواهد.", "Android may ask you to approve Wi‑Fi Direct or Bluetooth."), style = Ty.small, color = colors.textDim)
                        if (!nearbyGranted) SoftButton(language.text("اجازهٔ دستگاه‌های نزدیک", "Allow nearby devices"), onNeedNearby, Modifier.fillMaxWidth(), compact = true)
                        if (link == null || P2P.ssidShown.isEmpty()) SoftButton(language.text("تنظیمات Wi‑Fi", "Wi‑Fi settings"), {
                            runCatching { context.startActivity(Intent(android.provider.Settings.Panel.ACTION_WIFI)) }
                        }, Modifier.fillMaxWidth(), compact = true)
                        if (P2P.btAdapter(context) != null) SoftButton(if (btReady) language.text("قابل مشاهده شدن در بلوتوث", "Make Bluetooth discoverable") else language.text("آماده‌سازی بلوتوث", "Set up Bluetooth"), {
                            when {
                                !btGranted -> {
                                    val needed = P2P.btPermissions().filterNot { context.needsPermissionSettings(it) || ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }.toTypedArray()
                                    if (needed.isEmpty()) context.openPermissionSettings() else { context.recordPermissions(needed); permissions.launch(needed) }
                                }
                                !btReady -> runCatching { enable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                                else -> P2P.requestDiscoverable(context)
                            }
                        }, Modifier.fillMaxWidth(), compact = true)
                        SoftButton(language.text("آماده‌سازی دوباره", "Restart receiver"), { P2P.cancel(); restart++ }, Modifier.fillMaxWidth(), compact = true)
                    }
                }
            }
        } else TransferStatus(onBack, retry = { restart++ }) {
            if (P2P.doneFiles > P2P.failedFiles) Text(language.text(P2P.savedNote, "Received files are saved under PhoneBackupPro."), style = Ty.small, color = colors.textDim)
            P2P.receivedData?.let { backup ->
                SoftButton(language.text("بازیابی اطلاعات دریافت‌شده", "Restore received data"), { vm.acceptReceived(backup); onBack() }, Modifier.fillMaxWidth())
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
