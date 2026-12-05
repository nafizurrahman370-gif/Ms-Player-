package com.example.ui.tools

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Stream
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MediaItemEntity
import com.example.data.model.AudioBitrate
import com.example.data.model.ConversionStatus
import com.example.data.model.DownloadStatus
import com.example.data.model.FeaturedStreamsCatalog
import com.example.ui.components.AdBanner
import com.example.ui.components.FormatBadge
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.MonoTimecodeStyle
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel
import java.io.File

@Composable
fun ToolsTabScreen(
    viewModel: MSPlayerViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val allMedia by viewModel.allVisibleMedia.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val conversions by viewModel.conversions.collectAsStateWithLifecycle()
    val transferState by viewModel.transferState.collectAsStateWithLifecycle()

    var streamUrlInput by remember { mutableStateOf("") }
    var downloadUrlInput by remember { mutableStateOf("") }
    var selectedBitrate by remember { mutableStateOf(AudioBitrate.KBPS_192) }
    var selectedVideoForConversion by remember { mutableStateOf<MediaItemEntity?>(null) }
    var selectedFileForTransfer by remember { mutableStateOf<MediaItemEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Non-intrusive 320x50 Banner Ad at top of Tools tab
        AdBanner(placementTag = "tools_top")

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column {
                    Text(
                        text = "Stream & Pro Tools",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "HLS/DASH Player • Audio Extractor • Downloads • Offline P2P • Cast",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Network Stream Player (HLS/M3U8, DASH, HTTP/HTTPS)
            item(key = "network_stream_card") {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Stream, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Network Stream Player", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = streamUrlInput,
                        onValueChange = { streamUrlInput = it },
                        placeholder = { Text("Paste HLS (.m3u8), DASH (.mpd), or MP4 URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stream_url_input")
                    )
                    Button(
                        onClick = { viewModel.playStreamUrl(streamUrlInput) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("play_stream_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Stream Now")
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        "Featured Open-Source HD Test Streams",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FeaturedStreamsCatalog.items.forEach { stream ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.playStreamUrl(stream.url, stream.title) }
                                .testTag("featured_${stream.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = "Play ${stream.title}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stream.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        stream.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FormatBadge(text = stream.resolutionBadge)
                            }
                        }
                    }
                }
            }
        }

        // 2. Video-to-Audio (M4A/MP3) Converter
        item(key = "converter_card") {
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Video to Audio Converter", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Native hardware-accelerated demuxing into Music Studio",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioBitrate.entries.forEach { br ->
                            FilterChip(
                                selected = selectedBitrate == br,
                                onClick = { selectedBitrate = br },
                                label = { Text("${br.kbps}k") }
                            )
                        }
                    }

                    if (videos.isEmpty()) {
                        Text(
                            "Device videos appear automatically once permissions are granted, or download a stream below to extract high-quality audio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val picked = selectedVideoForConversion ?: videos.first()
                        Text("Selected Video: ${picked.title}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (videos.size > 1) {
                                OutlinedButton(
                                    onClick = {
                                        val nextIdx = (videos.indexOfFirst { it.id == picked.id } + 1) % videos.size
                                        selectedVideoForConversion = videos[nextIdx]
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Switch Video")
                                }
                            }
                            Button(
                                onClick = { viewModel.startVideoToAudioConversion(picked, selectedBitrate) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_conversion_button")
                            ) {
                                Text("Extract Audio")
                            }
                        }
                    }

                    conversions.take(4).forEach { job ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = job.outputTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = job.status.name,
                                        style = MonoTimecodeStyle,
                                        color = if (job.status == ConversionStatus.COMPLETED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                    )
                                    IconButton(onClick = { viewModel.deleteConversionJob(job) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove job", modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (job.status == ConversionStatus.CONVERTING) {
                                    LinearProgressIndicator(
                                        progress = { job.progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Download Manager (Resumable HTTP Range)
        item(key = "download_manager_card") {
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Media Download Manager", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = downloadUrlInput,
                        onValueChange = { downloadUrlInput = it },
                        placeholder = { Text("Direct authorized MP4 / MP3 / MKV link") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_url_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.startDownload(downloadUrlInput)
                                downloadUrlInput = ""
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_download_button")
                        ) {
                            Text("Download")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.startDownload(
                                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                                    "ForBiggerBlazes_HD.mp4"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sample HD Clip")
                        }
                    }

                    downloads.forEach { task ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(task.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${task.status.name} • ${FormatUtils.formatFileSize(task.downloadedBytes)}" +
                                                if (task.totalBytes > 0) " / ${FormatUtils.formatFileSize(task.totalBytes)}" else "",
                                            style = MonoTimecodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    when (task.status) {
                                        DownloadStatus.DOWNLOADING -> {
                                            IconButton(onClick = { viewModel.downloadEngine.pauseTaskWithBytes(task) }) {
                                                Icon(Icons.Filled.Pause, contentDescription = "Pause download")
                                            }
                                        }
                                        DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                                            IconButton(onClick = { viewModel.downloadEngine.resumeDownload(task) }) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = "Resume download")
                                            }
                                        }
                                        DownloadStatus.COMPLETED -> {
                                            IconButton(onClick = {
                                                val file = File(task.localFilePath)
                                                if (file.exists()) {
                                                    viewModel.playStreamUrl(Uri.fromFile(file).toString(), task.fileName)
                                                }
                                            }) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play downloaded file", tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        DownloadStatus.QUEUED -> Unit
                                    }
                                    IconButton(onClick = { viewModel.downloadEngine.deleteDownload(task) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete download")
                                    }
                                }
                                if (task.status == DownloadStatus.DOWNLOADING && task.totalBytes > 0) {
                                    val progress = (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Offline P2P Local Transfer (LAN HTTP + ZXing QR Code Pairing)
        item(key = "offline_transfer_card") {
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WifiTethering, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Offline P2P File Transfer", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Zero-data LAN transfer via scannable QR code on Wi-Fi/Hotspot",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (transferState.isRunning) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            transferState.qrBitmap?.let { bmp ->
                                Box(
                                    modifier = Modifier
                                        .size(190.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .padding(10.dp)
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Scan QR code to receive media",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(transferState.fileName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                transferState.shareUrl,
                                style = MonoTimecodeStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Transfers served: ${transferState.transferCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { viewModel.stopOfflineTransfer() }) {
                                Icon(Icons.Filled.Stop, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Stop Sharing")
                            }
                        }
                    } else if (allMedia.isEmpty()) {
                        Text(
                            "Local or downloaded video/audio files appear automatically for instant QR-paired offline LAN sharing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val target = selectedFileForTransfer ?: allMedia.first()
                        Text("Ready to Share: ${target.title}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (allMedia.size > 1) {
                                OutlinedButton(
                                    onClick = {
                                        val nextIdx = (allMedia.indexOfFirst { it.id == target.id } + 1) % allMedia.size
                                        selectedFileForTransfer = allMedia[nextIdx]
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Next File") }
                            }
                            Button(
                                onClick = { viewModel.startOfflineTransfer(target) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_p2p_qr_button")
                            ) {
                                Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Generate QR")
                            }
                        }
                    }
                }
            }
        }

        // 5. Screen Casting (Chromecast / Wireless Display / DLNA)
        item(key = "cast_card") {
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Cast, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cast to Smart TV", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Connect via Google Cast or Wireless Display",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
                            }.onFailure {
                                viewModel.emitMessage("Open Android Cast settings from Quick Settings panel")
                            }
                        },
                        modifier = Modifier.testTag("cast_settings_button")
                    ) {
                        Text("Cast")
                    }
                }
            }
        }
        }
    }
}
