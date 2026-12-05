package com.msplayer.shared

/**
 * Pure Kotlin cross-platform media models & formatting utilities shared between Android and iOS.
 */
data class SharedMediaDescriptor(
    val id: String,
    val uri: String,
    val title: String,
    val folderName: String,
    val isAudio: Boolean,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val lastPositionMs: Long = 0L,
    val isFavorite: Boolean = false
)

data class SharedPlaybackSnapshot(
    val uri: String?,
    val title: String,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val playbackSpeed: Float,
    val isBackgroundAudio: Boolean,
    val isInPip: Boolean
)

/**
 * Cross-platform architectural contracts implemented by:
 * - Android: Media3/ExoPlayer, MediaStore, DataStore, Android Keystore, PictureInPictureParams
 * - iOS: AVFoundation (AVPlayer), PHPhotoLibrary + UIDocumentPicker, UserDefaults/SQLite, Keychain, AVPictureInPictureController
 */
interface PlatformPlaybackEngine {
    fun loadAndPlay(uri: String, resumePositionMs: Long, speed: Float)
    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun setPlaybackSpeed(speed: Float)
    fun enableBackgroundAudio(enabled: Boolean)
    fun release()
}

interface PlatformPipController {
    val isPipSupported: Boolean
    fun enterPictureInPicture(aspectWidth: Int, aspectHeight: Int): Boolean
}

interface PlatformThemeStore {
    fun currentThemeMode(): ThemeMode
    fun saveThemeMode(mode: ThemeMode)
}

object SharedMediaFormatter {
    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val mStr = minutes.toString().padStart(2, '0')
        val sStr = seconds.toString().padStart(2, '0')
        return if (hours > 0) "$hours:$mStr:$sStr" else "$mStr:$sStr"
    }

    fun resolutionLabel(width: Int, height: Int): String {
        val maxDim = maxOf(width, height)
        return when {
            maxDim >= 3800 -> "4K UHD"
            maxDim >= 2500 -> "2K QHD"
            maxDim >= 1900 -> "1080p"
            maxDim >= 1200 -> "720p"
            maxDim > 0 -> "${minOf(width, height)}p"
            else -> "HD"
        }
    }
}
