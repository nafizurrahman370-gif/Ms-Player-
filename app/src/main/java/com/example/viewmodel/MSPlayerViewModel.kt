package com.example.viewmodel

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConversionJobEntity
import com.example.data.local.DownloadTaskEntity
import com.example.data.local.MSPlayerDatabase
import com.example.data.local.MediaItemEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemCrossRef
import com.example.data.local.PreferencesRepository
import com.example.data.local.VaultItemEntity
import com.example.data.model.AudioBitrate
import com.example.data.model.AudioTrackOption
import com.example.data.model.ConversionStatus
import com.example.data.model.DecoderMode
import com.example.data.model.EqualizerState
import com.example.data.model.MediaType
import com.example.data.model.OnlineSubtitleResult
import com.example.data.model.PlayerPreferences
import com.example.data.model.SortDirection
import com.example.data.model.SortField
import com.example.data.model.SubtitleConfig
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.VaultLockType
import com.example.data.repository.MediaRepository
import com.example.player.MSPlayerEngine
import com.example.player.PlaybackUiState
import com.example.player.SubtitleParser
import com.example.tools.DownloadManagerEngine
import com.example.tools.LocalTransferServer
import com.example.tools.TransferServerState
import com.example.tools.VideoToAudioConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class MainTab { VIDEO, MUSIC, TOOLS, SETTINGS }

enum class VideoFilterChip(val label: String) {
    ALL("All"),
    HD_4K("HD / 4K"),
    RECENT("Recent"),
    FAVORITES("Favorites"),
    DOWNLOADS("Downloads")
}

data class VideoLibraryUiState(
    val searchQuery: String = "",
    val isFolderView: Boolean = false,
    val selectedFolder: String? = null,
    val activeChip: VideoFilterChip = VideoFilterChip.ALL,
    val sortField: SortField = SortField.DATE,
    val sortDirection: SortDirection = SortDirection.DESC,
    val selectedIds: Set<Long> = emptySet(),
    val isScanning: Boolean = false
)

class MSPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MSPlayerDatabase.getInstance(application)
    val preferencesRepository = PreferencesRepository(application)
    val mediaRepository = MediaRepository(
        context = application,
        mediaDao = db.mediaDao(),
        historyDao = db.historyDao(),
        playlistDao = db.playlistDao(),
        vaultDao = db.vaultDao(),
        toolsDao = db.toolsDao()
    )
    val playerEngine = MSPlayerEngine(application)
    val downloadEngine = DownloadManagerEngine(db.toolsDao(), mediaRepository)
    val transferServer = LocalTransferServer(application)

    val preferences: StateFlow<PlayerPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerPreferences())

    val videos: StateFlow<List<MediaItemEntity>> = mediaRepository.videosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audios: StateFlow<List<MediaItemEntity>> = mediaRepository.audiosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVisibleMedia: StateFlow<List<MediaItemEntity>> = mediaRepository.allVisibleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<PlaybackHistoryEntity>> = mediaRepository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = mediaRepository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistCrossRefs: StateFlow<List<PlaylistItemCrossRef>> = mediaRepository.playlistCrossRefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultItems: StateFlow<List<VaultItemEntity>> = mediaRepository.vaultItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadTaskEntity>> = mediaRepository.downloadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversions: StateFlow<List<ConversionJobEntity>> = mediaRepository.conversionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackState: StateFlow<PlaybackUiState> = playerEngine.playbackState
    val equalizerState: StateFlow<EqualizerState> = playerEngine.equalizerState
    val transferState: StateFlow<TransferServerState> = transferServer.state

    private val _activeTab = MutableStateFlow(MainTab.VIDEO)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _isFullScreenVideoOpen = MutableStateFlow(false)
    val isFullScreenVideoOpen: StateFlow<Boolean> = _isFullScreenVideoOpen.asStateFlow()

    private val _isFloatingOverlayOpen = MutableStateFlow(false)
    val isFloatingOverlayOpen: StateFlow<Boolean> = _isFloatingOverlayOpen.asStateFlow()

    private val _isVaultScreenOpen = MutableStateFlow(false)
    val isVaultScreenOpen: StateFlow<Boolean> = _isVaultScreenOpen.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _videoUiState = MutableStateFlow(VideoLibraryUiState())
    val videoUiState: StateFlow<VideoLibraryUiState> = _videoUiState.asStateFlow()

    private val _onlineSubtitles = MutableStateFlow<List<OnlineSubtitleResult>>(emptyList())
    val onlineSubtitles: StateFlow<List<OnlineSubtitleResult>> = _onlineSubtitles.asStateFlow()

    private val _isSearchingSubtitles = MutableStateFlow(false)
    val isSearchingSubtitles: StateFlow<Boolean> = _isSearchingSubtitles.asStateFlow()

    private val _hasVideoPermission = MutableStateFlow(false)
    val hasVideoPermission: StateFlow<Boolean> = _hasVideoPermission.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val mediaStoreObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scanDeviceLibrary(silent = true)
        }
    }

    init {
        playerEngine.onSavePosition = { uri, title, type, dur, pos ->
            viewModelScope.launch {
                mediaRepository.recordPlayback(uri, title, type, dur, pos)
            }
        }
        runCatching {
            val resolver = getApplication<Application>().contentResolver
            resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, mediaStoreObserver)
            resolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, mediaStoreObserver)
        }
        viewModelScope.launch {
            mediaRepository.syncInternalMediaFiles()
        }
        viewModelScope.launch {
            preferences.collect { pref ->
                playerEngine.setSubtitleSyncDelay(pref.subtitleConfig.syncDelayMs)
            }
        }
    }

    fun onPermissionsEvaluated(videoGranted: Boolean, audioGranted: Boolean) {
        val newlyGranted = (!(_hasVideoPermission.value) && videoGranted) || (!(_hasAudioPermission.value) && audioGranted)
        _hasVideoPermission.value = videoGranted
        _hasAudioPermission.value = audioGranted
        if (videoGranted || audioGranted) {
            scanDeviceLibrary(silent = !newlyGranted)
        }
    }

    fun scanDeviceLibrary(silent: Boolean = false) {
        val scanV = _hasVideoPermission.value
        val scanA = _hasAudioPermission.value
        viewModelScope.launch {
            _videoUiState.update { it.copy(isScanning = true) }
            val (vCount, aCount) = mediaRepository.scanDeviceMediaStore(scanVideo = scanV, scanAudio = scanA)
            _videoUiState.update { it.copy(isScanning = false) }
            if (!silent && (vCount > 0 || aCount > 0)) {
                emitMessage("Synced $vCount videos & $aCount music tracks")
            }
        }
    }

    fun emitMessage(message: String) {
        _toastMessage.tryEmit(message)
    }

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
    }

    // --- Media Import & Scanning ---

    fun importVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _videoUiState.update { it.copy(isScanning = true) }
            val count = mediaRepository.importMediaUris(uris, MediaType.VIDEO, "Imported Videos")
            _videoUiState.update { it.copy(isScanning = false) }
            emitMessage("Imported $count video${if (count == 1) "" else "s"}")
        }
    }

    fun importAudios(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = mediaRepository.importMediaUris(uris, MediaType.AUDIO, "Local Audio")
            emitMessage("Imported $count audio track${if (count == 1) "" else "s"}")
        }
    }

    fun scanFolder(treeUri: Uri) {
        viewModelScope.launch {
            _videoUiState.update { it.copy(isScanning = true) }
            val count = mediaRepository.scanSafFolder(treeUri)
            _videoUiState.update { it.copy(isScanning = false) }
            emitMessage(if (count > 0) "Indexed $count media files from folder" else "No supported media found in folder")
        }
    }

    // --- Video Library Filtering & Batch Actions ---

    fun setVideoSearchQuery(query: String) = _videoUiState.update { it.copy(searchQuery = query) }
    fun toggleFolderView(folderView: Boolean) =
        _videoUiState.update { it.copy(isFolderView = folderView, selectedFolder = null) }

    fun selectFolder(folder: String?) = _videoUiState.update { it.copy(selectedFolder = folder) }
    fun selectVideoChip(chip: VideoFilterChip) = _videoUiState.update { it.copy(activeChip = chip) }
    fun setSort(field: SortField, direction: SortDirection) =
        _videoUiState.update { it.copy(sortField = field, sortDirection = direction) }

    fun toggleSelection(id: Long) {
        _videoUiState.update { st ->
            val next = if (id in st.selectedIds) st.selectedIds - id else st.selectedIds + id
            st.copy(selectedIds = next)
        }
    }

    fun clearSelection() = _videoUiState.update { it.copy(selectedIds = emptySet()) }

    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch {
            mediaRepository.setFavorite(item.id, !item.isFavorite)
        }
    }

    fun renameMedia(id: Long, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            mediaRepository.renameMedia(id, newTitle)
            emitMessage("Renamed to $newTitle")
        }
    }

    fun deleteSelectedVideos() {
        val ids = _videoUiState.value.selectedIds
        if (ids.isEmpty()) return
        val targets = videos.value.filter { it.id in ids }
        viewModelScope.launch {
            mediaRepository.deleteMediaItems(targets)
            clearSelection()
            emitMessage("Removed ${targets.size} video${if (targets.size == 1) "" else "s"}")
        }
    }

    fun deleteSingleMedia(item: MediaItemEntity) {
        viewModelScope.launch {
            mediaRepository.deleteMediaItems(listOf(item))
            emitMessage("Removed ${item.title}")
        }
    }

    fun hideItemsToVault(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            var hidden = 0
            for (item in items) {
                if (mediaRepository.hideToVault(item)) hidden++
            }
            clearSelection()
            emitMessage("Moved $hidden item${if (hidden == 1) "" else "s"} into Private Vault")
        }
    }

    // --- Playback Actions ---

    fun playVideo(item: MediaItemEntity) {
        val pref = preferences.value
        val resumeMs = if (pref.autoResumePlayback && item.lastPositionMs > 2000L && item.lastPositionMs < item.durationMs - 3000L) {
            item.lastPositionMs
        } else 0L
        playerEngine.playMedia(
            uri = item.uri,
            title = item.title,
            artist = item.folderName,
            mediaType = MediaType.VIDEO,
            resumePositionMs = resumeMs,
            decoderMode = pref.defaultDecoder
        )
        item.externalSubtitleUri?.let { subUri ->
            loadLocalSubtitle(Uri.parse(subUri), saveToItem = false)
        }
        _isFloatingOverlayOpen.value = false
        _isFullScreenVideoOpen.value = true
    }

    fun playVaultVideo(vaultItem: VaultItemEntity) {
        val uri = Uri.fromFile(File(vaultItem.vaultFilePath)).toString()
        playerEngine.playMedia(
            uri = uri,
            title = vaultItem.originalTitle,
            artist = "Private Vault",
            mediaType = MediaType.VIDEO,
            resumePositionMs = 0L,
            decoderMode = preferences.value.defaultDecoder
        )
        _isFloatingOverlayOpen.value = false
        _isFullScreenVideoOpen.value = true
    }

    fun playStreamUrl(url: String, title: String = "") {
        val clean = url.trim()
        if (clean.isBlank()) {
            emitMessage("Enter a valid HLS, DASH, or HTTP/HTTPS video URL")
            return
        }
        val label = title.ifBlank { clean.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" } }
        playerEngine.playMedia(
            uri = clean,
            title = label,
            artist = "Network Stream",
            mediaType = MediaType.STREAM,
            resumePositionMs = 0L,
            decoderMode = preferences.value.defaultDecoder
        )
        _isFloatingOverlayOpen.value = false
        _isFullScreenVideoOpen.value = true
    }

    fun playFromHistory(entry: PlaybackHistoryEntity) {
        val isAudio = entry.mediaType == MediaType.AUDIO
        playerEngine.playMedia(
            uri = entry.uri,
            title = entry.title,
            artist = if (isAudio) "Music" else "Resume",
            mediaType = entry.mediaType,
            resumePositionMs = entry.positionMs,
            decoderMode = preferences.value.defaultDecoder
        )
        if (!isAudio) {
            _isFloatingOverlayOpen.value = false
            _isFullScreenVideoOpen.value = true
        }
    }

    fun playAudio(item: MediaItemEntity) {
        playerEngine.playMedia(
            uri = item.uri,
            title = item.title,
            artist = item.artist,
            mediaType = MediaType.AUDIO,
            resumePositionMs = 0L,
            decoderMode = preferences.value.defaultDecoder
        )
        _isFullScreenVideoOpen.value = false
        _isFloatingOverlayOpen.value = false
    }

    fun playNextAudio() {
        val list = audios.value
        if (list.isEmpty()) return
        val currentUri = playbackState.value.currentUri
        val idx = list.indexOfFirst { it.uri == currentUri }
        val next = list[(idx + 1) % list.size]
        playAudio(next)
    }

    fun playPreviousAudio() {
        val list = audios.value
        if (list.isEmpty()) return
        val currentUri = playbackState.value.currentUri
        val idx = list.indexOfFirst { it.uri == currentUri }
        val prev = list[if (idx <= 0) list.lastIndex else idx - 1]
        playAudio(prev)
    }

    fun closeFullScreenPlayer(keepBackgroundAudio: Boolean = false) {
        if (keepBackgroundAudio) {
            playerEngine.setBackgroundAudioMode(true)
            emitMessage("Playing audio in background")
        } else {
            playerEngine.saveCurrentPosition()
            playerEngine.pause()
        }
        _isFullScreenVideoOpen.value = false
    }

    fun minimizeToFloatingWindow() {
        _isFullScreenVideoOpen.value = false
        _isFloatingOverlayOpen.value = true
    }

    fun expandFloatingWindow() {
        _isFloatingOverlayOpen.value = false
        _isFullScreenVideoOpen.value = true
    }

    fun closeFloatingWindow() {
        playerEngine.saveCurrentPosition()
        playerEngine.pause()
        _isFloatingOverlayOpen.value = false
    }

    fun switchDecoder(mode: DecoderMode) {
        playerEngine.switchDecoder(mode)
        emitMessage("Switched decoder to ${mode.label}")
    }

    fun selectAudioTrack(option: AudioTrackOption) = playerEngine.selectAudioTrack(option)
    fun selectSubtitleTrack(option: SubtitleTrackOption?) = playerEngine.selectSubtitleTrack(option)

    // --- Subtitles ---

    fun loadLocalSubtitle(uri: Uri, saveToItem: Boolean = true) {
        viewModelScope.launch {
            val cues = SubtitleParser.parseFromUri(getApplication(), uri)
            if (cues.isNotEmpty()) {
                playerEngine.setExternalSubtitleCues(cues)
                if (saveToItem) {
                    playbackState.value.currentUri?.let { mediaUri ->
                        mediaRepository.setExternalSubtitle(mediaUri, uri.toString())
                    }
                }
                emitMessage("Loaded ${cues.size} subtitle cues")
            } else {
                emitMessage("Could not parse subtitle file (supports SRT, VTT, ASS/SSA)")
            }
        }
    }

    fun searchOnlineSubtitles(query: String, language: String = "eng") {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isSearchingSubtitles.value = true
            val result = SubtitleParser.searchOnlineSubtitles(query, language)
            _isSearchingSubtitles.value = false
            result.onSuccess { list ->
                _onlineSubtitles.value = list
                if (list.isEmpty()) emitMessage("No subtitles found for \"$query\"")
            }.onFailure { err ->
                emitMessage("Subtitle search failed: ${err.localizedMessage ?: "Network unavailable"}")
            }
        }
    }

    fun applyOnlineSubtitle(result: OnlineSubtitleResult) {
        viewModelScope.launch {
            val downloaded = SubtitleParser.downloadSubtitleCues(result.downloadUrl)
            downloaded.onSuccess { cues ->
                if (cues.isNotEmpty()) {
                    playerEngine.setExternalSubtitleCues(cues)
                    emitMessage("Applied ${result.title} (${cues.size} cues)")
                } else {
                    emitMessage("Subtitle file format not supported")
                }
            }.onFailure {
                emitMessage("Could not download subtitle: ${it.localizedMessage}")
            }
        }
    }

    fun updateSubtitleConfig(config: SubtitleConfig) {
        viewModelScope.launch {
            preferencesRepository.updateSubtitleConfig(config)
            playerEngine.setSubtitleSyncDelay(config.syncDelayMs)
        }
    }

    // --- Playlists ---

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            mediaRepository.createPlaylist(name)
            emitMessage("Created playlist \"$name\"")
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { mediaRepository.deletePlaylist(id) }
    }

    fun addTrackToPlaylist(playlistId: Long, mediaId: Long) {
        viewModelScope.launch {
            mediaRepository.addTrackToPlaylist(playlistId, mediaId)
            emitMessage("Added to playlist")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, mediaId: Long) {
        viewModelScope.launch { mediaRepository.removeTrackFromPlaylist(playlistId, mediaId) }
    }

    // --- Video to Audio Converter ---

    fun startVideoToAudioConversion(source: MediaItemEntity, bitrate: AudioBitrate, formatLabel: String = "M4A") {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanTitle = source.title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "extracted_audio" }
            val outFile = File(mediaRepository.convertedAudioDir, "${cleanTitle}_${bitrate.kbps}k.m4a")
            val jobId = db.toolsDao().insertConversion(
                ConversionJobEntity(
                    sourceUri = source.uri,
                    sourceTitle = source.title,
                    outputFilePath = outFile.absolutePath,
                    outputTitle = "${source.title} (${bitrate.kbps}kbps)",
                    bitrateKbps = bitrate.kbps,
                    format = formatLabel,
                    progress = 0f,
                    status = ConversionStatus.CONVERTING
                )
            )
            emitMessage("Extracting audio from ${source.title}...")

            val result = VideoToAudioConverter.extractAudio(
                context = getApplication(),
                sourceUri = Uri.parse(source.uri),
                outputFile = outFile,
                onProgress = { progress ->
                    viewModelScope.launch(Dispatchers.IO) {
                        db.toolsDao().updateConversionProgress(jobId, progress, ConversionStatus.CONVERTING)
                    }
                }
            )
            result.onSuccess { file ->
                db.toolsDao().updateConversionProgress(jobId, 1f, ConversionStatus.COMPLETED)
                mediaRepository.registerLocalFile(file, MediaType.AUDIO, "Converted Audio")
                emitMessage("Audio saved to Music Studio: ${file.name}")
            }.onFailure { err ->
                db.toolsDao().updateConversionProgress(
                    jobId,
                    0f,
                    ConversionStatus.FAILED,
                    err.localizedMessage ?: "Extraction failed"
                )
                emitMessage("Conversion failed: ${err.localizedMessage}")
            }
        }
    }

    fun deleteConversionJob(job: ConversionJobEntity) {
        viewModelScope.launch { db.toolsDao().deleteConversion(job.id) }
    }

    // --- Downloads & P2P Transfer ---

    fun startDownload(url: String, fileName: String? = null) {
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            emitMessage("Please enter a valid HTTP or HTTPS direct media URL")
            return
        }
        downloadEngine.enqueueDownload(url, fileName)
        emitMessage("Download started")
    }

    fun startOfflineTransfer(item: MediaItemEntity) {
        transferServer.startSharing(Uri.parse(item.uri), item.displayName, item.mimeType)
    }

    fun stopOfflineTransfer() = transferServer.stopSharing()

    // --- Private Vault ---

    fun openPrivateVault() {
        _isVaultUnlocked.value = false
        _isVaultScreenOpen.value = true
    }

    fun closePrivateVault() {
        _isVaultScreenOpen.value = false
        _isVaultUnlocked.value = false
    }

    fun unlockVault() {
        _isVaultUnlocked.value = true
    }

    fun configureVaultLock(
        lockType: VaultLockType,
        secret: String,
        securityQuestion: String,
        answer: String,
        biometricEnabled: Boolean
    ) {
        viewModelScope.launch {
            preferencesRepository.configureVaultLock(lockType, secret, securityQuestion, answer, biometricEnabled)
            _isVaultUnlocked.value = true
            emitMessage("Private Vault security saved")
        }
    }

    fun verifyVaultSecret(input: String): Boolean {
        val ok = preferencesRepository.verifySecret(input, preferences.value.vaultSecretHash)
        if (ok) _isVaultUnlocked.value = true
        return ok
    }

    fun verifyVaultSecurityAnswer(answer: String): Boolean {
        return preferencesRepository.verifySecurityAnswer(answer, preferences.value.vaultSecurityAnswerHash)
    }

    fun restoreFromVault(vaultItem: VaultItemEntity) {
        viewModelScope.launch {
            val ok = mediaRepository.restoreFromVault(vaultItem)
            emitMessage(if (ok) "Restored ${vaultItem.originalTitle} to library" else "Could not restore file")
        }
    }

    fun deleteVaultItem(vaultItem: VaultItemEntity) {
        viewModelScope.launch {
            mediaRepository.deleteVaultItemPermanently(vaultItem)
            emitMessage("Permanently deleted from Private Vault")
        }
    }

    // --- Settings Mutations ---

    fun setDarkTheme(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDarkTheme(enabled) }
    fun setDefaultDecoder(mode: DecoderMode) = viewModelScope.launch { preferencesRepository.setDefaultDecoder(mode) }
    fun setGestureSettings(brightness: Boolean, volume: Boolean, seek: Boolean, skipSec: Int) =
        viewModelScope.launch { preferencesRepository.setGestureSettings(brightness, volume, seek, skipSec) }

    fun setAutoResume(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAutoResume(enabled) }
    fun setHighRefreshRate(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setHighRefreshRate(enabled) }
    fun setVaultBiometric(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setVaultBiometric(enabled) }
    fun clearPlaybackHistory() = viewModelScope.launch {
        mediaRepository.clearHistory()
        emitMessage("Playback history cleared")
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            getApplication<Application>().contentResolver.unregisterContentObserver(mediaStoreObserver)
        }
        transferServer.stopSharing()
        playerEngine.release()
    }
}
