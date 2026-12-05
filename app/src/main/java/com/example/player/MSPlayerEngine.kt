package com.example.player

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.data.local.MediaItemEntity
import com.example.data.model.AudioTrackOption
import com.example.data.model.DecoderMode
import com.example.data.model.EqBandUi
import com.example.data.model.EqualizerState
import com.example.data.model.MediaType
import com.example.data.model.RepeatModeUi
import com.example.data.model.SubtitleCue
import com.example.data.model.SubtitleTrackOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class QueueEntry(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long
)

data class PlaybackUiState(
    val currentUri: String? = null,
    val title: String = "",
    val artist: String = "",
    val mediaType: MediaType = MediaType.VIDEO,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val decoderMode: DecoderMode = DecoderMode.HW_PLUS,
    val audioSyncOffsetMs: Long = 0L,
    val loopPointAMs: Long? = null,
    val loopPointBMs: Long? = null,
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
    val externalSubtitleCues: List<SubtitleCue> = emptyList(),
    val activeSubtitleText: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val isBackgroundAudioMode: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeUi = RepeatModeUi.OFF,
    val audioQueue: List<QueueEntry> = emptyList(),
    val currentQueueIndex: Int = -1,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class MSPlayerEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var handleAudioFocus: Boolean = true
    private var _exoPlayer: ExoPlayer = buildExoPlayer(DecoderMode.HW_PLUS, handleAudioFocus)
    val exoPlayer: ExoPlayer get() = _exoPlayer

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _equalizerState = MutableStateFlow(EqualizerState())
    val equalizerState: StateFlow<EqualizerState> = _equalizerState.asStateFlow()

    private var equalizer: Equalizer? = null
    private var virtualizer: Virtualizer? = null
    private var bassBoost: BassBoost? = null

    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var subtitleSyncDelayMs: Long = 0L

    var onSavePosition: ((uri: String, title: String, mediaType: MediaType, durationMs: Long, positionMs: Long, incrementPlayCount: Boolean) -> Unit)? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) saveCurrentPosition(incrementPlayCount = false)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (mediaItem == null) return
            val idx = _exoPlayer.currentMediaItemIndex
            val queue = _playbackState.value.audioQueue
            if (queue.isNotEmpty() && idx in queue.indices) {
                val entry = queue[idx]
                _playbackState.update {
                    it.copy(
                        currentUri = entry.uri,
                        title = entry.title,
                        artist = entry.artist,
                        durationMs = entry.durationMs,
                        currentQueueIndex = idx,
                        errorMessage = null
                    )
                }
                onSavePosition?.invoke(entry.uri, entry.title, MediaType.AUDIO, entry.durationMs, 0L, true)
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            _playbackState.update {
                it.copy(
                    isBuffering = state == Player.STATE_BUFFERING,
                    durationMs = _exoPlayer.duration.coerceAtLeast(0L)
                )
            }
            if (state == Player.STATE_READY) {
                attachAudioEffects(_exoPlayer.audioSessionId)
                refreshTracks(_exoPlayer.currentTracks)
            }
            if (state == Player.STATE_ENDED) {
                saveCurrentPosition(incrementPlayCount = false)
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            refreshTracks(tracks)
        }

        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
            _playbackState.update {
                it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _playbackState.update {
                it.copy(errorMessage = error.localizedMessage ?: "Playback error (${error.errorCodeName})")
            }
        }
    }

    init {
        _exoPlayer.addListener(playerListener)
        startPositionTicker()
    }

    private fun buildExoPlayer(mode: DecoderMode, audioFocus: Boolean): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(context).apply {
            setEnableDecoderFallback(true)
            when (mode) {
                DecoderMode.HW -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                }
                DecoderMode.HW_PLUS -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        forceEnableMediaCodecAsynchronousQueueing()
                    }
                }
                DecoderMode.SW -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                    setMediaCodecSelector(SoftwarePreferredCodecSelector)
                }
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttributes, audioFocus)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    private object SoftwarePreferredCodecSelector : MediaCodecSelector {
        override fun getDecoderInfos(
            mimeType: String,
            requiresSecureDecoder: Boolean,
            requiresTunnelingDecoder: Boolean
        ): MutableList<MediaCodecInfo> {
            val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
            return all.sortedByDescending { info ->
                val n = info.name.lowercase()
                n.startsWith("c2.android.") || n.startsWith("omx.google.") || info.softwareOnly
            }.toMutableList()
        }
    }

    fun updateAudioFocusPreference(enabled: Boolean) {
        if (handleAudioFocus == enabled) return
        handleAudioFocus = enabled
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        _exoPlayer.setAudioAttributes(audioAttributes, enabled)
    }

    fun playMedia(
        uri: String,
        title: String,
        artist: String = "",
        mediaType: MediaType,
        resumePositionMs: Long = 0L,
        decoderMode: DecoderMode = _playbackState.value.decoderMode,
        initialSpeed: Float = _playbackState.value.playbackSpeed
    ) {
        if (decoderMode != _playbackState.value.decoderMode) {
            recreatePlayerWithDecoder(decoderMode, keepCurrentMedia = false)
        }
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(uri))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist.ifBlank { "MS Player" })
                    .build()
            )
            .build()

        _exoPlayer.setMediaItem(mediaItem)
        _exoPlayer.playbackParameters = PlaybackParameters(initialSpeed.coerceIn(0.25f, 4.0f))
        _exoPlayer.prepare()
        if (resumePositionMs > 1500L) {
            _exoPlayer.seekTo(resumePositionMs)
        }
        _exoPlayer.playWhenReady = true

        _playbackState.update {
            it.copy(
                currentUri = uri,
                title = title,
                artist = artist,
                mediaType = mediaType,
                playbackSpeed = initialSpeed.coerceIn(0.25f, 4.0f),
                errorMessage = null,
                loopPointAMs = null,
                loopPointBMs = null,
                isBackgroundAudioMode = mediaType == MediaType.AUDIO,
                externalSubtitleCues = emptyList(),
                activeSubtitleText = null,
                audioQueue = if (mediaType == MediaType.AUDIO) listOf(QueueEntry(0L, uri, title, artist, 0L)) else emptyList(),
                currentQueueIndex = if (mediaType == MediaType.AUDIO) 0 else -1
            )
        }
        onSavePosition?.invoke(uri, title, mediaType, 0L, resumePositionMs, true)
    }

    /**
     * Loads a gapless audio queue into ExoPlayer so consecutive tracks transition seamlessly.
     */
    fun playAudioQueue(items: List<MediaItemEntity>, startIndex: Int) {
        if (items.isEmpty()) return
        val safeStart = startIndex.coerceIn(0, items.lastIndex)
        val entries = items.map { QueueEntry(it.id, it.uri, it.title, it.artist, it.durationMs) }
        val mediaItems = items.map { item ->
            MediaItem.Builder()
                .setUri(Uri.parse(item.uri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.title)
                        .setArtist(item.artist.ifBlank { "MS Player" })
                        .setAlbumTitle(item.album)
                        .build()
                )
                .build()
        }

        _exoPlayer.setMediaItems(mediaItems, safeStart, 0L)
        _exoPlayer.shuffleModeEnabled = _playbackState.value.shuffleEnabled
        _exoPlayer.repeatMode = toExoRepeatMode(_playbackState.value.repeatMode)
        _exoPlayer.prepare()
        _exoPlayer.playWhenReady = true

        val active = entries[safeStart]
        _playbackState.update {
            it.copy(
                currentUri = active.uri,
                title = active.title,
                artist = active.artist,
                mediaType = MediaType.AUDIO,
                durationMs = active.durationMs,
                isBackgroundAudioMode = true,
                audioQueue = entries,
                currentQueueIndex = safeStart,
                errorMessage = null,
                externalSubtitleCues = emptyList(),
                activeSubtitleText = null
            )
        }
        onSavePosition?.invoke(active.uri, active.title, MediaType.AUDIO, active.durationMs, 0L, true)
    }

    fun playQueueIndex(index: Int) {
        val queue = _playbackState.value.audioQueue
        if (index !in queue.indices) return
        if (index < _exoPlayer.mediaItemCount) {
            _exoPlayer.seekToDefaultPosition(index)
            _exoPlayer.playWhenReady = true
        }
    }

    fun removeFromQueue(index: Int) {
        val queue = _playbackState.value.audioQueue.toMutableList()
        if (index !in queue.indices || index >= _exoPlayer.mediaItemCount) return
        if (queue.size <= 1) return
        _exoPlayer.removeMediaItem(index)
        queue.removeAt(index)
        _playbackState.update {
            it.copy(
                audioQueue = queue,
                currentQueueIndex = _exoPlayer.currentMediaItemIndex.coerceIn(0, queue.lastIndex)
            )
        }
    }

    fun toggleShuffle() {
        val next = !_playbackState.value.shuffleEnabled
        _exoPlayer.shuffleModeEnabled = next
        _playbackState.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode(): RepeatModeUi {
        val next = when (_playbackState.value.repeatMode) {
            RepeatModeUi.OFF -> RepeatModeUi.ALL
            RepeatModeUi.ALL -> RepeatModeUi.ONE
            RepeatModeUi.ONE -> RepeatModeUi.OFF
        }
        _exoPlayer.repeatMode = toExoRepeatMode(next)
        _playbackState.update { it.copy(repeatMode = next) }
        return next
    }

    fun skipToNextInQueue(): Boolean {
        if (_exoPlayer.hasNextMediaItem()) {
            _exoPlayer.seekToNextMediaItem()
            _exoPlayer.playWhenReady = true
            return true
        }
        return false
    }

    fun skipToPreviousInQueue(): Boolean {
        if (_exoPlayer.hasPreviousMediaItem()) {
            _exoPlayer.seekToPreviousMediaItem()
            _exoPlayer.playWhenReady = true
            return true
        }
        return false
    }

    private fun toExoRepeatMode(mode: RepeatModeUi): Int = when (mode) {
        RepeatModeUi.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeUi.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeUi.ONE -> Player.REPEAT_MODE_ONE
    }

    fun switchDecoder(mode: DecoderMode) {
        if (mode == _playbackState.value.decoderMode) return
        recreatePlayerWithDecoder(mode, keepCurrentMedia = true)
    }

    private fun recreatePlayerWithDecoder(mode: DecoderMode, keepCurrentMedia: Boolean) {
        val prevState = _playbackState.value
        val prevPos = _exoPlayer.currentPosition.coerceAtLeast(0L)
        val wasPlaying = _exoPlayer.playWhenReady
        val prevSpeed = prevState.playbackSpeed

        releaseAudioEffects()
        _exoPlayer.removeListener(playerListener)
        _exoPlayer.release()

        _exoPlayer = buildExoPlayer(mode, handleAudioFocus).apply {
            addListener(playerListener)
            playbackParameters = PlaybackParameters(prevSpeed)
        }
        _playbackState.update { it.copy(decoderMode = mode, errorMessage = null) }

        if (keepCurrentMedia && prevState.currentUri != null) {
            val mediaItem = MediaItem.fromUri(Uri.parse(prevState.currentUri))
            _exoPlayer.setMediaItem(mediaItem)
            _exoPlayer.prepare()
            _exoPlayer.seekTo(prevPos)
            _exoPlayer.playWhenReady = wasPlaying
        }
    }

    fun togglePlayPause() {
        if (_exoPlayer.isPlaying) {
            _exoPlayer.pause()
        } else {
            if (_exoPlayer.playbackState == Player.STATE_ENDED) {
                _exoPlayer.seekTo(0L)
            }
            _exoPlayer.play()
        }
    }

    fun pause() = _exoPlayer.pause()
    fun play() = _exoPlayer.play()

    fun seekTo(positionMs: Long) {
        val dur = _exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        _exoPlayer.seekTo(positionMs.coerceIn(0L, dur))
        _playbackState.update { it.copy(positionMs = positionMs.coerceIn(0L, dur)) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_exoPlayer.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        _exoPlayer.playbackParameters = PlaybackParameters(clamped)
        _playbackState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setAudioSyncOffset(offsetMs: Long) {
        _playbackState.update { it.copy(audioSyncOffsetMs = offsetMs.coerceIn(-3000L, 3000L)) }
    }

    fun setSubtitleSyncDelay(delayMs: Long) {
        subtitleSyncDelayMs = delayMs
    }

    fun setExternalSubtitleCues(cues: List<SubtitleCue>) {
        _playbackState.update { it.copy(externalSubtitleCues = cues) }
    }

    fun toggleABLoop() {
        val st = _playbackState.value
        val now = _exoPlayer.currentPosition.coerceAtLeast(0L)
        when {
            st.loopPointAMs == null -> _playbackState.update { it.copy(loopPointAMs = now, loopPointBMs = null) }
            st.loopPointBMs == null && now > st.loopPointAMs + 500L ->
                _playbackState.update { it.copy(loopPointBMs = now) }
            else -> _playbackState.update { it.copy(loopPointAMs = null, loopPointBMs = null) }
        }
    }

    fun setBackgroundAudioMode(enabled: Boolean) {
        _playbackState.update { it.copy(isBackgroundAudioMode = enabled) }
    }

    fun selectAudioTrack(option: AudioTrackOption) {
        val groups = _exoPlayer.currentTracks.groups
        if (option.groupIndex in groups.indices) {
            val group = groups[option.groupIndex].mediaTrackGroup
            _exoPlayer.trackSelectionParameters = _exoPlayer.trackSelectionParameters
                .buildUpon()
                .setOverrideForType(TrackSelectionOverride(group, listOf(option.trackIndex)))
                .build()
        }
    }

    fun selectSubtitleTrack(option: SubtitleTrackOption?) {
        val builder = _exoPlayer.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val groups = _exoPlayer.currentTracks.groups
            if (option.groupIndex in groups.indices) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                builder.setOverrideForType(
                    TrackSelectionOverride(groups[option.groupIndex].mediaTrackGroup, listOf(option.trackIndex))
                )
            }
        }
        _exoPlayer.trackSelectionParameters = builder.build()
    }

    private fun refreshTracks(tracks: Tracks) {
        val audios = mutableListOf<AudioTrackOption>()
        val subs = mutableListOf<SubtitleTrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        audios.add(
                            AudioTrackOption(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = format.label ?: "Audio Track ${audios.size + 1}",
                                language = format.language?.uppercase() ?: "UND",
                                channels = format.channelCount.coerceAtLeast(2),
                                isSelected = group.isTrackSelected(i)
                            )
                        )
                    }
                    C.TRACK_TYPE_TEXT -> {
                        subs.add(
                            SubtitleTrackOption(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = format.label ?: "Subtitle ${subs.size + 1}",
                                language = format.language?.uppercase() ?: "UND",
                                isSelected = group.isTrackSelected(i)
                            )
                        )
                    }
                }
            }
        }
        _playbackState.update { it.copy(audioTracks = audios, subtitleTracks = subs) }
    }

    // --- Equalizer, Virtualizer, BassBoost, Sleep Timer ---

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) {
            ensureFallbackEqBands(hardwareSupported = false)
            return
        }
        if (equalizer != null) return
        runCatching {
            val eq = Equalizer(0, sessionId).apply { enabled = _equalizerState.value.enabled }
            equalizer = eq
            val minMb = eq.bandLevelRange[0]
            val maxMb = eq.bandLevelRange[1]
            val bands = (0 until eq.numberOfBands).map { i ->
                val idx = i.toShort()
                val freqHz = eq.getCenterFreq(idx) / 1000
                val label = if (freqHz >= 1000) "${freqHz / 1000}kHz" else "${freqHz}Hz"
                EqBandUi(idx, label, eq.getBandLevel(idx), minMb, maxMb)
            }
            virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
            bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
            _equalizerState.update {
                it.copy(
                    isHardwareSupported = true,
                    virtualizerSupported = virtualizer?.strengthSupported == true,
                    bassBoostSupported = bassBoost?.strengthSupported == true,
                    bands = bands
                )
            }
        }.onFailure {
            ensureFallbackEqBands(hardwareSupported = false)
        }
    }

    private fun ensureFallbackEqBands(hardwareSupported: Boolean = _equalizerState.value.isHardwareSupported) {
        if (_equalizerState.value.bands.isNotEmpty()) {
            _equalizerState.update { it.copy(isHardwareSupported = hardwareSupported) }
            return
        }
        val defaults = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz").mapIndexed { idx, label ->
            EqBandUi(idx.toShort(), label, 0, (-1500).toShort(), 1500.toShort())
        }
        _equalizerState.update {
            it.copy(
                isHardwareSupported = hardwareSupported,
                bands = defaults
            )
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        ensureFallbackEqBands()
        runCatching { equalizer?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled }
        _equalizerState.update { it.copy(enabled = enabled) }
    }

    fun setEqBandLevel(bandIndex: Short, levelMb: Short) {
        runCatching { equalizer?.setBandLevel(bandIndex, levelMb) }
        _equalizerState.update { st ->
            st.copy(
                presetName = "Custom",
                bands = st.bands.map { if (it.index == bandIndex) it.copy(levelMb = levelMb) else it }
            )
        }
    }

    fun applyEqPreset(presetName: String) {
        ensureFallbackEqBands()
        val pattern = when (presetName) {
            "Rock" -> listOf(500, 300, -100, 300, 500)
            "Pop" -> listOf(-100, 250, 450, 200, -100)
            "Classical" -> listOf(400, 250, -150, 200, 350)
            "Bass Boost" -> listOf(900, 550, 100, 0, 100)
            "Cinema" -> listOf(450, 150, 350, 250, 500)
            else -> listOf(0, 0, 0, 0, 0)
        }
        applyCustomEqPreset(
            name = presetName,
            bandLevels = pattern.map { it.toShort() },
            bassStrength = _equalizerState.value.bassBoostStrength,
            virtualizerStrength = _equalizerState.value.virtualizerStrength
        )
    }

    fun applyCustomEqPreset(
        name: String,
        bandLevels: List<Short>,
        bassStrength: Int,
        virtualizerStrength: Int
    ) {
        ensureFallbackEqBands()
        val currentBands = _equalizerState.value.bands
        val updated = currentBands.mapIndexed { idx, band ->
            val target = bandLevels.getOrElse(idx) { 0 }
                .toInt()
                .coerceIn(band.minMb.toInt(), band.maxMb.toInt())
                .toShort()
            runCatching { equalizer?.setBandLevel(band.index, target) }
            band.copy(levelMb = target)
        }
        runCatching { equalizer?.enabled = true }
        setBassBoostStrength(bassStrength)
        setVirtualizerStrength(virtualizerStrength)
        _equalizerState.update { it.copy(enabled = true, presetName = name, bands = updated) }
    }

    fun setVirtualizerStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            virtualizer?.enabled = clamped > 0
            virtualizer?.setStrength(clamped.toShort())
        }
        _equalizerState.update { it.copy(virtualizerStrength = clamped) }
    }

    fun setBassBoostStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.enabled = clamped > 0
            bassBoost?.setStrength(clamped.toShort())
        }
        _equalizerState.update { it.copy(bassBoostStrength = clamped) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _equalizerState.update { it.copy(sleepTimerRemainingSec = 0L) }
            return
        }
        sleepTimerJob = scope.launch {
            var remaining = minutes * 60L
            while (remaining > 0 && isActive) {
                _equalizerState.update { it.copy(sleepTimerRemainingSec = remaining) }
                delay(1000L)
                remaining--
            }
            _equalizerState.update { it.copy(sleepTimerRemainingSec = 0L) }
            _exoPlayer.pause()
        }
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                if (_exoPlayer.isPlaying) {
                    val pos = _exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = _exoPlayer.duration.coerceAtLeast(0L)
                    val st = _playbackState.value
                    if (st.loopPointAMs != null && st.loopPointBMs != null && pos >= st.loopPointBMs) {
                        _exoPlayer.seekTo(st.loopPointAMs)
                    }
                    val cueText = if (st.externalSubtitleCues.isNotEmpty()) {
                        SubtitleParser.findCueAt(st.externalSubtitleCues, pos, subtitleSyncDelayMs)
                    } else null
                    if (pos != st.positionMs || dur != st.durationMs || cueText != st.activeSubtitleText) {
                        _playbackState.update {
                            it.copy(
                                positionMs = pos,
                                durationMs = dur,
                                activeSubtitleText = cueText
                            )
                        }
                    }
                    delay(250L)
                } else {
                    delay(500L)
                }
            }
        }
    }

    fun saveCurrentPosition(incrementPlayCount: Boolean = false) {
        val st = _playbackState.value
        val uri = st.currentUri ?: return
        val pos = _exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = _exoPlayer.duration.coerceAtLeast(0L)
        onSavePosition?.invoke(uri, st.title, st.mediaType, dur, pos, incrementPlayCount)
    }

    private fun releaseAudioEffects() {
        runCatching { equalizer?.release() }
        runCatching { virtualizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        virtualizer = null
        bassBoost = null
    }

    fun release() {
        saveCurrentPosition(incrementPlayCount = false)
        tickerJob?.cancel()
        sleepTimerJob?.cancel()
        releaseAudioEffects()
        _exoPlayer.removeListener(playerListener)
        _exoPlayer.release()
    }
}
