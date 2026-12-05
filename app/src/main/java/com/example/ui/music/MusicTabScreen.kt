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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shuffle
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
import com.example.data.model.RepeatModeUi
import com.example.ui.components.AdBanner
import com.example.ui.components.FormatBadge
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.MonoTimecodeStyle
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel

private enum class MusicSubTab(val label: String) {
    SONGS("Songs"),
    RECENT("Recent"),
    MOST_PLAYED("Most Played"),
    FAVORITES("Favorites"),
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
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val audios by viewModel.audios.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val crossRefs by viewModel.playlistCrossRefs.collectAsStateWithLifecycle()
    val customPresets by viewModel.customEqPresets.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()

    val visibleAudios = remember(audios, prefs.excludedFolders) {
        audios.filterNot { it.folderName in prefs.excludedFolders }
    }

    var selectedSubTab by remember { mutableStateOf(MusicSubTab.SONGS) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var addToPlaylistTarget by remember { mutableStateOf<MediaItemEntity?>(null) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize()) {
        AdBanner(consentAccepted = prefs.adConsentAccepted, placementTag = "music_top")

        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Music Studio",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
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
                Text(
                    text = if (eqState.enabled) "EQ: ${eqState.presetName}" else "EQ",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Gapless Queue + Shuffle + Repeat Control Strip (horizontally scrollable for narrow phones)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                FilterChip(
                    selected = playbackState.shuffleEnabled,
                    onClick = { viewModel.toggleShuffle() },
                    leadingIcon = { Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Shuffle") },
                    modifier = Modifier.testTag("music_shuffle_chip")
                )
            }
            item {
                FilterChip(
                    selected = playbackState.repeatMode != RepeatModeUi.OFF,
                    onClick = { viewModel.cycleRepeatMode() },
                    leadingIcon = {
                        Icon(
                            if (playbackState.repeatMode == RepeatModeUi.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(playbackState.repeatMode.label) },
                    modifier = Modifier.testTag("music_repeat_chip")
                )
            }
            item {
                FilterChip(
                    selected = showQueueSheet,
                    onClick = { showQueueSheet = true },
                    leadingIcon = { Icon(Icons.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Queue (${playbackState.audioQueue.size})") },
                    modifier = Modifier.testTag("music_queue_chip")
                )
            }
        }

        // Sub-Tab Filter Row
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

            if (visibleAudios.isEmpty() && selectedSubTab != MusicSubTab.PLAYLISTS) {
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
                                text = "All MP3, FLAC, WAV, AAC, OGG, and M4A tracks on your device appear automatically once indexed — or extract audio from any video in Files.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                when (selectedSubTab) {
                    MusicSubTab.SONGS -> {
                        items(visibleAudios, key = { it.id }) { track ->
                            val isCurrent = playbackState.currentUri == track.uri
                            AudioTrackRow(
                                track = track,
                                isPlayingCurrent = isCurrent && playbackState.isPlaying,
                                modifier = Modifier.animateItem(),
                                onClick = { viewModel.playAudio(track, visibleAudios) },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onAddToPlaylist = { addToPlaylistTarget = track }
                            )
                        }
                    }
                    MusicSubTab.RECENT -> {
                        val recent = visibleAudios.filter { it.lastPlayedAtMs > 0L }.sortedByDescending { it.lastPlayedAtMs }
                        if (recent.isEmpty()) {
                            item { EmptySubTabHint("Tracks you play will appear in Recently Played.") }
                        } else {
                            items(recent, key = { "rec_${it.id}" }) { track ->
                                AudioTrackRow(
                                    track = track,
                                    isPlayingCurrent = playbackState.currentUri == track.uri && playbackState.isPlaying,
                                    onClick = { viewModel.playAudio(track, recent) },
                                    onToggleFavorite = { viewModel.toggleFavorite(track) },
                                    onAddToPlaylist = { addToPlaylistTarget = track }
                                )
                            }
                        }
                    }
                    MusicSubTab.MOST_PLAYED -> {
                        val most = visibleAudios.filter { it.playCount > 0 }.sortedByDescending { it.playCount }
                        if (most.isEmpty()) {
                            item { EmptySubTabHint("Play your favorite songs to build your Most Played ranking.") }
                        } else {
                            items(most, key = { "most_${it.id}" }) { track ->
                                AudioTrackRow(
                                    track = track,
                                    isPlayingCurrent = playbackState.currentUri == track.uri && playbackState.isPlaying,
                                    extraBadge = "${track.playCount}x",
                                    onClick = { viewModel.playAudio(track, most) },
                                    onToggleFavorite = { viewModel.toggleFavorite(track) },
                                    onAddToPlaylist = { addToPlaylistTarget = track }
                                )
                            }
                        }
                    }
                    MusicSubTab.FAVORITES -> {
                        val favs = visibleAudios.filter { it.isFavorite }
                        if (favs.isEmpty()) {
                            item { EmptySubTabHint("Tap the heart icon on any song to add it to Favorites.") }
                        } else {
                            items(favs, key = { "fav_${it.id}" }) { track ->
                                AudioTrackRow(
                                    track = track,
                                    isPlayingCurrent = playbackState.currentUri == track.uri && playbackState.isPlaying,
                                    onClick = { viewModel.playAudio(track, favs) },
                                    onToggleFavorite = { viewModel.toggleFavorite(track) },
                                    onAddToPlaylist = { addToPlaylistTarget = track }
                                )
                            }
                        }
                    }
                    MusicSubTab.ALBUMS -> {
                        val albums = visibleAudios.groupBy { it.album }.entries.toList()
                        items(albums, key = { it.key }) { (album, list) ->
                            GroupSummaryCard(
                                icon = Icons.Filled.Album,
                                title = album,
                                subtitle = "${list.size} tracks • ${list.first().artist}",
                                onClick = { viewModel.playAudio(list.first(), list) }
                            )
                        }
                    }
                    MusicSubTab.ARTISTS -> {
                        val artists = visibleAudios.groupBy { it.artist }.entries.toList()
                        items(artists, key = { it.key }) { (artist, list) ->
                            GroupSummaryCard(
                                icon = Icons.Filled.Person,
                                title = artist,
                                subtitle = "${list.size} songs",
                                onClick = { viewModel.playAudio(list.first(), list) }
                            )
                        }
                    }
                    MusicSubTab.FOLDERS -> {
                        val folders = visibleAudios.groupBy { it.folderName }.entries.toList()
                        items(folders, key = { it.key }) { (folder, list) ->
                            GroupSummaryCard(
                                icon = Icons.Filled.Folder,
                                title = folder,
                                subtitle = "${list.size} audio files",
                                onClick = { viewModel.playAudio(list.first(), list) }
                            )
                        }
                    }
                    MusicSubTab.PLAYLISTS -> {
                        if (playlists.isEmpty()) {
                            item {
                                EmptySubTabHint("Create custom playlists for workouts, focus sessions, or cinema soundtracks.")
                            }
                        } else {
                            items(playlists, key = { it.id }) { pl ->
                                val trackIds = crossRefs.filter { it.playlistId == pl.id }.map { it.mediaId }.toSet()
                                val tracks = visibleAudios.filter { it.id in trackIds }
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            tracks.firstOrNull()?.let { viewModel.playAudio(it, tracks) }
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

    // Playback Queue Bottom Sheet
    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
            ) {
                Text("Up Next Queue (${playbackState.audioQueue.size})", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (playbackState.audioQueue.isEmpty()) {
                    Text(
                        "Play any song, album, or playlist to populate the gapless playback queue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(340.dp)
                    ) {
                        itemsIndexed(playbackState.audioQueue) { index, entry ->
                            val isActive = index == playbackState.currentQueueIndex
                            Surface(
                                color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.playQueueIndex(index) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${entry.artist} • ${FormatUtils.formatDuration(entry.durationMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (playbackState.audioQueue.size > 1) {
                                        IconButton(onClick = { viewModel.removeFromQueue(index) }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove from queue")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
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

    // Save Custom EQ Preset Dialog
    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save Custom EQ Preset") },
            text = {
                OutlinedTextField(
                    value = newPresetName,
                    onValueChange = { newPresetName = it },
                    label = { Text("Preset name (e.g., Late Night)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCustomEqPreset(newPresetName)
                    newPresetName = ""
                    showSavePresetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }

    // 5-Band Equalizer, Custom Presets, Honest Device FX Support & Sleep Timer Bottom Sheet
    if (showEqualizerSheet) {
        val builtInPresets = listOf("Flat", "Rock", "Pop", "Classical", "Bass Boost", "Cinema")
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
                            Text("Audio Equalizer & DSP", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (eqState.isHardwareSupported) {
                                    "Hardware Android AudioFX attached"
                                } else {
                                    "Start audio playback to attach device hardware EQ"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (eqState.isHardwareSupported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
                        builtInPresets.forEach { preset ->
                            FilterChip(
                                selected = eqState.enabled && eqState.presetName == preset,
                                onClick = { viewModel.playerEngine.applyEqPreset(preset) },
                                label = { Text(preset) }
                            )
                        }
                    }
                }
                if (customPresets.isNotEmpty()) {
                    item {
                        Text("Your Saved Presets", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            customPresets.forEach { custom ->
                                FilterChip(
                                    selected = eqState.presetName == custom.name,
                                    onClick = { viewModel.applyCustomEqPreset(custom) },
                                    label = { Text(custom.name) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Delete preset",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { viewModel.deleteCustomEqPreset(custom) }
                                        )
                                    }
                                )
                            }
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
                    OutlinedButton(
                        onClick = { showSavePresetDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("save_custom_eq_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Current Settings as Custom Preset")
                    }
                }
                item {
                    HorizontalDivider()
                    Text(
                        text = if (eqState.virtualizerSupported) {
                            "3D Virtualizer • ${eqState.virtualizerStrength / 10}%"
                        } else "3D Virtualizer (Device support activates during playback)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = eqState.virtualizerStrength.toFloat(),
                        onValueChange = { viewModel.playerEngine.setVirtualizerStrength(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = !eqState.isHardwareSupported || eqState.virtualizerSupported
                    )
                    Text(
                        text = if (eqState.bassBoostSupported) {
                            "Bass Boost • ${eqState.bassBoostStrength / 10}%"
                        } else "Bass Boost (Device support activates during playback)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = eqState.bassBoostStrength.toFloat(),
                        onValueChange = { viewModel.playerEngine.setBassBoostStrength(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = !eqState.isHardwareSupported || eqState.bassBoostSupported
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
private fun EmptySubTabHint(message: String) {
    LiquidGlassCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp)
        )
    }
}

@Composable
private fun AudioTrackRow(
    track: MediaItemEntity,
    isPlayingCurrent: Boolean,
    extraBadge: String? = null,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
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
                    FormatBadge(text = extraBadge ?: track.formatExtension)
                    Text(
                        text = "${track.artist} • ${FormatUtils.formatDuration(track.durationMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Toggle favorite",
                    tint = if (track.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
