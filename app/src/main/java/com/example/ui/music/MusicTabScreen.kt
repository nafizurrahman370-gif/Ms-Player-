package com.example.ui.music

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.MediaItemEntity
import com.example.ui.components.AdBanner
import com.example.ui.components.FormatBadge
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.MonoTimecodeStyle
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel

private enum class MusicSubTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MusicTabScreen(
    viewModel: MSPlayerViewModel,
    onRequestAllPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val audios by viewModel.audios.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val crossRefs by viewModel.playlistCrossRefs.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()

    var selectedSubTab by remember { mutableStateOf(MusicSubTab.SONGS) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var addToPlaylistTarget by remember { mutableStateOf<MediaItemEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Non-intrusive 320x50 Banner Ad at top of Music tab
        AdBanner(placementTag = "music_top")

        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Music Studio",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${audios.size} tracks • ${playlists.size} playlists",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    if (hasAudioPermission) viewModel.scanDeviceLibrary(silent = false)
                    else onRequestAllPermissions()
                },
                modifier = Modifier.testTag("music_auto_refresh_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh device audio")
            }
            OutlinedButton(
                onClick = { showEqualizerSheet = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("music_equalizer_button")
            ) {
                Icon(Icons.Filled.Equalizer, contentDescription = "Audio Equalizer", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (eqState.enabled) "EQ: ${eqState.presetName}" else "Equalizer")
            }
        }

        // Sub-Tab Filter Row (Songs, Albums, Artists, Folders, Playlists)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MusicSubTab.entries) { subTab ->
                FilterChip(
                    selected = selectedSubTab == subTab,
                    onClick = { selectedSubTab = subTab },
                    label = { Text(subTab.label) },
                    modifier = Modifier.testTag("music_tab_${subTab.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Permission Prompt Card if Audio Permission not yet granted
            if (!hasAudioPermission) {
                item(key = "audio_permission_card") {
                    LiquidGlassCard(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.PermMedia, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Allow Audio permission to load all songs on your phone automatically.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Button(
                                onClick = onRequestAllPermissions,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Grant Audio Permissions")
                            }
                        }
                    }
                }
            }

            if (selectedSubTab == MusicSubTab.PLAYLISTS) {
                item(key = "playlist_action") {
                    OutlinedButton(
                        onClick = { showCreatePlaylistDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_playlist_button")
                    ) {
                        Icon(Icons.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create New Playlist")
                    }
                }
            }

            if (audios.isEmpty() && selectedSubTab != MusicSubTab.PLAYLISTS) {
                item(key = "empty_music") {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_music_artwork_1796408705084),
                                contentDescription = "Music vinyl artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "High-Resolution Audio Studio",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "All MP3, FLAC, WAV, AAC, OGG, and M4A tracks on your device appear automatically once indexed — or extract audio from any video in Tools.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                when (selectedSubTab) {
                    MusicSubTab.SONGS -> {
                        items(audios, key = { it.id }) { track ->
                            val isCurrent = playbackState.currentUri == track.uri
                            AudioTrackRow(
                                track = track,
                                isPlayingCurrent = isCurrent && playbackState.isPlaying,
                                modifier = Modifier.animateItem(),
                                onClick = { viewModel.playAudio(track) },
                                onAddToPlaylist = { addToPlaylistTarget = track }
                            )
                        }
                    }
                    MusicSubTab.ALBUMS -> {
                        val albums = audios.groupBy { it.album }.entries.toList()
                        items(albums, key = { it.key }) { (album, list) ->
                            GroupSummaryCard(
                                icon = Icons.Filled.Album,
                                title = album,
                                subtitle = "${list.size} tracks • ${list.first().artist}",
                                onClick = { viewModel.playAudio(list.first()) }
                            )
                        }
                    }
                    MusicSubTab.ARTISTS -> {
                        val artists = audios.groupBy { it.artist }.entries.toList()
                        items(artists, key = { it.key }) { (artist, list) ->
                            GroupSummaryCard(
                                icon = Icons.Filled.Person,
                                title = artist,
                                subtitle = "${list.size} songs",
                                onClick = { viewModel.playAudio(list.first()) }
                            )
                        }
                    }
                    MusicSubTab.FOLDERS -> {
                        val folders = audios.groupBy { it.folderName }.entries.toList()
                        items(folders, key = { it.key }) { (folder, list) ->
                            GroupSummaryCard(
                                icon = Icons.Filled.Folder,
                                title = folder,
                                subtitle = "${list.size} audio files",
                                onClick = { viewModel.playAudio(list.first()) }
                            )
                        }
                    }
                    MusicSubTab.PLAYLISTS -> {
                        if (playlists.isEmpty()) {
                            item {
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(20.dp)) {
                                        Text("No Playlists Yet", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Create custom playlists for workouts, focus sessions, or cinema soundtracks.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(playlists, key = { it.id }) { pl ->
                                val trackIds = crossRefs.filter { it.playlistId == pl.id }.map { it.mediaId }.toSet()
                                val tracks = audios.filter { it.id in trackIds }
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            tracks.firstOrNull()?.let { viewModel.playAudio(it) }
                                                ?: viewModel.emitMessage("Add tracks to \"${pl.name}\" first")
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.size(46.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Filled.QueueMusic, contentDescription = null)
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${tracks.size} tracks",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deletePlaylist(pl.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Playlist Dialog
    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createPlaylist(newPlaylistName)
                    newPlaylistName = ""
                    showCreatePlaylistDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Add to Playlist Picker
    addToPlaylistTarget?.let { track ->
        AlertDialog(
            onDismissRequest = { addToPlaylistTarget = null },
            title = { Text("Add to Playlist") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Create a playlist first from the Playlists tab.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        playlists.forEach { pl ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.addTrackToPlaylist(pl.id, track.id)
                                    addToPlaylistTarget = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(pl.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addToPlaylistTarget = null }) { Text("Done") }
            }
        )
    }

    // 5-Band Audio Equalizer, 3D Virtualizer, Bass Boost & Sleep Timer Bottom Sheet
    if (showEqualizerSheet) {
        val presets = listOf("Flat", "Rock", "Pop", "Classical", "Bass Boost", "Cinema")
        val sleepOptions = listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "60m")
        ModalBottomSheet(onDismissRequest = { showEqualizerSheet = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Audio Equalizer & 3D FX", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Real-time Android AudioFX DSP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = eqState.enabled,
                            onCheckedChange = { viewModel.playerEngine.setEqualizerEnabled(it) },
                            modifier = Modifier.testTag("eq_enable_switch")
                        )
                    }
                }
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = eqState.enabled && eqState.presetName == preset,
                                onClick = { viewModel.playerEngine.applyEqPreset(preset) },
                                label = { Text(preset) }
                            )
                        }
                    }
                }
                item {
                    val displayBands = eqState.bands.ifEmpty {
                        listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz").mapIndexed { idx, freq ->
                            com.example.data.model.EqBandUi(idx.toShort(), freq, 0, (-1500).toShort(), 1500.toShort())
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        displayBands.forEach { band ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = band.centerFreqLabel,
                                    style = MonoTimecodeStyle,
                                    modifier = Modifier.width(54.dp)
                                )
                                Slider(
                                    value = band.levelMb.toFloat(),
                                    onValueChange = {
                                        viewModel.playerEngine.setEqBandLevel(band.index, it.toInt().toShort())
                                    },
                                    valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                                    enabled = eqState.enabled,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${band.levelMb / 100}dB",
                                    style = MonoTimecodeStyle,
                                    modifier = Modifier.width(44.dp)
                                )
                            }
                        }
                    }
                }
                item {
                    HorizontalDivider()
                    Text("3D Virtualizer • ${eqState.virtualizerStrength / 10}%", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = eqState.virtualizerStrength.toFloat(),
                        onValueChange = { viewModel.playerEngine.setVirtualizerStrength(it.toInt()) },
                        valueRange = 0f..1000f
                    )
                    Text("Bass Boost • ${eqState.bassBoostStrength / 10}%", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = eqState.bassBoostStrength.toFloat(),
                        onValueChange = { viewModel.playerEngine.setBassBoostStrength(it.toInt()) },
                        valueRange = 0f..1000f
                    )
                }
                item {
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (eqState.sleepTimerRemainingSec > 0) {
                                "Sleep Timer: ${FormatUtils.formatDuration(eqState.sleepTimerRemainingSec * 1000L)}"
                            } else "Sleep Timer",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sleepOptions.forEach { (mins, label) ->
                            FilterChip(
                                selected = (mins == 0 && eqState.sleepTimerRemainingSec == 0L) ||
                                    (mins > 0 && eqState.sleepTimerRemainingSec in ((mins - 1) * 60L + 1)..(mins * 60L)),
                                onClick = {
                                    viewModel.playerEngine.startSleepTimer(mins)
                                    viewModel.emitMessage(if (mins == 0) "Sleep timer off" else "Playback pauses in $mins min")
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun AudioTrackRow(
    track: MediaItemEntity,
    isPlayingCurrent: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_music_artwork_1796408705084),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (isPlayingCurrent) {
                    Icon(
                        Icons.Filled.GraphicEq,
                        contentDescription = "Playing",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPlayingCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FormatBadge(text = track.formatExtension)
                    Text(
                        text = "${track.artist} • ${FormatUtils.formatDuration(track.durationMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onAddToPlaylist) {
                Icon(Icons.Filled.PlaylistAdd, contentDescription = "Add to playlist")
            }
        }
    }
}

@Composable
private fun GroupSummaryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
