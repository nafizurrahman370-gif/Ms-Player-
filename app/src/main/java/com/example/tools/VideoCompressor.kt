package com.example.tools

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import com.example.data.local.MediaItemEntity
import com.example.data.model.VideoMetadataDetails
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

/**
 * Real Android MediaMetadataRetriever + MediaExtractor metadata inspector
 * and cancellable MP4 remux / stream-optimizer utility.
 */
object VideoCompressor {

    suspend fun inspectVideoMetadata(context: Context, item: MediaItemEntity): VideoMetadataDetails =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(item.uri)
            var width = item.width
            var height = item.height
            var durationMs = item.durationMs
            var bitrateBps = 0L
            var frameRate = 0f
            var videoCodec = "Unknown"
            var audioCodec = "None"

            val retriever = MediaMetadataRetriever()
            try {
                if (uri.scheme == "file" && uri.path != null) {
                    retriever.setDataSource(uri.path!!)
                } else {
                    retriever.setDataSource(context, uri)
                }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull()?.takeIf { it > 0 }?.let { width = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull()?.takeIf { it > 0 }?.let { height = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.takeIf { it > 0 }?.let { durationMs = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toLongOrNull()?.takeIf { it > 0 }?.let { bitrateBps = it }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                        ?.toFloatOrNull()?.takeIf { it > 0f }?.let { frameRate = it }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { retriever.release() }
            }

            val extractor = MediaExtractor()
            try {
                if (uri.scheme == "file" && uri.path != null) {
                    extractor.setDataSource(uri.path!!)
                } else {
                    extractor.setDataSource(context, uri, null)
                }
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("video/") && videoCodec == "Unknown") {
                        videoCodec = friendlyCodecName(mime)
                        if (frameRate <= 0f && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                            runCatching { frameRate = format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                        }
                    } else if (mime.startsWith("audio/") && audioCodec == "None") {
                        audioCodec = friendlyCodecName(mime)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { extractor.release() }
            }

            if (bitrateBps <= 0L && durationMs > 0L && item.sizeBytes > 0L) {
                bitrateBps = (item.sizeBytes * 8_000L) / durationMs
            }

            val bitrateLabel = when {
                bitrateBps >= 1_000_000L -> String.format("%.2f Mbps", bitrateBps / 1_000_000.0)
                bitrateBps >= 1_000L -> "${bitrateBps / 1_000L} kbps"
                else -> "Variable"
            }

            VideoMetadataDetails(
                title = item.title,
                resolution = if (width > 0 && height > 0) "${width}x${height} (${FormatUtils.resolutionLabel(width, height)})" else "Unknown",
                durationLabel = FormatUtils.formatDuration(durationMs),
                sizeLabel = FormatUtils.formatFileSize(item.sizeBytes),
                videoCodec = videoCodec,
                audioCodec = audioCodec,
                bitrateLabel = bitrateLabel,
                frameRateLabel = if (frameRate > 0f) String.format("%.1f fps", frameRate) else "Variable",
                folderName = item.folderName,
                pathOrUri = item.displayName
            )
        }

    /**
     * Remuxes and optimizes a local video into a clean MP4 container (optionally stripping audio
     * for lightweight silent clips or fast-start sharing). Non-destructive & cancellable.
     */
    suspend fun optimizeVideoContainer(
        context: Context,
        sourceUri: Uri,
        outputDir: File,
        baseName: String,
        stripAudio: Boolean = false,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val outputFile = VideoToAudioConverter.buildUniqueFile(
            dir = outputDir,
            baseName = if (stripAudio) "${baseName}_silent" else "${baseName}_optimized",
            extension = "mp4"
        )
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            if (sourceUri.scheme == "file" && sourceUri.path != null) {
                extractor.setDataSource(sourceUri.path!!)
            } else {
                extractor.setDataSource(context, sourceUri, null)
            }

            outputFile.parentFile?.mkdirs()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val trackMap = mutableMapOf<Int, Int>()
            var maxDurationUs = 1L
            var maxBufferSize = 1024 * 1024

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val include = mime.startsWith("video/") || (!stripAudio && mime.startsWith("audio/"))
                if (include) {
                    runCatching {
                        val dstTrack = muxer.addTrack(format)
                        trackMap[i] = dstTrack
                        extractor.selectTrack(i)
                        if (format.containsKey(MediaFormat.KEY_DURATION)) {
                            maxDurationUs = maxOf(maxDurationUs, format.getLong(MediaFormat.KEY_DURATION))
                        }
                        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                        }
                    }
                }
            }

            if (trackMap.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Video tracks are not compatible with MP4 remux."))
            }

            muxer.start()
            val buffer = ByteBuffer.allocate(maxBufferSize.coerceAtLeast(512 * 1024))
            val info = MediaCodec.BufferInfo()
            var lastPct = -1

            while (true) {
                coroutineContext.ensureActive()
                val srcTrack = extractor.sampleTrackIndex
                if (srcTrack < 0) break
                val dstTrack = trackMap[srcTrack]
                if (dstTrack == null) {
                    extractor.advance()
                    continue
                }
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(dstTrack, buffer, info)

                val pct = ((info.presentationTimeUs.toFloat() / maxDurationUs.toFloat()) * 100f)
                    .toInt()
                    .coerceIn(0, 99)
                if (pct != lastPct) {
                    lastPct = pct
                    onProgress(pct / 100f)
                }
                extractor.advance()
            }

            onProgress(1f)
            Result.success(outputFile)
        } catch (t: Throwable) {
            runCatching { outputFile.delete() }
            Result.failure(t)
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun friendlyCodecName(mime: String): String = when (mime.lowercase()) {
        "video/avc" -> "H.264 / AVC"
        "video/hevc" -> "H.265 / HEVC"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/av01" -> "AV1"
        "video/mp4v-es" -> "MPEG-4"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/flac" -> "FLAC"
        "audio/ac3" -> "Dolby AC-3"
        "audio/eac3" -> "Dolby E-AC-3"
        else -> mime.substringAfter('/').uppercase()
    }
}
