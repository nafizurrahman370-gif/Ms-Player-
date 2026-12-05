package com.example.util

import android.content.Context
import android.graphics.Bitmap
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import coil.size.Precision
import java.io.File

/**
 * Shared application-wide Coil ImageLoader tuned for smooth 60/120fps scrolling
 * on Android 10–16 devices, including low-RAM hardware.
 *
 * Key optimizations:
 * - Single shared thread pool, memory cache (16% heap cap), and 48 MB disk cache
 *   so scrolling never allocates per-card ImageLoaders or re-decodes frames.
 * - RGB_565 + hardware bitmaps halve thumbnail memory bandwidth.
 * - Explicit target dimensions prevent decoding full 4K/1080p frames for small cards.
 */
object AppImageLoader {

    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: buildLoader(context.applicationContext).also { instance = it }
        }
    }

    private fun buildLoader(appContext: Context): ImageLoader {
        return ImageLoader.Builder(appContext)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.16)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(appContext.cacheDir, "video_thumbs"))
                    .maxSizeBytes(48L * 1024L * 1024L)
                    .build()
            }
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowHardware(true)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }

    fun videoThumbnailRequest(
        context: Context,
        uri: String,
        widthPx: Int = 360,
        heightPx: Int = 204
    ): ImageRequest {
        return ImageRequest.Builder(context)
            .data(uri)
            .videoFrameMillis(1_200L)
            .size(widthPx, heightPx)
            .precision(Precision.INEXACT)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .memoryCacheKey("vthumb_${uri}_${widthPx}x${heightPx}")
            .diskCacheKey("vthumb_${uri}_${widthPx}x${heightPx}")
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }
}
