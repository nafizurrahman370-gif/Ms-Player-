package com.example.data.model

import androidx.compose.runtime.Immutable
import com.msplayer.shared.ThemeMode

typealias AppThemeMode = ThemeMode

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

enum class RepeatModeUi(val label: String) {
    OFF("Off"),
    ALL("Repeat All"),
    ONE("Repeat One")
}

enum class AccentPalette(val label: String, val primaryHex: Long, val secondaryHex: Long) {
    CYAN("Electric Cyan", 0xFF00E5FF, 0xFFFF5C77),
    VIOLET("Neon Violet", 0xFFA855F7, 0xFF38BDF8),
    CORAL("Sunset Coral", 0xFFFF5C77, 0xFFFFB300),
    EMERALD("Emerald Pulse", 0xFF10B981, 0xFF00E5FF),
    AMBER("Cinema Gold", 0xFFF59E0B, 0xFFFB7185)
}

enum class AppFontStyle(val label: String, val subtitle: String) {
    POPPINS("Poppins", "Crisp modern geometric studio font"),
    INTER("Inter", "Clean precision sans-serif"),
    MONTSERRAT("Montserrat", "Bold cinematic headline style"),
    NUNITO("Nunito", "Smooth friendly rounded lettering"),
    OUTFIT("Outfit Classic", "Original MS Player typography"),
    SYSTEM("Device System", "Follows your phone's system font")
}

enum class OrientationPreference(val label: String) {
    AUTO("Auto Sensor"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait")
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

enum class AudioOutputFormat(val ext: String, val label: String) {
    AAC_M4A("m4a", "AAC (.m4a) • Lossless Remux"),
    MP3_COMPAT("mp3", "MP3 (.mp3) • Universal Audio")
}

enum class VaultLockType(val label: String) {
    PIN("4-6 Digit PIN"),
    PATTERN("3x3 Pattern"),
    PASSWORD("Alphanumeric Password")
}

enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }

enum class ConversionStatus { QUEUED, CONVERTING, COMPLETED, FAILED, CANCELLED }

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
    val isHardwareSupported: Boolean = false,
    val virtualizerSupported: Boolean = false,
    val bassBoostSupported: Boolean = false,
    val presetName: String = "Flat",
    val bands: List<EqBandUi> = emptyList(),
    val virtualizerStrength: Int = 0, // 0..1000
    val bassBoostStrength: Int = 0,   // 0..1000
    val sleepTimerRemainingSec: Long = 0L
)

@Immutable
data class VideoMetadataDetails(
    val title: String,
    val resolution: String,
    val durationLabel: String,
    val sizeLabel: String,
    val videoCodec: String,
    val audioCodec: String,
    val bitrateLabel: String,
    val frameRateLabel: String,
    val folderName: String,
    val pathOrUri: String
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
    val themeMode: ThemeMode = ThemeMode.DARK,
    val darkTheme: Boolean = true,
    val accentPalette: AccentPalette = AccentPalette.CYAN,
    val appFontStyle: AppFontStyle = AppFontStyle.POPPINS,
    val videoGridView: Boolean = false,
    val showThumbnails: Boolean = true,
    val defaultDecoder: DecoderMode = DecoderMode.HW_PLUS,
    val defaultPlaybackSpeed: Float = 1.0f,
    val orientationPreference: OrientationPreference = OrientationPreference.AUTO,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureSeekEnabled: Boolean = true,
    val doubleTapSkipSeconds: Int = 10,
    val autoResumePlayback: Boolean = true,
    val highRefreshRatePreferred: Boolean = true,
    val backgroundPlaybackEnabled: Boolean = true,
    val audioFocusEnabled: Boolean = true,
    val appLockEnabled: Boolean = false,
    val adConsentAccepted: Boolean = true,
    val excludedFolders: Set<String> = emptySet(),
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
