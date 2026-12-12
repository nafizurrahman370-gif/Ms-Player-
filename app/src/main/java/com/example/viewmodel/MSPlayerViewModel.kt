package com.example.viewmodel

import android.app.Activity
import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConversionJobEntity
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.DownloadTaskEntity
import com.example.data.local.MSPlayerDatabase
import com.example.data.local.MediaItemEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemCrossRef
import com.example.data.local.PreferencesRepository
import com.example.data.local.TransferHistoryEntity
import com.example.data.local.VaultItemEntity
import com.example.data.model.AccentPalette
import com.example.data.model.AppFontStyle
import com.example.data.model.AudioBitrate
import com.example.data.model.AudioOutputFormat
import com.example.data.model.AudioTrackOption
import com.example.data.model.ConversionStatus
import com.example.data.model.DecoderMode
import com.example.data.model.EqualizerState
import com.example.data.model.MediaType
import com.example.data.model.OnlineSubtitleResult
import com.example.data.model.OrientationPreference
import com.example.data.model.PlayerPreferences
import com.example.data.model.SortDirection
import com.example.data.model.SortField
import com.example.data.model.SubtitleConfig
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.VaultLockType
import com.example.data.model.VideoMetadataDetails
import com.example.data.repository.MediaRepository
import com.msplayer.shared.ThemeMode
import com.example.monetization.ConsentUiState
import com.example.monetization.MonetizationManager
import com.example.monetization.PremiumEntitlementState
import com.example.player.MSPlayerEngine
import com.example.player.PlaybackUiState
import com.example.player.SubtitleParser
import com.example.tools.DownloadManagerEngine
import com.example.tools.LocalTransferServer
import com.example.tools.SharedTransferFile
import com.example.tools.TransferServerState
import com.example.tools.VideoCompressor
import com.example.tools.VideoToAudioConverter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class MainTab { HOME, VIDEOS, MUSIC, FILES, ME }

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
    val monetizationManager = MonetizationManager(application)

    val preferences: StateFlow<PlayerPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerPreferences())

    val videos: StateFlow<List<MediaItemEntity>> = mediaRepository.videosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audios: StateFlow<List<MediaItemEntity>> = mediaRepository.audiosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVisibleMedia: StateFlow<List<MediaItemEntity>> = mediaRepository.allVisibleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedMedia: StateFlow<List<MediaItemEntity>> = mediaRepository.trashedFlow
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

    val transferHistory: StateFlow<List<TransferHistoryEntity>> = mediaRepository.transferHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customEqPresets: StateFlow<List<CustomEqPresetEntity>> = mediaRepository.customEqPresetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackState: StateFlow<PlaybackUiState> = playerEngine.playbackState
    val equalizerState: StateFlow<EqualizerState> = playerEngine.equalizerState
    val transferState: StateFlow<TransferServerState> = transferServer.state
    val consentState: StateFlow<ConsentUiState> = monetizationManager.consentState
    val premiumState: StateFlow<PremiumEntitlementState> = monetizationManager.entitlementState

    // Distinct boolean state so browsing screens never recompose on 250ms playback ticks
    val isAudioPlaybackActive: StateFlow<Boolean> = playbackState
        .map { it.isPlaying && (it.mediaType == MediaType.AUDIO || it.isBackgroundAudioMode) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _activeTab = MutableStateFlow(MainTab.HOME)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _homeSearchQuery = MutableStateFlow("")
    val homeSearchQuery: StateFlow<String> = _homeSearchQuery.asStateFlow()

    private val _isFullScreenVideoOpen = MutableStateFlow(false)
    val isFullScreenVideoOpen: StateFlow<Boolean> = _isFullScreenVideoOpen.asStateFlow()

    private val _isFloatingOverlayOpen = MutableStateFlow(false)
    val isFloatingOverlayOpen: StateFlow<Boolean> = _isFloatingOverlayOpen.asStateFlow()

    private val _isVaultScreenOpen = MutableStateFlow(false)
    val isVaultScreenOpen: StateFlow<Boolean> = _isVaultScreenOpen.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _isAppLockGateOpen = MutableStateFlow(false)
    val isAppLockGateOpen: StateFlow<Boolean> = _isAppLockGateOpen.asStateFlow()

    private val _activeVaultImagePreview = MutableStateFlow<Pair<String, File>?>(null)
    val activeVaultImagePreview: StateFlow<Pair<String, File>?> = _activeVaultImagePreview.asStateFlow()

    private val _videoUiState = MutableStateFlow(VideoLibraryUiState())
    val videoUiState: StateFlow<VideoLibraryUiState> = _videoUiState.asStateFlow()

    private val _inspectedMetadata = MutableStateFlow<VideoMetadataDetails?>(null)
    val inspectedMetadata: StateFlow<VideoMetadataDetails?> = _inspectedMetadata.asStateFlow()

    private val _isOptimizingVideo = MutableStateFlow(false)
    val isOptimizingVideo: StateFlow<Boolean> = _isOptimizingVideo.asStateFlow()

    private val _optimizationProgress = MutableStateFlow(0f)
    val optimizationProgress: StateFlow<Float> = _optimizationProgress.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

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

    private val activeConversionJobs = ConcurrentHashMap<Long, Job>()
    private var optimizationJob: Job? = null
    private var scanJob: Job? = null
    private var observerDebounceJob: Job? = null

    private val mediaStoreObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            observerDebounceJob?.cancel()
            observerDebounceJob = viewModelScope.launch {
                delay(1500L)
                scanDeviceLibrary(silent = true)
            }
        }
    }

    init {
        playerEngine.onSavePosition = { uri, title, type, dur, pos, inc ->
            viewModelScope.launch {
                mediaRepository.recordPlayback(uri, title, type, dur, pos, incrementPlayCount = inc)
            }
        }
        runCatching {
            val resolver = getApplication<Application>().contentResolver
            resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, mediaStoreObserver)
            resolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, mediaStoreObserver)
        }
        viewModelScope.launch(Dispatchers.IO) {
            mediaRepository.syncInternalMediaFiles()
            _cacheSizeBytes.value = mediaRepository.getCacheSizeBytes()
            val initialPrefs = preferencesRepository.preferencesFlow.first()
            if (initialPrefs.appLockEnabled && initialPrefs.vaultSecretHash.isNotBlank()) {
                _isAppLockGateOpen.value = true
            }
        }
        viewModelScope.launch {
            preferences.collect { pref ->
                playerEngine.setSubtitleSyncDelay(pref.subtitleConfig.syncDelayMs)
                playerEngine.updateAudioFocusPreference(pref.audioFocusEnabled)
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
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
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

    fun setHomeSearchQuery(query: String) {
        _homeSearchQuery.value = query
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

    fun moveSelectedVideosToTrash() {
        val ids = _videoUiState.value.selectedIds
        if (ids.isEmpty()) return
        val targets = videos.value.filter { it.id in ids }
        viewModelScope.launch {
            mediaRepository.moveToTrash(targets)
            clearSelection()
            emitMessage("Moved ${targets.size} video${if (targets.size == 1) "" else "s"} to Recently Deleted")
        }
    }

    fun moveSingleToTrash(item: MediaItemEntity) {
        viewModelScope.launch {
            mediaRepository.moveToTrash(listOf(item))
            emitMessage("Moved ${item.title} to Recently Deleted")
        }
    }

    fun restoreFromTrash(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            mediaRepository.restoreFromTrash(items)
            emitMessage("Restored ${items.size} item${if (items.size == 1) "" else "s"}")
        }
    }

    fun permanentlyDeleteTrashed(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            mediaRepository.deleteMediaItemsPermanently(items)
            emitMessage("Permanently removed ${items.size} item${if (items.size == 1) "" else "s"}")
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
            emitMessage("Encrypted $hidden item${if (hidden == 1) "" else "s"} into Private Vault")
        }
    }

    fun hideUrisToVault(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var hidden = 0
            for (uri in uris) {
                if (mediaRepository.hideUriToVault(uri)) hidden++
            }
            emitMessage(
                if (hidden > 0) "Encrypted $hidden item${if (hidden == 1) "" else "s"} into Private Vault"
                else "Could not encrypt selected media"
            )
        }
    }

    // --- Video Metadata & Optimizer ---

    fun inspectVideoMetadata(item: MediaItemEntity) {
        viewModelScope.launch {
            _inspectedMetadata.value = VideoCompressor.inspectVideoMetadata(getApplication(), item)
        }
    }

    fun inspectCurrentPlaybackVideo() {
        val currentUri = playbackState.value.currentUri ?: return
        val existing = videos.value.firstOrNull { it.uri == currentUri }
        if (existing != null) {
            inspectVideoMetadata(existing)
        } else {
            val st = playbackState.value
            _inspectedMetadata.value = VideoMetadataDetails(
                title = st.title,
                resolution = if (st.videoWidth > 0 && st.videoHeight > 0) "${st.videoWidth}x${st.videoHeight}" else "Adaptive",
                durationLabel = com.example.util.FormatUtils.formatDuration(st.durationMs),
                sizeLabel = "Stream / External",
                videoCodec = st.decoderMode.label,
                audioCodec = st.audioTracks.firstOrNull { it.isSelected }?.label ?: "Stereo",
                bitrateLabel = "Adaptive",
                frameRateLabel = "Auto",
                folderName = st.artist.ifBlank { "Stream" },
                pathOrUri = currentUri
            )
        }
    }

    fun clearInspectedMetadata() {
        _inspectedMetadata.value = null
    }

    fun optimizeVideo(item: MediaItemEntity, stripAudio: Boolean) {
        if (_isOptimizingVideo.value) return
        optimizationJob = viewModelScope.launch {
            _isOptimizingVideo.value = true
            _optimizationProgress.value = 0f
            val result = VideoCompressor.optimizeVideoContainer(
                context = getApplication(),
                sourceUri = Uri.parse(item.uri),
                outputDir = mediaRepository.optimizedVideosDir,
                baseName = item.title,
                stripAudio = stripAudio,
                onProgress = { p -> _optimizationProgress.value = p }
            )
            _isOptimizingVideo.value = false
            result.onSuccess { outFile ->
                mediaRepository.registerLocalFile(outFile, MediaType.VIDEO, "Optimized Videos")
                emitMessage("Saved optimized MP4: ${outFile.name}")
            }.onFailure { err ->
                if (err is CancellationException) {
                    emitMessage("Video optimization cancelled")
                } else {
                    emitMessage("Optimization failed: ${err.localizedMessage}")
                }
            }
        }
    }

    fun cancelVideoOptimization() {
        optimizationJob?.cancel()
        optimizationJob = null
        _isOptimizingVideo.value = false
        _optimizationProgress.value = 0f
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
            decoderMode = pref.defaultDecoder,
            initialSpeed = pref.defaultPlaybackSpeed
        )
        item.externalSubtitleUri?.let { subUri ->
            loadLocalSubtitle(Uri.parse(subUri), saveToItem = false)
        }
        _isFloatingOverlayOpen.value = false
        _isFullScreenVideoOpen.value = true
    }

    fun playNextVideo() {
        val excluded = preferences.value.excludedFolders
        val list = videos.value.filterNot { it.folderName in excluded }
        if (list.isEmpty()) return
        val currentUri = playbackState.value.currentUri
        val idx = list.indexOfFirst { it.uri == currentUri }
        val next = list[(idx + 1) % list.size]
        playVideo(next)
    }

    fun playPreviousVideo() {
        val excluded = preferences.value.excludedFolders
        val list = videos.value.filterNot { it.folderName in excluded }
        if (list.isEmpty()) return
        val currentUri = playbackState.value.currentUri
        val idx = list.indexOfFirst { it.uri == currentUri }
        val prev = list[if (idx <= 0) list.lastIndex else idx - 1]
        playVideo(prev)
    }

    fun openVaultItem(vaultItem: VaultItemEntity) {
        viewModelScope.launch {
            val file = mediaRepository.prepareVaultFileForPlayback(vaultItem)
            if (file == null) {
                emitMessage("Could not decrypt vault item")
                return@launch
            }
            if (vaultItem.mimeType.startsWith("image/")) {
                _activeVaultImagePreview.value = vaultItem.originalTitle to file
            } else {
                val uri = Uri.fromFile(file).toString()
                playerEngine.playMedia(
                    uri = uri,
                    title = vaultItem.originalTitle,
                    artist = "Private Vault",
                    mediaType = MediaType.VIDEO,
                    resumePositionMs = 0L,
                    decoderMode = preferences.value.defaultDecoder,
                    initialSpeed = preferences.value.defaultPlaybackSpeed
                )
                _isFloatingOverlayOpen.value = false
                _isFullScreenVideoOpen.value = true
            }
        }
    }

    fun dismissVaultImagePreview() {
        _activeVaultImagePreview.value = null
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
            decoderMode = preferences.value.defaultDecoder,
            initialSpeed = preferences.value.defaultPlaybackSpeed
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
            decoderMode = preferences.value.defaultDecoder,
            initialSpeed = if (isAudio) 1.0f else preferences.value.defaultPlaybackSpeed
        )
        if (!isAudio) {
            _isFloatingOverlayOpen.value = false
            _isFullScreenVideoOpen.value = true
        }
    }

    fun playAudio(item: MediaItemEntity, queueContext: List<MediaItemEntity>? = null) {
        val sourceList = (queueContext ?: audios.value).ifEmpty { listOf(item) }
        val startIdx = sourceList.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
        playerEngine.playAudioQueue(sourceList, startIdx)
        _isFullScreenVideoOpen.value = false
        _isFloatingOverlayOpen.value = false
    }

    fun playNextAudio() {
        if (playerEngine.skipToNextInQueue()) return
        val list = audios.value
        if (list.isEmpty()) return
        val currentUri = playbackState.value.currentUri
        val idx = list.indexOfFirst { it.uri == currentUri }
        playAudio(list[(idx + 1) % list.size], list)
    }

    fun playPreviousAudio() {
        if (playerEngine.skipToPreviousInQueue()) return
        val list = audios.value
        if (list.isEmpty()) return
        val currentUri = playbackState.value.currentUri
        val idx = list.indexOfFirst { it.uri == currentUri }
        playAudio(list[if (idx <= 0) list.lastIndex else idx - 1], list)
    }

    fun toggleShuffle() {
        playerEngine.toggleShuffle()
        emitMessage(if (playbackState.value.shuffleEnabled) "Shuffle On" else "Shuffle Off")
    }

    fun cycleRepeatMode() {
        val next = playerEngine.cycleRepeatMode()
        emitMessage("Repeat: ${next.label}")
    }

    fun playQueueIndex(index: Int) = playerEngine.playQueueIndex(index)
    fun removeFromQueue(index: Int) = playerEngine.removeFromQueue(index)

    fun saveCustomEqPreset(name: String) {
        if (name.isBlank()) return
        val eq = equalizerState.value
        viewModelScope.launch {
            mediaRepository.saveCustomEqPreset(
                name = name,
                bandLevelsMb = eq.bands.map { it.levelMb },
                bassBoost = eq.bassBoostStrength,
                virtualizer = eq.virtualizerStrength
            )
            emitMessage("Saved EQ preset \"$name\"")
        }
    }

    fun applyCustomEqPreset(preset: CustomEqPresetEntity) {
        val levels = preset.bandLevelsCsv.split(",").mapNotNull { it.trim().toShortOrNull() }
        playerEngine.applyCustomEqPreset(preset.name, levels, preset.bassBoost, preset.virtualizer)
        emitMessage("Applied EQ preset: ${preset.name}")
    }

    fun deleteCustomEqPreset(preset: CustomEqPresetEntity) {
        viewModelScope.launch {
            mediaRepository.deleteCustomEqPreset(preset.id)
            emitMessage("Deleted preset ${preset.name}")
        }
    }

    fun closeFullScreenPlayer(keepBackgroundAudio: Boolean = false) {
        if (keepBackgroundAudio && preferences.value.backgroundPlaybackEnabled) {
            playerEngine.setBackgroundAudioMode(true)
            emitMessage("Playing audio in background")
        } else {
            playerEngine.saveCurrentPosition(incrementPlayCount = false)
            playerEngine.pause()
            playerEngine.setBackgroundAudioMode(false)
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
        playerEngine.saveCurrentPosition(incrementPlayCount = false)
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

    // --- Video to Audio Converter (Cancellable + Unique Filenames) ---

    fun startVideoToAudioConversion(
        source: MediaItemEntity,
        bitrate: AudioBitrate,
        outputFormat: AudioOutputFormat = AudioOutputFormat.AAC_M4A
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val jobId = db.toolsDao().insertConversion(
                ConversionJobEntity(
                    sourceUri = source.uri,
                    sourceTitle = source.title,
                    outputFilePath = "",
                    outputTitle = "${source.title} (${bitrate.kbps}kbps)",
                    bitrateKbps = bitrate.kbps,
                    format = outputFormat.ext.uppercase(),
                    progress = 0f,
                    status = ConversionStatus.CONVERTING
                )
            )
            emitMessage("Extracting audio from ${source.title}...")

            val job = launch(Dispatchers.IO) {
                val result = VideoToAudioConverter.extractAudio(
                    context = getApplication(),
                    sourceUri = Uri.parse(source.uri),
                    outputDir = mediaRepository.convertedAudioDir,
                    baseName = "${source.title}_${bitrate.kbps}k",
                    preferredFormat = outputFormat,
                    onProgress = { progress ->
                        launch(Dispatchers.IO) {
                            db.toolsDao().updateConversionProgress(jobId, progress, ConversionStatus.CONVERTING)
                        }
                    }
                )
                activeConversionJobs.remove(jobId)
                result.onSuccess { file ->
                    db.toolsDao().updateConversionProgress(jobId, 1f, ConversionStatus.COMPLETED)
                    mediaRepository.registerLocalFile(file, MediaType.AUDIO, "Converted Audio")
                    emitMessage("Audio saved to Music Studio: ${file.name}")
                }.onFailure { err ->
                    if (err is CancellationException) {
                        db.toolsDao().updateConversionProgress(jobId, 0f, ConversionStatus.CANCELLED, "Cancelled by user")
                        emitMessage("Audio extraction cancelled")
                    } else {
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
            activeConversionJobs[jobId] = job
        }
    }

    fun cancelConversionJob(jobId: Long) {
        activeConversionJobs.remove(jobId)?.cancel()
        viewModelScope.launch(Dispatchers.IO) {
            db.toolsDao().updateConversionProgress(jobId, 0f, ConversionStatus.CANCELLED, "Cancelled")
        }
    }

    fun deleteConversionJob(job: ConversionJobEntity) {
        activeConversionJobs.remove(job.id)?.cancel()
        viewModelScope.launch { db.toolsDao().deleteConversion(job.id) }
    }

    // --- Downloads & Authenticated Wi-Fi Transfer ---

    fun startDownload(url: String, fileName: String? = null) {
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            emitMessage("Please enter a valid HTTP or HTTPS direct media URL")
            return
        }
        downloadEngine.enqueueDownload(url, fileName)
        emitMessage("Download started")
    }

    fun startOfflineTransfer(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        val shared = items.map {
            SharedTransferFile(
                uri = Uri.parse(it.uri),
                fileName = it.displayName,
                mimeType = it.mimeType,
                sizeBytes = it.sizeBytes
            )
        }
        transferServer.startSharing(shared) { fileName, sizeBytes, peer, status ->
            viewModelScope.launch {
                mediaRepository.recordTransfer("SEND", fileName, sizeBytes, peer, status)
            }
        }
        emitMessage("Wi-Fi Share active for ${shared.size} file(s)")
    }

    fun stopOfflineTransfer() = transferServer.stopSharing()

    fun receiveFromWifiShare(url: String, manualToken: String) {
        transferServer.receiveFromSender(
            rawUrl = url,
            manualToken = manualToken,
            destDir = mediaRepository.receivedSharesDir,
            onFileReceived = { file, peer ->
                viewModelScope.launch {
                    val type = MediaRepository.detectMediaType("", file.extension.lowercase()) ?: MediaType.VIDEO
                    mediaRepository.registerLocalFile(file, type, "Wi-Fi Received")
                    mediaRepository.recordTransfer("RECEIVE", file.name, file.length(), peer, "COMPLETED")
                }
            },
            onFinished = { result ->
                result.onSuccess { count ->
                    emitMessage("Received $count file${if (count == 1) "" else "s"} over Wi-Fi")
                }.onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Wi-Fi receive failed")
                }
            }
        )
    }

    fun cancelWifiReceive() {
        transferServer.cancelReceive()
        emitMessage("Wi-Fi transfer cancelled")
    }

    fun clearTransferHistory() {
        viewModelScope.launch {
            mediaRepository.clearTransferHistory()
            emitMessage("Transfer history cleared")
        }
    }

    // --- Private Vault & App Lock ---

    fun openPrivateVault() {
        _isVaultUnlocked.value = false
        _isVaultScreenOpen.value = true
    }

    fun closePrivateVault() {
        _activeVaultImagePreview.value = null
        mediaRepository.wipeVaultTempCache()
        _isVaultScreenOpen.value = false
        _isVaultUnlocked.value = false
    }

    fun unlockVault() {
        _isVaultUnlocked.value = true
    }

    fun verifyAppLockSecret(input: String): Boolean {
        val ok = preferencesRepository.verifySecret(input, preferences.value.vaultSecretHash)
        if (ok) _isAppLockGateOpen.value = false
        return ok
    }

    fun unlockAppLockWithBiometric() {
        _isAppLockGateOpen.value = false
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
            emitMessage(if (ok) "Decrypted & restored ${vaultItem.originalTitle}" else "Could not restore file")
        }
    }

    fun deleteVaultItem(vaultItem: VaultItemEntity) {
        viewModelScope.launch {
            mediaRepository.deleteVaultItemPermanently(vaultItem)
            emitMessage("Permanently deleted from Private Vault")
        }
    }

    // --- Settings Mutations ---

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    fun setDarkTheme(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDarkTheme(enabled) }
    fun setAccentPalette(palette: AccentPalette) = viewModelScope.launch { preferencesRepository.setAccentPalette(palette) }
    fun setAppFontStyle(style: AppFontStyle) = viewModelScope.launch { preferencesRepository.setAppFontStyle(style) }
    fun setVideoGridView(grid: Boolean) = viewModelScope.launch { preferencesRepository.setVideoGridView(grid) }
    fun setShowThumbnails(show: Boolean) = viewModelScope.launch { preferencesRepository.setShowThumbnails(show) }
    fun setDefaultDecoder(mode: DecoderMode) = viewModelScope.launch { preferencesRepository.setDefaultDecoder(mode) }
    fun setDefaultPlaybackSpeed(speed: Float) = viewModelScope.launch { preferencesRepository.setDefaultPlaybackSpeed(speed) }
    fun setOrientationPreference(pref: OrientationPreference) =
        viewModelScope.launch { preferencesRepository.setOrientationPreference(pref) }

    fun setGestureSettings(brightness: Boolean, volume: Boolean, seek: Boolean, skipSec: Int) =
        viewModelScope.launch { preferencesRepository.setGestureSettings(brightness, volume, seek, skipSec) }

    fun setAutoResume(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAutoResume(enabled) }
    fun setHighRefreshRate(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setHighRefreshRate(enabled) }
    fun setBackgroundPlayback(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setBackgroundPlayback(enabled) }
    fun setAudioFocus(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAudioFocus(enabled) }
    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch {
        if (enabled && preferences.value.vaultSecretHash.isBlank()) {
            emitMessage("Set up your Private Vault PIN first to enable App Lock")
            return@launch
        }
        preferencesRepository.setAppLockEnabled(enabled)
    }

    fun onActivityLaunchConsent(activity: Activity) {
        viewModelScope.launch {
            val initialPrefs = preferencesRepository.preferencesFlow.first()
            monetizationManager.onAppLaunch(activity, userAdsEnabled = initialPrefs.adConsentAccepted)
        }
    }

    fun openPrivacyOptions(activity: Activity) {
        monetizationManager.consentManager.showPrivacyOptionsForm(activity) { message ->
            emitMessage(message)
        }
    }

    fun setAdConsent(accepted: Boolean) = viewModelScope.launch {
        preferencesRepository.setAdConsent(accepted)
        if (accepted) {
            monetizationManager.initializeMobileAdsIfNeeded()
        }
    }
    fun toggleExcludedFolder(folderName: String) = viewModelScope.launch {
        preferencesRepository.toggleExcludedFolder(folderName)
    }

    fun setVaultBiometric(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setVaultBiometric(enabled) }

    fun refreshCacheSize() = viewModelScope.launch {
        _cacheSizeBytes.value = mediaRepository.getCacheSizeBytes()
    }

    fun clearAppCaches() = viewModelScope.launch {
        val cleared = mediaRepository.clearAppCaches()
        _cacheSizeBytes.value = mediaRepository.getCacheSizeBytes()
        emitMessage("Cleared ${com.example.util.FormatUtils.formatFileSize(cleared)} of cache")
    }

    fun clearPlaybackHistory() = viewModelScope.launch {
        mediaRepository.clearHistory()
        emitMessage("Playback history cleared")
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            getApplication<Application>().contentResolver.unregisterContentObserver(mediaStoreObserver)
        }
        activeConversionJobs.values.forEach { it.cancel() }
        optimizationJob?.cancel()
        mediaRepository.wipeVaultTempCache()
        transferServer.stopSharing()
        transferServer.cancelReceive()
        monetizationManager.release()
        playerEngine.release()
    }
}
