package ir.mrpc.backupyar

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.ui.graphics.drawscope.rotate as rotateDraw

@Composable
private fun KeepScreenOn() {
    val v = LocalView.current
    val on = remember { v.context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE).getBoolean("keepAwake", true) }
    DisposableEffect(on) { v.keepScreenOn = on; onDispose { v.keepScreenOn = false } }
}


// ============================================================================================ small pieces

private fun sizeParts(b: Long): Pair<String, String> {
    val kb = b / 1024.0
    return when {
        kb < 1024 -> String.format(Locale.US, "%.0f", kb).toFaDigits() to "کیلوبایت"
        kb < 1024 * 1024 -> String.format(Locale.US, "%.1f", kb / 1024.0).toFaDigits() to "مگابایت"
        else -> String.format(Locale.US, "%.2f", kb / 1024.0 / 1024.0).toFaDigits() to "گیگابایت"
    }
}

@Composable
private fun CircleIconButton(icon: ImageVector, onClick: () -> Unit) {
    val p = pal
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(p.card).border(1.dp, p.stroke, CircleShape).bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = p.text, modifier = Modifier.size(21.dp)) }
}

@Composable
private fun CancelConfirm(onYes: () -> Unit, onNo: () -> Unit) {
    val p = pal
    AppDialog(onDismiss = onNo) {
        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("انتقال لغو شود؟", style = Ty.h2, color = p.text)
            Spacer(Modifier.height(8.dp))
            Text("فایل‌هایی که هنوز کامل نشده‌اند ناقص می‌مانند.", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("ادامه", onNo, Modifier.weight(1f))
                GradientButton("لغو انتقال", onYes, Modifier.weight(1f))
            }
        }
    }
}

/** "Connecting to <name>…" with the two phones and travelling dots, like SHAREit. */
@Composable
private fun ConnectingDialog(mine: String, peer: String, message: String, onCancel: () -> Unit) {
    val p = pal
    val loop = rememberLoop(1300)
    AppDialog(onDismiss = onCancel, dismissible = false) {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.align(Alignment.TopEnd).padding(10.dp)) { CircleIconButton(Icons.Rounded.Close, onCancel) }
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(18.dp))
                Text("در حال اتصال به $peer…", style = Ty.h2, color = p.text, textAlign = TextAlign.Center, maxLines = 2)
                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
                        Avatar(mine.ifBlank { "?" }, 68.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(mine, style = Ty.small, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Canvas(Modifier.weight(1f).height(24.dp)) {
                        for (i in 0..3) {
                            val f = (loop.value + i * 0.18f) % 1f
                            val a = 0.2f + 0.8f * kotlin.math.abs(kotlin.math.sin(f * Math.PI.toFloat()))
                            drawCircle(p.g1.copy(alpha = a), radius = 5.5f, center = Offset(size.width * (0.2f + i * 0.2f), size.height / 2))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
                        Avatar(peer.ifBlank { "?" }, 68.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(peer, style = Ty.small, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(message, style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun FailedView(retryLabel: String, onRetry: () -> Unit, onBack: () -> Unit) {
    val p = pal
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        ResultMark(false, Modifier.size(96.dp))
        Spacer(Modifier.height(16.dp))
        Text(P2P.message, style = Ty.h2, color = p.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        GradientButton(retryLabel, onRetry, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        SoftButton("بازگشت", onBack, Modifier.fillMaxWidth())
    }
}

// ================================================================================== the transfer itself

/** One file: icon, name, "4.1 / 81.2 MB" and its own progress bar. */
@Composable
private fun FileCard(row: P2P.FileRow) {
    val p = pal
    val target = if (row.state == 2) 1f else if (row.size <= 0L) 0f else (row.done.toFloat() / row.size).coerceIn(0f, 1f)
    val shown by animateFloatAsState(target, tween(220), label = "fileBar")
    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            GlowIcon(catIcon(row.cat), catColor(row.cat), size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(row.name, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    when (row.state) {
                        2 -> formatSize(row.size)
                        3 -> "خوانده نشد؛ رد شد"
                        0 -> formatSize(row.size) + " • در صف"
                        else -> formatSize(row.done) + " از " + formatSize(row.size)
                    },
                    style = Ty.small, color = if (row.state == 3) p.warn else p.textDim, maxLines = 1
                )
                Spacer(Modifier.height(7.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.cardHigh)) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(shown).clip(RoundedCornerShape(3.dp))
                            .then(if (row.state == 3) Modifier.background(p.warn) else if (row.state == 2) Modifier.background(p.success) else Modifier.background(p.brush))
                    )
                }
            }
            if (row.state == 2) {
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Rounded.CheckCircle, null, tint = p.success, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** Blue banner: how much was sent + how many seconds are left (the lighter part grows with the progress). */
@Composable
private fun SummaryCard(done: Boolean, sending: Boolean) {
    val p = pal
    val shape = RoundedCornerShape(26.dp)
    val frac by animateFloatAsState(if (done) 1f else P2P.progress, tween(450), label = "sumFrac")
    Box(Modifier.fillMaxWidth().clip(shape).background(p.brush)) {
        Box(Modifier.matchParentSize().drawBehind {
            val w = size.width * frac
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f
            drawRect(Color.White.copy(alpha = 0.20f), topLeft = Offset(x, 0f), size = Size(w, size.height))
        })
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            val (n1, u1) = sizeParts(P2P.doneBytes)
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(n1, style = Ty.big.copy(fontSize = 34.sp), color = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text(u1, style = Ty.small, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.padding(bottom = 6.dp))
                }
                Text(if (sending) "ارسال شد" else "دریافت شد", style = Ty.small, color = Color.White.copy(alpha = 0.9f))
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (done) P2P.elapsedSec.fa() else if (P2P.etaSec >= 0) P2P.etaSec.fa() else "…",
                        style = Ty.big.copy(fontSize = 34.sp), color = Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("ثانیه", style = Ty.small, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.padding(bottom = 6.dp))
                }
                Text(if (done) "مدت انتقال" else "باقی‌مانده", style = Ty.small, color = Color.White.copy(alpha = 0.9f))
            }
        }
    }
}

/** Shared by sender and receiver: connected banner, one card per file, and the "finished" message at the end. */
@Composable
private fun TransferView(onClose: () -> Unit, onFinish: () -> Unit, extra: @Composable () -> Unit = {}) {
    val p = pal
    val done = P2P.phase == P2P.Phase.DONE
    val sending = P2P.role == P2P.Role.SEND
    var confirm by remember { mutableStateOf(false) }
    BackHandler { if (done) onFinish() else confirm = true }
    val listState = rememberLazyListState()
    LaunchedEffect(P2P.doneFiles) {
        if (!done && P2P.files.isNotEmpty()) listState.scrollToItem((P2P.doneFiles - 1).coerceIn(0, P2P.files.lastIndex))
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.Rounded.Close) { if (done) onFinish() else confirm = true }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (done) "تمام شد" else "متصل شد", style = Ty.title, color = p.text)
                Text(
                    (if (sending) "ارسال به " else "دریافت از ") + P2P.peerName.ifBlank { "گوشی دیگر" },
                    style = Ty.small, color = p.textDim, maxLines = 1
                )
            }
            Avatar(P2P.peerName.ifBlank { "?" }, 40.dp)
        }
        Box(Modifier.padding(horizontal = 16.dp)) { SummaryCard(done, sending) }
        Spacer(Modifier.height(10.dp))
        if (done) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                ResultMark(true, Modifier.size(46.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        P2P.doneFiles.fa() + " مورد با موفقیت " + (if (sending) "ارسال" else "دریافت") + " شد",
                        style = Ty.bodyM, color = p.text
                    )
                    if (P2P.failedFiles > 0) Text(P2P.failedFiles.fa() + " فایل خوانده نشد و رد شد.", style = Ty.small, color = p.warn)
                    else Text(formatSize(P2P.totalBytes) + " • " + P2P.elapsedSec.fa() + " ثانیه", style = Ty.small, color = p.textDim)
                }
            }
        } else {
            Text(
                P2P.peerName.ifBlank { "گوشی دیگر" } + " آنلاین است", style = Ty.small, color = p.textDim,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(P2P.files.size, key = { it }) { i -> P2P.files.getOrNull(i)?.let { FileCard(it) } }
        }
        if (done) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 12.dp).navigationBarsPadding()) {
                extra()
                GradientButton("پایان", onFinish, Modifier.fillMaxWidth())
            }
        } else {
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 12.dp).navigationBarsPadding()) {
                SoftButton("لغو انتقال", { confirm = true }, Modifier.fillMaxWidth())
            }
        }
    }
    if (confirm) CancelConfirm(onYes = { confirm = false; onClose() }, onNo = { confirm = false })
}

// ===================================================================================== sender screen

@Composable
fun SendScreen(onBack: () -> Unit) {
    KeepScreenOn()
    val back = { P2P.cancel(); P2P.dismiss(); onBack() }
    when (P2P.phase) {
        P2P.Phase.TRANSFERRING, P2P.Phase.DONE -> TransferView(onClose = back, onFinish = back)
        P2P.Phase.FAILED -> FailedView("اسکن دوباره", { P2P.dismiss() }, back)
        else -> ScanView(back)
    }
}

/** SHAREit-like: the camera fills the top, the radar sits in a sheet at the bottom. */
@Composable
private fun ScanView(back: () -> Unit) {
    val p = pal
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var asked by remember { mutableStateOf(false) }
    var bad by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<BtNearby.Dev?>(null) }
    var code by remember { mutableStateOf("") }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked = true; tick++ }
    val btPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val btEnable = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }
    val camOk = run { tick.hashCode(); ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED }
    val camPermanent = run { tick.hashCode(); asked && !camOk && permanentlyDenied(ctx, arrayOf(Manifest.permission.CAMERA)) }
    val btReady = run { tick.hashCode(); P2P.btReady(ctx) }
    val btGranted = run { tick.hashCode(); P2P.btGranted(ctx) }
    // ask for the camera by itself, as soon as the screen is shown
    LaunchedEffect(Unit) { if (!camOk) { delay(350); runCatching { camLauncher.launch(Manifest.permission.CAMERA) } } }
    DisposableEffect(btReady) {
        if (btReady) BtNearby.start(ctx)
        onDispose { BtNearby.stop(ctx) }
    }
    LaunchedEffect(btReady) { while (btReady) { delay(2500); BtNearby.rescan(ctx) } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.50f)) {
            // what is visible of the camera above the radar sheet (44% of the screen = 88% of this box)
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.88f).tourTarget("send_cam"))
            if (camOk) {
                QrScanner { text ->
                    val w = P2P.Wire.parse(text)
                    if (w != null) { P2P.startSend(ctx, w); true } else { bad = true; false }
                }
                ScanFrameOverlay()
                Text(
                    if (bad) "این QR مربوط به پشتیبان‌یار نیست." else "QR گوشی گیرنده را داخل کادر بگیرید",
                    style = Ty.bodyM, color = if (bad) p.warn else Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp).padding(horizontal = 20.dp)
                )
            } else {
                Column(
                    Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    GlowIcon(Icons.Rounded.CameraAlt, Color(0xFFF59E0B), Color(0xFFFFB84D), 84.dp)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "برای اسکن QR گوشی گیرنده به دوربین نیاز داریم. تصویر فقط روی صفحه بررسی می‌شود و ذخیره یا ارسال نمی‌شود.",
                        style = Ty.body, color = Color.White, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    GradientButton(
                        if (camPermanent) "باز کردن تنظیمات برنامه" else if (asked) "تلاش دوباره" else "اجازه‌ی دوربین",
                        { if (camPermanent) openAppSettings(ctx) else runCatching { camLauncher.launch(Manifest.permission.CAMERA) } },
                        Modifier.fillMaxWidth()
                    )
                }
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(back)
                Spacer(Modifier.width(12.dp))
                Text("اسکن", style = Ty.title, color = Color.White, modifier = Modifier.weight(1f))
                TourHelp("send", { sendSteps() })
            }
        }

        // bottom sheet with the radar
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.56f)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(p.bg)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(44.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(p.stroke))
            Spacer(Modifier.height(10.dp))
            Text(
                if (btReady && BtNearby.devices.isNotEmpty()) "گیرنده‌های اطراف" else "در حال جستجوی گیرنده‌ها…",
                style = Ty.h2, color = p.text
            )
            Spacer(Modifier.height(4.dp))
            Box(Modifier.tourTarget("send_radar")) {
                RadarView(
                    if (btReady) BtNearby.devices.map { RadarDev(it.address, it.name, it.paired) } else emptyList(), minOf(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 40, 340).dp,
                    onPick = { r -> picked = BtNearby.devices.firstOrNull { it.address == r.key }; code = "" },
                ) { LogoTile(44.dp) }
            }
            if (btReady) {
                Text(
                    if (BtNearby.devices.isEmpty()) "گوشی گیرنده باید «دریافت» را باز کرده باشد" else "روی نام گوشی مقابل بزنید تا وصل شوید",
                    style = Ty.small, color = p.textDim, textAlign = TextAlign.Center
                )
            } else {
                Spacer(Modifier.height(6.dp))
                SoftButton(
                    if (btGranted) "روشن کردن بلوتوث برای رادار" else "اجازه‌ی بلوتوث برای رادار",
                    {
                        if (!btGranted) runCatching { btPerm.launch(P2P.btPermissions()) }
                        else runCatching { btEnable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                    },
                    Modifier.fillMaxWidth(), icon = Icons.Rounded.Bluetooth, compact = true
                )
            }
            Spacer(Modifier.height(8.dp))
            SoftButton("ورود دستی (هر دو گوشی روی یک Wi-Fi)", { manual = true }, Modifier.fillMaxWidth().tourTarget("send_manual"), icon = Icons.Rounded.Keyboard, compact = true)
            Spacer(Modifier.height(14.dp))
        }
    }

    if (P2P.phase == P2P.Phase.CONNECTING) {
        ConnectingDialog(P2P.deviceName(ctx), P2P.peerName.ifBlank { "گیرنده" }, P2P.message, onCancel = { P2P.cancel(); P2P.dismiss() })
    }
    if (manual) ManualDialog(onDismiss = { manual = false })
    picked?.let { d ->
        AppDialog(onDismiss = { picked = null }) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("اتصال به ${d.name}", style = Ty.h2, color = p.text)
                Spacer(Modifier.height(8.dp))
                Text("کد ۸ نویسه‌ای را که روی صفحه‌ی گوشی گیرنده است وارد کنید.", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(code, { code = it.take(12) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("کد") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
                Spacer(Modifier.height(12.dp))
                GradientButton("اتصال", { P2P.startSendBt(ctx, d.address, code); picked = null }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ManualDialog(onDismiss: () -> Unit) {
    val p = pal
    val ctx = LocalContext.current
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    AppDialog(onDismiss = onDismiss) {
        Column(Modifier.padding(22.dp)) {
            Text("ورود دستی", style = Ty.h2, color = p.text)
            Spacer(Modifier.height(4.dp))
            Text("آدرس، درگاه و کد را از صفحه‌ی گوشی گیرنده وارد کنید.", style = Ty.small, color = p.textDim)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(host, { host = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("آدرس گوشی گیرنده") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(port, { port = it.filter { c -> c.isDigit() }.take(5) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("درگاه") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(code, { code = it.take(12) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("کد ۸ نویسه‌ای") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
            if (bad) Text("آدرس، درگاه یا کد درست نیست.", style = Ty.small, color = p.warn)
            Spacer(Modifier.height(12.dp))
            GradientButton("اتصال", {
                val w = P2P.Wire.parse("pbp://t?s=&k=&h=${host.trim()}&p=${port.trim()}&c=${code.trim().uppercase()}")
                if (w != null) { P2P.startSend(ctx, w); onDismiss() } else bad = true
            }, Modifier.fillMaxWidth())
        }
    }
}

// =================================================================================== receiver screen

@Composable
fun ReceiveScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = pal
    KeepScreenOn()
    val back = { P2P.cancel(); P2P.dismiss(); onBack() }
    when (P2P.phase) {
        P2P.Phase.IDLE -> PrepareView(onReady = { P2P.startHost(ctx) }, onBack = back)
        P2P.Phase.PREPARING, P2P.Phase.WAITING, P2P.Phase.CONNECTING -> HostView(back)
        P2P.Phase.TRANSFERRING -> TransferView(onClose = back, onFinish = back)
        P2P.Phase.DONE -> {
            val data = P2P.receivedData
            var askDrop by remember { mutableStateOf(false) }
            val leave = { P2P.cancel(); P2P.dismiss(); onBack() }
            TransferView(onClose = back, onFinish = { if (P2P.receivedData != null) askDrop = true else leave() }, extra = {
                Text(P2P.savedNote, style = Ty.small, color = p.textDim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (data != null) {
                    GradientButton("بازیابی مخاطبین / تماس‌ها / پیامک‌های دریافت‌شده", {
                        vm.acceptReceived(data); P2P.receivedData = null; P2P.dismiss(); onBack()
                    }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
            })
            if (askDrop) AppDialog(onDismiss = { askDrop = false }) {
                Column(Modifier.padding(22.dp)) {
                    Text("هنوز بازیابی نشده است", style = Ty.h2, color = p.text)
                    Spacer(Modifier.height(8.dp))
                    Text("مخاطبین، تماس‌ها و پیامک‌های دریافت‌شده هنوز در گوشی نوشته نشده‌اند و با خروج از بین می‌روند.", style = Ty.small, color = p.textDim)
                    Spacer(Modifier.height(14.dp))
                    GradientButton("ماندن", { askDrop = false }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    SoftButton("خروج بدون بازیابی", { askDrop = false; leave() }, Modifier.fillMaxWidth())
                }
            }
        }
        P2P.Phase.FAILED -> FailedView("تلاش دوباره", { P2P.dismiss() }, back)
    }
}

private class PrepRow(val id: String, val icon: ImageVector, val title: String, val why: String, val ok: Boolean, val optional: Boolean = false)

/**
 * "Preparations" like SHAREit: everything the receiver needs is switched on one after another, by itself
 * (permissions, Wi-Fi, location, Bluetooth). When all is ready the QR code appears with no extra tap.
 */
@Composable
private fun PrepareView(onReady: () -> Unit, onBack: () -> Unit) {
    val p = pal
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var asked by remember { mutableStateOf(setOf<String>()) }
    var lastAuto by remember { mutableStateOf("") }
    var triedBt by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    var pendingId by remember { mutableStateOf("") }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ -> asked = asked + pendingId; tick++ }
    val actLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ -> tick++ }

    val p2pPerms = P2P.senderPermissions()
    val notifPerms = arrayOf(Manifest.permission.POST_NOTIFICATIONS)
    val needNotif = Build.VERSION.SDK_INT >= 33
    val needLoc = Build.VERSION.SDK_INT < 33
    val btExists = remember { P2P.btAdapter(ctx) != null }
    val permOk = run { tick.hashCode(); permsGranted(ctx, p2pPerms) }
    val notifOk = run { tick.hashCode(); !needNotif || permsGranted(ctx, notifPerms) }
    val wifiOk = run { tick.hashCode(); (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)?.isWifiEnabled == true }
    val locOk = run { tick.hashCode(); !needLoc || (ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager)?.isLocationEnabled == true }
    val btOk = run { tick.hashCode(); !btExists || P2P.btReady(ctx) }

    fun launchNeed(id: String) {
        when (id) {
            "perm" -> { pendingId = id; runCatching { permLauncher.launch(p2pPerms) } }
            "notif" -> { pendingId = id; runCatching { permLauncher.launch(notifPerms) } }
            "wifi" -> runCatching { actLauncher.launch(Intent(Settings.Panel.ACTION_WIFI)) }
            "loc" -> runCatching { actLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            "bt" -> {
                if (!P2P.btGranted(ctx)) { pendingId = id; runCatching { permLauncher.launch(P2P.btPermissions()) } }
                else runCatching { actLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
            }
        }
    }

    val firstUnmet: String? = when {
        !permOk -> "perm"
        !notifOk -> "notif"
        !wifiOk -> "wifi"
        !locOk -> "loc"
        else -> null
    }
    // ask for what is missing one after another; starting is left to the button
    LaunchedEffect(tick) {
        delay(900)
        if (started) return@LaunchedEffect
        if (firstUnmet != null) {
            if (firstUnmet != lastAuto) { lastAuto = firstUnmet; launchNeed(firstUnmet) }
        } else if (!btOk && !triedBt) {
            triedBt = true; launchNeed("bt")
        }
    }

    val rows = ArrayList<PrepRow>()
    rows += PrepRow("perm", Icons.Rounded.Wifi, if (needLoc) "موقعیت مکانی" else "دستگاه‌های اطراف", "برای ساختن Wi-Fi مستقیم بین دو گوشی.", permOk)
    if (needNotif) rows += PrepRow("notif", Icons.Rounded.Notifications, "اعلان پیشرفت", "پیشرفت و زمان باقی‌مانده را در نوار اعلان ببینید.", notifOk)
    rows += PrepRow("wifi", Icons.Rounded.Wifi, "روشن بودن Wi-Fi", "گوشی فرستنده به Wi-Fi این گوشی وصل می‌شود.", wifiOk)
    if (needLoc) rows += PrepRow("loc", Icons.Rounded.LocationOn, "سرویس موقعیت‌یاب", "اندروید برای ساخت نقطه‌ی اتصال آن را روشن می‌خواهد.", locOk)
    if (btExists) rows += PrepRow("bt", Icons.Rounded.Bluetooth, "بلوتوث (اختیاری)", "برای پیدا شدن روی رادار گوشی فرستنده.", btOk, optional = true)

    val ready = firstUnmet == null
    val sc = rememberScrollState()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        HeroHeader("آماده‌سازی دریافت", "این گوشی فایل‌ها را دریافت می‌کند", onBack) { TourHelp("receive_prep", { prepSteps() }) }
        Column(
            Modifier.weight(1f).verticalScroll(sc).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.tourTarget("rx_prep")) { RadarView(emptyList(), receiveRadarSize(), onPick = {}) { LogoTile(76.dp) } }
            Spacer(Modifier.height(8.dp))
            Text(if (ready) "همه چیز آماده است" else "موارد زیر را فعال کنید", style = Ty.h2, color = p.text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            AppCard(Modifier.fillMaxWidth().tourTarget("rx_list")) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    rows.forEachIndexed { i, r ->
                        Reveal(i) {
                            val permId = r.id == "perm" || r.id == "notif"
                            val permanent = permId && r.id in asked && !r.ok &&
                                permanentlyDenied(ctx, if (r.id == "perm") p2pPerms else notifPerms)
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                val c = if (r.ok) p.success else p.g1
                                Box(Modifier.size(40.dp).clip(CircleShape).background(c.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                    Icon(if (r.ok) Icons.Rounded.CheckCircle else r.icon, null, tint = c, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(r.title, style = Ty.bodyM, color = p.text)
                                    Text(r.why, style = Ty.small, color = p.textDim)
                                }
                                if (!r.ok) {
                                    Spacer(Modifier.width(8.dp))
                                    SoftButton(
                                        if (permanent) "تنظیمات" else if (r.id in asked) "تلاش دوباره" else "فعال‌سازی",
                                        { if (permanent) openAppSettings(ctx) else launchNeed(r.id) },
                                        compact = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TourScrollRoom("receive_prep", sc)
        }
        // the person decides when to go on, so this page can be read
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = navBottom() + 12.dp)) {
            if (ready) GradientButton("ساخت اتصال و نمایش QR", { if (!started) { started = true; onReady() } }, Modifier.fillMaxWidth())
            else SoftButton("لغو", onBack, Modifier.fillMaxWidth())
        }
    }
}

/** The one radar of the receive pages: the same size before and during preparing, so it looks like one page. */
@Composable
private fun receiveRadarSize() = minOf(
    androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 56,
    androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 2 / 5, 320
).dp

/** SHAREit-like "Connect" page of the receiver: avatar, network name, key and the QR code to scan. */
@Composable
private fun HostView(onBack: () -> Unit) {
    val p = pal
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        HeroHeader("اتصال", "دریافت از گوشی دیگر", onBack) { TourHelp("receive", { receiveSteps() }) }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val link = P2P.link
            var askedVisible by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(link) {
                if (link != null && !askedVisible && P2P.btReady(ctx)) { askedVisible = true; P2P.requestDiscoverable(ctx) }
            }
            if (link == null || P2P.phase == P2P.Phase.PREPARING) {
                RadarView(emptyList(), receiveRadarSize(), onPick = {}) { LogoTile(76.dp) }
                Spacer(Modifier.height(16.dp))
                Text(P2P.message.ifEmpty { "در حال آماده‌سازی…" }, style = Ty.bodyM, color = p.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                SoftButton("لغو", onBack, Modifier.fillMaxWidth())
            } else {
                Text("QR مرا اسکن کنید", style = Ty.h2, color = p.text, modifier = Modifier.tourTarget("rx_qr"))
                Spacer(Modifier.height(4.dp))
                Text(
                    if (P2P.phase == P2P.Phase.CONNECTING) P2P.message
                    else "در گوشی دیگر «ارسال» را بزنید، فایل‌ها را انتخاب کنید و این QR را اسکن کنید.",
                    style = Ty.small, color = p.textDim, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth()) {
                    AppCard(Modifier.fillMaxWidth().padding(top = 38.dp)) {
                        Column(Modifier.fillMaxWidth().padding(top = 46.dp, bottom = 16.dp, start = 16.dp, end = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(P2P.myName, style = Ty.h2, color = p.text, maxLines = 1)
                            Spacer(Modifier.height(6.dp))
                            if (P2P.ssidShown.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Wifi, null, tint = p.g1, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(P2P.ssidShown, style = Ty.bodyM, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Text("هر دو گوشی روی یک Wi-Fi‌اند", style = Ty.small, color = p.textDim)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.VpnKey, null, tint = p.textDim, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(P2P.codeShown, style = Ty.smallM, color = p.textDim)
                            }
                            Spacer(Modifier.height(12.dp))
                            val bmp = remember(link) { Transfer.qr(link, 600) }
                            Image(bmp.asImageBitmap(), null, Modifier.size(220.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(8.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (P2P.peerConnected) "گوشی فرستنده وصل شد…" else "منتظر گوشی فرستنده…",
                                style = Ty.small, color = p.textDim
                            )
                        }
                    }
                    Box(
                        Modifier.align(Alignment.TopCenter).size(80.dp).clip(CircleShape).background(p.bg).padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) { Avatar(P2P.myName.ifBlank { "?" }, 72.dp) }
                }
                Spacer(Modifier.height(12.dp))
                if (P2P.btReady(ctx)) {
                    SoftButton("دیده‌شدن در بلوتوث (۵ دقیقه)", { P2P.requestDiscoverable(ctx) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Bluetooth, compact = true)
                    Spacer(Modifier.height(8.dp))
                }
                Text("ورود دستی: آدرس ${P2P.hostAddr}", style = Ty.small, color = p.textDim, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                SoftButton("لغو", onBack, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(navBottom() + 24.dp))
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


internal fun sendSteps() = listOf(
    TourStep("send_cam", "اسکن گیرنده", "بالا دوربین است: QR گوشی گیرنده را داخل کادر بگیرید تا اتصال مستقیم و رمزنگاری‌شده برقرار شود.", Icons.Rounded.CameraAlt),
    TourStep("send_radar", "رادار", "پایین رادار گوشی‌های اطراف را پیدا می‌کند و نام هر گوشی روی آن می‌افتد. روی نام گوشی مقابل بزنید و کد نمایش‌داده‌شده روی آن را وارد کنید.", Icons.Rounded.Bluetooth, keepClear = false),
    TourStep("send_manual", "ورود دستی", "اگر دوربین یا رادار جواب نداد و هر دو گوشی روی یک Wi-Fi بودند، آدرس را دستی وارد کنید.", Icons.Rounded.Keyboard, keepClear = false)
)

internal fun prepSteps() = listOf(
    TourStep("rx_prep", "آماده‌سازی دریافت", "این رادار گوشی شماست. وقتی همه چیز آماده شد، اتصال ساخته می‌شود.", Icons.Rounded.Wifi),
    TourStep("rx_list", "موارد لازم", "هر موردی که تیک سبز ندارد با دکمه‌ی کنارش فعال می‌شود. بلوتوث اختیاری است.", Icons.Rounded.CheckCircle)
)

internal fun receiveSteps() = listOf(
    TourStep("rx_qr", "QR را نشان بدهید", "در گوشی دیگر «ارسال» را بزنید و این QR را اسکن کنید. اگر بلوتوث را روشن کنید، گوشی شما با نامش روی رادار فرستنده هم دیده می‌شود.", Icons.Rounded.Bluetooth)
)
