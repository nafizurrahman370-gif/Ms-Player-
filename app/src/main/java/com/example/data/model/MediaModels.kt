package com.example.data.model

import androidx.compose.runtime.Immutable

enum class MediaType { VIDEO, AUDIO, STREAM }

enum class DecoderMode(val label: String, val description: String) {
    HW("HW", "Hardware MediaCodec (Lowest battery, 4K HDR)"),
    HW_PLUS("HW+", "Hardware+ Async Queueing (High frame-rate fallback)"),
    SW("SW", "Software Decoder (Maximum format compatibility)")
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    STRETCH("Stretch"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    ORIGINAL_100("100%")
}

enum class SortField(val label: String) {
    NAME("Name"),
    DATE("Date Added"),
    SIZE("File Size"),
    DURATION("Length")
}

enum class SortDirection { ASC, DESC }

enum class AudioBitrate(val kbps: Int, val label: String) {
    KBPS_128(128, "128 kbps • Standard"),
    KBPS_192(192, "192 kbps • High Quality"),
    KBPS_320(320, "320 kbps • Studio Master")
}

enum class VaultLockType(val label: String) {
    PIN("4-6 Digit PIN"),
    PATTERN("3x3 Pattern"),
    PASSWORD("Alphanumeric Password")
}

enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }

enum class ConversionStatus { QUEUED, CONVERTING, COMPLETED, FAILED }

@Immutable
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@Immutable
data class SubtitleConfig(
    val fontSizeSp: Float = 18f,
    val textColorArgb: Long = 0xFFFFFFFF,
    val bgOpacity: Float = 0.55f,
    val bottomPaddingFraction: Float = 0.10f,
    val syncDelayMs: Long = 0L
)

@Immutable
data class AudioTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val channels: Int,
    val isSelected: Boolean
)

@Immutable
data class SubtitleTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean
)

@Immutable
data class EqBandUi(
    val index: Short,
    val centerFreqLabel: String,
    val levelMb: Short,
    val minMb: Short,
    val maxMb: Short
)

@Immutable
data class EqualizerState(
    val enabled: Boolean = false,
    val presetName: String = "Flat",
    val bands: List<EqBandUi> = emptyList(),
    val virtualizerStrength: Int = 0, // 0..1000
    val bassBoostStrength: Int = 0,   // 0..1000
    val sleepTimerRemainingSec: Long = 0L
)

@Immutable
data class FeaturedStream(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val protocol: String,
    val resolutionBadge: String,
    val durationLabel: String
)

@Immutable
data class OnlineSubtitleResult(
    val id: String,
    val title: String,
    val language: String,
    val format: String,
    val downloadUrl: String,
    val downloads: Int
)

@Immutable
data class PlayerPreferences(
    val darkTheme: Boolean = true,
    val defaultDecoder: DecoderMode = DecoderMode.HW_PLUS,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureSeekEnabled: Boolean = true,
    val doubleTapSkipSeconds: Int = 10,
    val autoResumePlayback: Boolean = true,
    val highRefreshRatePreferred: Boolean = true,
    val subtitleConfig: SubtitleConfig = SubtitleConfig(),
    val vaultLockType: VaultLockType = VaultLockType.PIN,
    val vaultSecretHash: String = "",
    val vaultSecurityQuestion: String = "What is your favorite film?",
    val vaultSecurityAnswerHash: String = "",
    val vaultBiometricEnabled: Boolean = true
)

object FeaturedStreamsCatalog {
    val items = listOf(
        FeaturedStream(
            id = "stream_bbb_hls",
            title = "Big Buck Bunny • Adaptive HLS",
            subtitle = "Blender Open Movie • Multi-bitrate HLS/M3U8",
            url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            protocol = "HLS / M3U8",
            resolutionBadge = "1080P HD",
            durationLabel = "09:56"
        ),
        FeaturedStream(
            id = "stream_sintel_mp4",
            title = "Sintel • Direct MP4 Cinema",
            subtitle = "Blender Open Movie • H.264 / AAC Direct HTTP",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            protocol = "HTTPS / MP4",
            resolutionBadge = "HD",
            durationLabel = "14:48"
        ),
        FeaturedStream(
            id = "stream_tears_mp4",
            title = "Tears of Steel • Sci-Fi VFX",
            subtitle = "Blender Foundation • High-motion codec benchmark",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            protocol = "HTTPS / MP4",
            resolutionBadge = "HD",
            durationLabel = "12:14"
        ),
        FeaturedStream(
            id = "stream_elephants_mp4",
            title = "Elephants Dream • Classic Animation",
            subtitle = "Open Movie Archive • Stereo Surround",
            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            protocol = "HTTPS / MP4",
            resolutionBadge = "HD",
            durationLabel = "10:53"
        )
    )
}
