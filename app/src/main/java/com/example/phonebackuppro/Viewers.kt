package com.example.phonebackuppro

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private fun uriOf(ctx: Context, it: PickItem): Uri? =
    it.uri ?: it.file?.let { f -> runCatching { FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f) }.getOrNull() }

private fun mimeOf(it: PickItem): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.ext) ?: "*/*"

private fun openWith(ctx: Context, it: PickItem) {
    val uri = uriOf(ctx, it) ?: return
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeOf(it))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(Intent.createChooser(i, "باز کردن با…").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Full-screen preview of one file: photo (zoomed to fit), video player, music player or the details of any other file. */
@Composable
fun ItemViewerDialog(item: PickItem, selected: Boolean, onToggle: () -> Unit, onClose: () -> Unit) {
    val p = pal
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.Rounded.Close, onClose, 40.dp)
                Spacer(Modifier.width(10.dp))
                Text(item.name, style = Ty.h2, color = p.text, maxLines = 1, modifier = Modifier.weight(1f))
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(18.dp)).background(p.card), contentAlignment = Alignment.Center) {
                when (item.cat) {
                    PCat.PHOTOS -> PhotoPreview(item)
                    PCat.VIDEOS -> VideoPreview(item)
                    PCat.MUSIC -> AudioPreview(item)
                    else -> Thumb(item, Modifier.size(140.dp).clip(RoundedCornerShape(24.dp)), px = 256)
                }
            }
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                DetailLine("اندازه", formatSize(item.size))
                DetailLine("تاریخ", formatDateTime(item.date))
                DetailLine("آدرس", item.path)
                if (item.artist.isNotEmpty()) DetailLine("هنرمند", item.artist)
                if (item.album.isNotEmpty()) DetailLine("آلبوم", item.album)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton("باز کردن با برنامه‌ی دیگر", { openWith(ctx, item) }, Modifier.weight(1f), icon = Icons.Rounded.OpenInNew, compact = true)
                    GradientButton(if (selected) "از انتخاب‌ها حذف" else "افزودن به انتخاب‌ها", { onToggle() }, Modifier.weight(1f), compact = true)
                }
            }
        }
    }
}

@Composable
fun DetailLine(label: String, value: String) {
    val p = pal
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = Ty.small, color = p.textDim, modifier = Modifier.width(64.dp))
        Text(value, style = Ty.smallM, color = p.text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PhotoPreview(item: PickItem) {
    val ctx = LocalContext.current
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, item.id) {
        value = withContext(Dispatchers.IO) { ThumbCache.load(ctx, item, 1600)?.asImageBitmap() }
    }
    val b = bmp
    if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    else Text("در حال بارگذاری…", style = Ty.body, color = pal.textDim)
}

@Composable
private fun VideoPreview(item: PickItem) {
    val ctx = LocalContext.current
    val uri = remember(item.id) { uriOf(ctx, item) }
    if (uri == null) { Text("پیش‌نمایش در دسترس نیست", style = Ty.body, color = pal.textDim); return }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { c ->
            VideoView(c).apply {
                val mc = MediaController(c); mc.setAnchorView(this); setMediaController(mc)
                setVideoURI(uri)
                setOnPreparedListener { start() }
            }
        },
        onRelease = { it.stopPlayback() }
    )
}

@Composable
private fun AudioPreview(item: PickItem) {
    val ctx = LocalContext.current
    val p = pal
    val player = remember(item.id) {
        MediaPlayer().apply {
            runCatching {
                val u = uriOf(ctx, item)
                if (u != null) { setDataSource(ctx, u); prepare() }
            }
        }
    }
    var playing by remember { mutableStateOf(false) }
    var pos by remember { mutableFloatStateOf(0f) }
    val dur = runCatching { player.duration }.getOrDefault(0).coerceAtLeast(1)
    DisposableEffect(player) { onDispose { runCatching { player.stop() }; player.release() } }
    LaunchedEffect(playing) {
        while (playing) {
            pos = runCatching { player.currentPosition.toFloat() }.getOrDefault(0f)
            if (!runCatching { player.isPlaying }.getOrDefault(false)) playing = false
            delay(250)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
        Thumb(item, Modifier.size(180.dp).clip(RoundedCornerShape(28.dp)), px = 384)
        Spacer(Modifier.height(18.dp))
        Slider(value = pos.coerceIn(0f, dur.toFloat()), onValueChange = { pos = it; runCatching { player.seekTo(it.toInt()) } }, valueRange = 0f..dur.toFloat())
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration((pos / 1000).toLong()), style = Ty.small, color = p.textDim)
            Spacer(Modifier.weight(1f))
            Text(formatDuration((dur / 1000).toLong()), style = Ty.small, color = p.textDim)
        }
        Spacer(Modifier.height(8.dp))
        RoundIconButton(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, {
            if (playing) { runCatching { player.pause() }; playing = false } else { runCatching { player.start() }; playing = true }
        }, 64.dp)
    }
}

// ----------------------------------------------------------------------------------- contacts / calls / SMS

private fun callTypeName(t: Int) = when (t) {
    1 -> "ورودی"; 2 -> "خروجی"; 3 -> "بی‌پاسخ"; 4 -> "پیام صوتی"; 5 -> "رد شده"; 6 -> "مسدود"; else -> "تماس"
}

/** Full detail of one person: the contact card, the whole call history, or the whole message conversation. */
@Composable
fun RowDetailDialog(vm: MainViewModel, sec: Section, row: ItemRow, onClose: () -> Unit) {
    val p = pal
    val d = vm.data
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(p.bg).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.Rounded.Close, onClose, 40.dp)
                Spacer(Modifier.width(10.dp))
                Avatar(row.title, 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(row.title, style = Ty.h2, color = p.text, maxLines = 1)
                    Text(row.subtitle, style = Ty.small, color = p.textDim, maxLines = 1)
                }
            }
            if (d == null) { Text("داده‌ای نیست", style = Ty.body, color = p.textDim, modifier = Modifier.padding(16.dp)); return@Column }
            when (sec) {
                Section.CONTACTS -> {
                    val c = d.contacts.firstOrNull { "c${it.id}" == row.key }
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        if (c == null) Text("—", color = p.textDim) else {
                            c.phones.forEach { DetailLine("شماره", it) }
                            c.emails.forEach { DetailLine("ایمیل", it) }
                            c.addresses.forEach { DetailLine("آدرس", it) }
                            if (c.groups.isNotEmpty()) DetailLine("گروه‌ها", c.groups.joinToString("، "))
                        }
                    }
                }
                Section.CALLS -> {
                    val list = d.calls.filter { normNumber(it.number) in row.norms }.sortedByDescending { it.date }
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { Text("${list.size.fa()} تماس", style = Ty.bodyM, color = p.text) }
                        items(list) { c ->
                            AppCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(callTypeName(c.type), style = Ty.bodyM, color = if (c.type == 3 || c.type == 5) p.danger else p.text)
                                        Text(formatDateTime(c.date), style = Ty.small, color = p.textDim)
                                    }
                                    Text(if (c.duration > 0) formatDuration(c.duration) else "—", style = Ty.bodyM, color = p.textDim)
                                }
                            }
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
                Section.SMS -> {
                    val list = d.sms.filter { normNumber(it.address) in row.norms }.sortedBy { it.date }
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { Text("${list.size.fa()} پیام", style = Ty.bodyM, color = p.text) }
                        items(list) { m ->
                            val sent = m.type == 2
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (sent) Arrangement.End else Arrangement.Start) {
                                Column(
                                    Modifier.fillMaxWidth(0.82f).clip(RoundedCornerShape(16.dp))
                                        .background(if (sent) p.g1.copy(alpha = 0.25f) else p.card).padding(10.dp)
                                ) {
                                    Text(m.body, style = Ty.body, color = p.text)
                                    Text(formatDateTime(m.date), style = Ty.small, color = p.textDim)
                                }
                            }
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }
}
