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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Stream
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.AudioOutputFormat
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsTabScreen(
    viewModel: MSPlayerViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val allMedia by viewModel.allVisibleMedia.collectAsStateWithLifecycle()
    val trashedMedia by viewModel.trashedMedia.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val conversions by viewModel.conversions.collectAsStateWithLifecycle()
    val transferState by viewModel.transferState.collectAsStateWithLifecycle()
    val transferHistory by viewModel.transferHistory.collectAsStateWithLifecycle()
    val isOptimizing by viewModel.isOptimizingVideo.collectAsStateWithLifecycle()
    val optimizationProgress by viewModel.optimizationProgress.collectAsStateWithLifecycle()

    var streamUrlInput by remember { mutableStateOf("") }
    var downloadUrlInput by remember { mutableStateOf("") }
    var selectedBitrate by remember { mutableStateOf(AudioBitrate.KBPS_192) }
    var selectedAudioFormat by remember { mutableStateOf(AudioOutputFormat.AAC_M4A) }
    var selectedVideoForConversion by remember { mutableStateOf<MediaItemEntity?>(null) }
    var selectedVideoForOptimizer by remember { mutableStateOf<MediaItemEntity?>(null) }
    var stripAudioForOptimizer by remember { mutableStateOf(false) }

    var selectedTransferIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var receiveUrlInput by remember { mutableStateOf("") }
    var receiveTokenInput by remember { mutableStateOf("") }
    var confirmEmptyTrash by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        AdBanner(consentAccepted = prefs.adConsentAccepted, placementTag = "files_top")

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column {
                    Text(
                        text = "Files & Pro Tools",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Wi-Fi Share • Audio Converter • Optimizer • Recovery • Streams",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Recently Deleted Recovery Bin (No automatic file deletion)
            if (trashedMedia.isNotEmpty()) {
                item(key = "recently_deleted_card") {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth().testTag("trash_recovery_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.RestoreFromTrash, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Recently Deleted (${trashedMedia.size})", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Restore files safely or confirm permanent removal",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { confirmEmptyTrash = true }) {
                                    Text("Empty", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            trashedMedia.take(5).forEach { item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(FormatUtils.formatFileSize(item.sizeBytes), style = MonoTimecodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = { viewModel.restoreFromTrash(listOf(item)) }) {
                                            Text("Restore")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Authenticated Multi-File Local Wi-Fi File Transfer (Send + Receive + History)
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
                                Text("Authenticated Wi-Fi File Share", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Session-token protected LAN transfer with QR pairing & Receive mode",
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
                                FormatBadge(text = "TOKEN: ${transferState.sessionToken}")
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${transferState.fileNames.size} file(s): ${transferState.fileNames.joinToString()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = transferState.shareUrl,
                                    style = MonoTimecodeStyle,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Transfers served: ${transferState.transferCount}",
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
                                "Local or downloaded video/audio files appear automatically for authenticated LAN sharing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text("Select 1 or more files to send:", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allMedia.take(8).forEach { media ->
                                    val chosen = media.id in selectedTransferIds
                                    FilterChip(
                                        selected = chosen,
                                        onClick = {
                                            selectedTransferIds = if (chosen) selectedTransferIds - media.id
                                            else selectedTransferIds + media.id
                                        },
                                        label = {
                                            Text(
                                                media.title.take(18),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val targets = allMedia.filter { it.id in selectedTransferIds }.ifEmpty { listOf(allMedia.first()) }
                                    viewModel.startOfflineTransfer(targets)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("start_p2p_qr_button")
                            ) {
                                Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                val count = selectedTransferIds.size.coerceAtLeast(1)
                                Text("Generate Secure QR ($count file${if (count == 1) "" else "s"})")
                            }
                        }

                        HorizontalDivider()
                        Text("Receive From Nearby MS Player", style = MaterialTheme.typography.labelLarge)
                        OutlinedTextField(
                            value = receiveUrlInput,
                            onValueChange = { receiveUrlInput = it },
                            placeholder = { Text("http://192.168.x.x:port/?token=XXXXXX") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("wifi_receive_url_input")
                        )
                        OutlinedTextField(
                            value = receiveTokenInput,
                            onValueChange = { receiveTokenInput = it },
                            placeholder = { Text("Session token (optional if included in URL)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (transferState.isReceiving) {
                            Text(transferState.receiveStatus, style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(
                                progress = { transferState.receiveProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = { viewModel.cancelWifiReceive() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cancel Transfer")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.receiveFromWifiShare(receiveUrlInput, receiveTokenInput) },
                                modifier = Modifier.fillMaxWidth().testTag("wifi_receive_button")
                            ) {
                                Text("Receive Files Over Wi-Fi")
                            }
                        }

                        if (transferHistory.isNotEmpty()) {
                            HorizontalDivider()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Transfer History (${transferHistory.size})", style = MaterialTheme.typography.labelLarge)
                                TextButton(onClick = { viewModel.clearTransferHistory() }) { Text("Clear") }
                            }
                            transferHistory.take(4).forEach { entry ->
                                Text(
                                    text = "${entry.direction} • ${entry.fileName} (${entry.status})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 3. Video-to-Audio (AAC / MP3) Converter with Cancel Support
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
                                    "Non-destructive extraction with unique filenames & cancellation",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioOutputFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = selectedAudioFormat == fmt,
                                    onClick = { selectedAudioFormat = fmt },
                                    label = { Text(fmt.ext.uppercase()) }
                                )
                            }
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
                                "Local videos appear automatically once permissions are granted, or download a stream below.",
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
                                    onClick = { viewModel.startVideoToAudioConversion(picked, selectedBitrate, selectedAudioFormat) },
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
                                        if (job.status == ConversionStatus.CONVERTING) {
                                            IconButton(onClick = { viewModel.cancelConversionJob(job.id) }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Filled.Cancel, contentDescription = "Cancel conversion", modifier = Modifier.size(16.dp))
                                            }
                                        } else {
                                            IconButton(onClick = { viewModel.deleteConversionJob(job) }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Remove job", modifier = Modifier.size(16.dp))
                                            }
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

            // 4. Video Container Optimizer & Metadata Inspector
            item(key = "video_optimizer_card") {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.MovieFilter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("MP4 Optimizer & Stream Cleaner", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Remux videos into fast-start MP4 or strip audio for smaller clips",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (videos.isEmpty()) {
                            Text(
                                "Select any local video once indexed to inspect or optimize.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val picked = selectedVideoForOptimizer ?: videos.first()
                            Text("Target: ${picked.title}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Strip audio track for smaller silent clip", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = stripAudioForOptimizer, onCheckedChange = { stripAudioForOptimizer = it })
                            }
                            if (isOptimizing) {
                                LinearProgressIndicator(progress = { optimizationProgress }, modifier = Modifier.fillMaxWidth())
                                OutlinedButton(onClick = { viewModel.cancelVideoOptimization() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Cancel Optimization")
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (videos.size > 1) {
                                        OutlinedButton(
                                            onClick = {
                                                val nextIdx = (videos.indexOfFirst { it.id == picked.id } + 1) % videos.size
                                                selectedVideoForOptimizer = videos[nextIdx]
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Next Video") }
                                    }
                                    Button(
                                        onClick = { viewModel.optimizeVideo(picked, stripAudioForOptimizer) },
                                        modifier = Modifier.weight(1f).testTag("optimize_video_button")
                                    ) { Text("Optimize MP4") }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Network Stream Player (HLS/M3U8, DASH, HTTP/HTTPS)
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

            // 6. Download Manager (Resumable HTTP Range)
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

            // 7. Honest Android Cast / Wireless Display Routing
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
                            Text("System Cast & Wireless Display", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Mirror playback via Android system Cast / Miracast settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
                                }.onFailure {
                                    viewModel.emitMessage("Open Android Cast from your Quick Settings shade")
                                }
                            },
                            modifier = Modifier.testTag("cast_settings_button")
                        ) {
                            Text("Open")
                        }
                    }
                }
            }
        }
    }

    if (confirmEmptyTrash) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Permanently Empty Trash?") },
            text = { Text("This will permanently remove ${trashedMedia.size} item(s) from Recently Deleted. This action cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.permanentlyDeleteTrashed(trashedMedia)
                    confirmEmptyTrash = false
                }) { Text("Delete Permanently") }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyTrash = false }) { Text("Cancel") }
            }
        )
    }
}
