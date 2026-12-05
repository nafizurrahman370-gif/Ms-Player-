package com.example.util

import java.util.Locale
import kotlin.math.abs

object FormatUtils {
    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSignedSeconds(deltaMs: Long): String {
        val secs = deltaMs / 1000L
        val prefix = if (secs >= 0) "+" else "-"
        return "$prefix${abs(secs)}s"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun resolutionBadge(width: Int, height: Int): String? {
        val maxDim = maxOf(width, height)
        return when {
            maxDim >= 3800 -> "4K UHD"
            maxDim >= 2500 -> "2K QHD"
            maxDim >= 1900 -> "1080P"
            maxDim >= 1200 -> "720P"
            maxDim > 0 -> "${minOf(width, height)}P"
            else -> null
        }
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
