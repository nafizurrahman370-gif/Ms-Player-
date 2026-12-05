package com.example.tools

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.example.data.model.AudioOutputFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

/**
 * Native Android MediaExtractor + MediaMuxer audio extraction engine.
 * Supports non-destructive unique output filenames, immediate coroutine cancellation,
 * native MP3 stream extraction when the source track is MPEG audio, and lossless AAC/M4A remux.
 */
object VideoToAudioConverter {

    fun buildUniqueFile(dir: File, baseName: String, extension: String): File {
        dir.mkdirs()
        val cleanBase = baseName.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().ifBlank { "ms_output" }
        val cleanExt = extension.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "m4a" }
        var candidate = File(dir, "$cleanBase.$cleanExt")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(dir, "${cleanBase}_$suffix.$cleanExt")
            suffix++
        }
        return candidate
    }

    suspend fun extractAudio(
        context: Context,
        sourceUri: Uri,
        outputDir: File,
        baseName: String,
        preferredFormat: AudioOutputFormat = AudioOutputFormat.AAC_M4A,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var activeOutputFile: File? = null
        try {
            if (sourceUri.scheme == "file" && sourceUri.path != null) {
                extractor.setDataSource(sourceUri.path!!)
            } else {
                extractor.setDataSource(context, sourceUri, null)
            }

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            var audioMime = ""
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    audioMime = mime
                    break
                }
            }

            if (audioTrackIndex < 0 || audioFormat == null) {
                return@withContext Result.failure(IllegalStateException("No audio track found in selected video."))
            }

            extractor.selectTrack(audioTrackIndex)
            val totalDurationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else {
                1L
            }

            val maxBufferSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(256 * 1024)
            } else {
                512 * 1024
            }
            val buffer = ByteBuffer.allocate(maxBufferSize)

            // If source audio is already MPEG/MP3 and MP3 output is requested, extract elementary MP3 frames directly
            if (preferredFormat == AudioOutputFormat.MP3_COMPAT && audioMime.equals("audio/mpeg", ignoreCase = true)) {
                val mp3File = buildUniqueFile(outputDir, baseName, "mp3")
                activeOutputFile = mp3File
                val chunk = ByteArray(maxBufferSize)
                var lastReported = -1
                FileOutputStream(mp3File).use { fos ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val sampleSize = extractor.readSampleData(buffer, 0)
                        if (sampleSize < 0) break
                        buffer.position(0)
                        buffer.get(chunk, 0, sampleSize)
                        fos.write(chunk, 0, sampleSize)

                        val pts = extractor.sampleTime.coerceAtLeast(0L)
                        val pct = ((pts.toFloat() / totalDurationUs.toFloat()) * 100f).toInt().coerceIn(0, 99)
                        if (pct != lastReported) {
                            lastReported = pct
                            onProgress(pct / 100f)
                        }
                        extractor.advance()
                    }
                }
                onProgress(1f)
                return@withContext Result.success(mp3File)
            }

            // Standard hardware-speed M4A/AAC container remux (supported across all Android versions)
            val m4aFile = buildUniqueFile(outputDir, baseName, "m4a")
            activeOutputFile = m4aFile
            muxer = MediaMuxer(m4aFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerTrackIndex = muxer.addTrack(audioFormat)
            muxer.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var lastReported = -1

            while (true) {
                coroutineContext.ensureActive()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                bufferInfo.flags = extractor.sampleFlags

                muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)

                val pct = ((bufferInfo.presentationTimeUs.toFloat() / totalDurationUs.toFloat()) * 100f)
                    .toInt()
                    .coerceIn(0, 99)
                if (pct != lastReported) {
                    lastReported = pct
                    onProgress(pct / 100f)
                }
                extractor.advance()
            }

            onProgress(1f)
            Result.success(m4aFile)
        } catch (t: Throwable) {
            runCatching { activeOutputFile?.delete() }
            Result.failure(t)
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }
}
