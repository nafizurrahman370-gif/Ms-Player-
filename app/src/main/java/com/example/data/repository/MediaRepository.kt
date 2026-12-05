package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.ConversionJobEntity
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.DownloadTaskEntity
import com.example.data.local.HistoryDao
import com.example.data.local.MediaDao
import com.example.data.local.MediaItemEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemCrossRef
import com.example.data.local.ToolsDao
import com.example.data.local.TransferHistoryEntity
import com.example.data.local.VaultDao
import com.example.data.local.VaultItemEntity
import com.example.data.model.MediaType
import com.example.security.VaultCryptoManager
import com.example.tools.VideoToAudioConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MediaRepository(
    private val context: Context,
    private val mediaDao: MediaDao,
    private val historyDao: HistoryDao,
    private val playlistDao: PlaylistDao,
    private val vaultDao: VaultDao,
    private val toolsDao: ToolsDao
) {
    val videosFlow: Flow<List<MediaItemEntity>> = mediaDao.observeByType(MediaType.VIDEO)
    val audiosFlow: Flow<List<MediaItemEntity>> = mediaDao.observeByType(MediaType.AUDIO)
    val allVisibleFlow: Flow<List<MediaItemEntity>> = mediaDao.observeAllVisible()
    val trashedFlow: Flow<List<MediaItemEntity>> = mediaDao.observeTrashed()
    val historyFlow: Flow<List<PlaybackHistoryEntity>> = historyDao.observeRecentHistory()
    val playlistsFlow: Flow<List<PlaylistEntity>> = playlistDao.observePlaylists()
    val playlistCrossRefsFlow: Flow<List<PlaylistItemCrossRef>> = playlistDao.observeAllCrossRefs()
    val vaultItemsFlow: Flow<List<VaultItemEntity>> = vaultDao.observeVaultItems()
    val downloadsFlow: Flow<List<DownloadTaskEntity>> = toolsDao.observeDownloads()
    val conversionsFlow: Flow<List<ConversionJobEntity>> = toolsDao.observeConversions()
    val transferHistoryFlow: Flow<List<TransferHistoryEntity>> = toolsDao.observeTransferHistory()
    val customEqPresetsFlow: Flow<List<CustomEqPresetEntity>> = toolsDao.observeCustomEqPresets()

    val downloadsDir: File
        get() = File(context.filesDir, "downloads").apply { mkdirs() }

    val convertedAudioDir: File
        get() = File(context.filesDir, "converted_audio").apply { mkdirs() }

    val optimizedVideosDir: File
        get() = File(context.filesDir, "optimized_videos").apply { mkdirs() }

    val receivedSharesDir: File
        get() = File(context.filesDir, "received_shares").apply { mkdirs() }

    val vaultDir: File
        get() = File(context.filesDir, "private_vault").apply {
            mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
        }

    val screenshotsDir: File
        get() = File(context.filesDir, "screenshots").apply { mkdirs() }

    /**
     * Automatically indexes all device Videos and Audio files from Android MediaStore
     * along with internal MS Player downloads, received shares, and extracted audio files.
     */
    suspend fun scanDeviceMediaStore(scanVideo: Boolean, scanAudio: Boolean): Pair<Int, Int> =
        withContext(Dispatchers.IO) {
            var videoCount = 0
            var audioCount = 0

            if (scanVideo) {
                val foundVideos = queryMediaStoreVideos()
                if (foundVideos.isNotEmpty()) {
                    mediaDao.insertAll(foundVideos)
                    videoCount = foundVideos.size
                }
            }

            if (scanAudio) {
                val foundAudios = queryMediaStoreAudios()
                if (foundAudios.isNotEmpty()) {
                    mediaDao.insertAll(foundAudios)
                    audioCount = foundAudios.size
                }
            }

            syncInternalMediaFiles()
            videoCount to audioCount
        }

    private fun queryMediaStoreVideos(): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Video.Media.SIZE} > 0",
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val displayName = cursor.getString(nameCol) ?: "Video_$id.mp4"
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val folder = cursor.getString(bucketCol)?.takeIf { it.isNotBlank() } ?: "Device Videos"
                    val ext = displayName.substringAfterLast('.', "MP4").uppercase()
                    val mime = cursor.getString(mimeCol) ?: "video/*"

                    result.add(
                        MediaItemEntity(
                            uri = contentUri.toString(),
                            title = title,
                            displayName = displayName,
                            folderName = folder,
                            mediaType = MediaType.VIDEO,
                            mimeType = mime,
                            formatExtension = ext,
                            durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            width = cursor.getInt(widthCol).coerceAtLeast(0),
                            height = cursor.getInt(heightCol).coerceAtLeast(0),
                            dateAddedMs = cursor.getLong(dateCol) * 1000L
                        )
                    )
                }
            }
        }
        return result
    }

    private fun queryMediaStoreAudios(): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.BUCKET_DISPLAY_NAME
        )

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.SIZE} > 0",
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val displayName = cursor.getString(nameCol) ?: "Audio_$id.mp3"
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = cursor.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "Unknown Album" else rawAlbum
                    val folder = cursor.getString(bucketCol)?.takeIf { it.isNotBlank() } ?: "Device Music"
                    val ext = displayName.substringAfterLast('.', "MP3").uppercase()
                    val mime = cursor.getString(mimeCol) ?: "audio/*"

                    result.add(
                        MediaItemEntity(
                            uri = contentUri.toString(),
                            title = title,
                            displayName = displayName,
                            folderName = folder,
                            mediaType = MediaType.AUDIO,
                            mimeType = mime,
                            formatExtension = ext,
                            durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            artist = artist,
                            album = album,
                            dateAddedMs = cursor.getLong(dateCol) * 1000L
                        )
                    )
                }
            }
        }
        return result
    }

    suspend fun importMediaUris(uris: List<Uri>, forcedType: MediaType? = null, folderHint: String? = null): Int =
        withContext(Dispatchers.IO) {
            val entities = mutableListOf<MediaItemEntity>()
            for (uri in uris) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val item = extractEntityFromUri(uri, forcedType, folderHint)
                if (item != null) entities.add(item)
            }
            if (entities.isNotEmpty()) {
                mediaDao.insertAll(entities)
            }
            entities.size
        }

    suspend fun scanSafFolder(treeUri: Uri): Int = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0
        val folderName = rootDoc.name ?: "Scanned Folder"
        val discovered = mutableListOf<MediaItemEntity>()

        fun traverse(dir: DocumentFile, currentFolder: String, depth: Int) {
            if (depth > 4) return
            dir.listFiles().forEach { file ->
                if (file.isDirectory) {
                    traverse(file, file.name ?: currentFolder, depth + 1)
                } else if (file.isFile) {
                    val mime = file.type.orEmpty()
                    val name = file.name.orEmpty()
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val type = detectMediaType(mime, ext)
                    if (type != null) {
                        extractEntityFromUri(file.uri, type, currentFolder)?.let { discovered.add(it) }
                    }
                }
            }
        }

        traverse(rootDoc, folderName, 0)
        if (discovered.isNotEmpty()) {
            mediaDao.insertAll(discovered)
        }
        discovered.size
    }

    suspend fun syncInternalMediaFiles() = withContext(Dispatchers.IO) {
        val existingUris = mediaDao.getAllUris().toHashSet()
        val items = mutableListOf<MediaItemEntity>()

        fun maybeAdd(file: File, type: MediaType, folder: String, isDownloaded: Boolean) {
            val fileUri = Uri.fromFile(file).toString()
            if (fileUri !in existingUris) {
                items.add(extractEntityFromFile(file, type, folder, isDownloaded))
            }
        }

        downloadsDir.listFiles()?.filter { it.isFile && it.length() > 0 }?.forEach { file ->
            val ext = file.extension.lowercase()
            val type = detectMediaType("", ext) ?: MediaType.VIDEO
            maybeAdd(file, type, "Downloads", isDownloaded = true)
        }
        convertedAudioDir.listFiles()?.filter { it.isFile && it.length() > 0 }?.forEach { file ->
            maybeAdd(file, MediaType.AUDIO, "Converted Audio", isDownloaded = false)
        }
        optimizedVideosDir.listFiles()?.filter { it.isFile && it.length() > 0 }?.forEach { file ->
            maybeAdd(file, MediaType.VIDEO, "Optimized Videos", isDownloaded = false)
        }
        receivedSharesDir.listFiles()?.filter { it.isFile && it.length() > 0 }?.forEach { file ->
            val ext = file.extension.lowercase()
            val type = detectMediaType("", ext) ?: MediaType.VIDEO
            maybeAdd(file, type, "Wi-Fi Received", isDownloaded = false)
        }
        if (items.isNotEmpty()) {
            mediaDao.insertAll(items)
        }
    }

    suspend fun registerLocalFile(
        file: File,
        type: MediaType,
        folderName: String,
        isDownloaded: Boolean = false
    ): MediaItemEntity = withContext(Dispatchers.IO) {
        val entity = extractEntityFromFile(file, type, folderName, isDownloaded)
        mediaDao.upsert(entity)
        entity
    }

    private fun extractEntityFromFile(
        file: File,
        type: MediaType,
        folderName: String,
        isDownloaded: Boolean
    ): MediaItemEntity {
        val uri = Uri.fromFile(file).toString()
        val ext = file.extension.uppercase().ifBlank { if (type == MediaType.AUDIO) "M4A" else "MP4" }
        var durationMs = 0L
        var width = 0
        var height = 0
        var artist = "MS Player"
        var album = folderName

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "MS Player"
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: folderName
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        return MediaItemEntity(
            uri = uri,
            title = file.nameWithoutExtension,
            displayName = file.name,
            folderName = folderName,
            mediaType = type,
            mimeType = if (type == MediaType.AUDIO) "audio/*" else "video/*",
            formatExtension = ext,
            durationMs = durationMs,
            sizeBytes = file.length(),
            width = width,
            height = height,
            artist = artist,
            album = album,
            isDownloaded = isDownloaded
        )
    }

    private fun extractEntityFromUri(
        uri: Uri,
        forcedType: MediaType?,
        folderHint: String?
    ): MediaItemEntity? {
        val resolver = context.contentResolver
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Media_${System.currentTimeMillis()}"
        var sizeBytes = 0L
        val mime = resolver.getType(uri).orEmpty()

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) c.getString(nameIdx)?.let { displayName = it }
                    if (sizeIdx >= 0) sizeBytes = c.getLong(sizeIdx)
                }
            }
        }

        val ext = displayName.substringAfterLast('.', "").lowercase()
        val mediaType = forcedType ?: detectMediaType(mime, ext) ?: return null

        var durationMs = 0L
        var width = 0
        var height = 0
        var artist = "Unknown Artist"
        var album = folderHint ?: if (mediaType == MediaType.AUDIO) "Music" else "Camera & Library"

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        return MediaItemEntity(
            uri = uri.toString(),
            title = displayName.substringBeforeLast('.').ifBlank { displayName },
            displayName = displayName,
            folderName = folderHint ?: if (mediaType == MediaType.AUDIO) "Local Audio" else "Imported Videos",
            mediaType = mediaType,
            mimeType = mime.ifBlank { if (mediaType == MediaType.AUDIO) "audio/*" else "video/*" },
            formatExtension = ext.uppercase().ifBlank { if (mediaType == MediaType.AUDIO) "MP3" else "MP4" },
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            width = width,
            height = height,
            artist = artist,
            album = album
        )
    }

    /**
     * Encrypts a library video into the Private Vault using Android Keystore AES-256-GCM.
     */
    suspend fun hideToVault(item: MediaItemEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            val sourceUri = Uri.parse(item.uri)
            val ext = item.formatExtension.lowercase().ifBlank { "mp4" }
            val destFile = File(vaultDir, "v_${UUID.randomUUID().toString().take(12)}.$ext.msv")
            val inputStream = if (sourceUri.scheme == "file" && sourceUri.path != null) {
                File(sourceUri.path!!).inputStream()
            } else {
                context.contentResolver.openInputStream(sourceUri)
            } ?: return@withContext false

            val ivBase64 = inputStream.use { input ->
                VaultCryptoManager.encryptStreamToFile(input, destFile)
            }

            // Only remove internal app-owned files; never auto-delete external shared storage unexpectedly
            if (sourceUri.scheme == "file" && sourceUri.path != null) {
                val srcFile = File(sourceUri.path!!)
                if (srcFile.absolutePath.startsWith(context.filesDir.absolutePath)) {
                    runCatching { srcFile.delete() }
                }
            }

            vaultDao.insertVaultItem(
                VaultItemEntity(
                    vaultFilePath = destFile.absolutePath,
                    originalTitle = item.title,
                    originalFolder = item.folderName,
                    originalUri = item.uri,
                    mimeType = item.mimeType,
                    durationMs = item.durationMs,
                    sizeBytes = destFile.length(),
                    width = item.width,
                    height = item.height,
                    isEncrypted = true,
                    ivBase64 = ivBase64
                )
            )
            mediaDao.deleteByIds(listOf(item.id))
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Encrypts any picked Photo or Video URI directly into the Private Vault using AES-256-GCM.
     */
    suspend fun hideUriToVault(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "VaultMedia_${System.currentTimeMillis()}"
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) c.getString(idx)?.let { displayName = it }
                    }
                }
            }
            val isImage = mime.startsWith("image/")
            val ext = displayName.substringAfterLast('.', if (isImage) "jpg" else "mp4").lowercase()
            val destFile = File(vaultDir, "v_${UUID.randomUUID().toString().take(12)}.$ext.msv")

            var durationMs = 0L
            var width = 0
            var height = 0
            if (!isImage) {
                val retriever = MediaMetadataRetriever()
                runCatching {
                    retriever.setDataSource(context, uri)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                }
                runCatching { retriever.release() }
            }

            val inputStream = resolver.openInputStream(uri) ?: return@withContext false
            val ivBase64 = inputStream.use { input ->
                VaultCryptoManager.encryptStreamToFile(input, destFile)
            }

            vaultDao.insertVaultItem(
                VaultItemEntity(
                    vaultFilePath = destFile.absolutePath,
                    originalTitle = displayName.substringBeforeLast('.').ifBlank { displayName },
                    originalFolder = if (isImage) "Private Photos" else "Private Videos",
                    originalUri = uri.toString(),
                    mimeType = mime,
                    durationMs = durationMs,
                    sizeBytes = destFile.length(),
                    width = width,
                    height = height,
                    isEncrypted = true,
                    ivBase64 = ivBase64
                )
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Prepares a vault item for temporary playback/viewing by decrypting into wiped cache if encrypted.
     */
    suspend fun prepareVaultFileForPlayback(vaultItem: VaultItemEntity): File? = withContext(Dispatchers.IO) {
        val src = File(vaultItem.vaultFilePath)
        if (!src.exists()) return@withContext null
        if (!vaultItem.isEncrypted || vaultItem.ivBase64.isBlank()) {
            return@withContext src
        }
        val ext = when {
            vaultItem.mimeType.startsWith("image/png") -> "png"
            vaultItem.mimeType.startsWith("image/webp") -> "webp"
            vaultItem.mimeType.startsWith("image/") -> "jpg"
            else -> "mp4"
        }
        runCatching {
            VaultCryptoManager.decryptToTempFile(context, src, vaultItem.ivBase64, ext)
        }.getOrNull()
    }

    fun wipeVaultTempCache() {
        VaultCryptoManager.wipeTempPlaybackCache(context)
    }

    suspend fun restoreFromVault(vaultItem: VaultItemEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            val src = File(vaultItem.vaultFilePath)
            if (!src.exists()) {
                vaultDao.deleteVaultItem(vaultItem.id)
                return@withContext false
            }
            val isImage = vaultItem.mimeType.startsWith("image/")
            val ext = when {
                vaultItem.mimeType.startsWith("image/png") -> "png"
                vaultItem.mimeType.startsWith("image/webp") -> "webp"
                isImage -> "jpg"
                else -> "mp4"
            }
            val restoredFile = VideoToAudioConverter.buildUniqueFile(
                dir = downloadsDir,
                baseName = "${vaultItem.originalTitle}_restored",
                extension = ext
            )

            if (vaultItem.isEncrypted && vaultItem.ivBase64.isNotBlank()) {
                FileOutputStream(restoredFile).use { fos ->
                    VaultCryptoManager.decryptFileToStream(src, vaultItem.ivBase64, fos)
                }
            } else {
                src.copyTo(restoredFile, overwrite = true)
            }
            src.delete()

            if (!isImage) {
                registerLocalFile(restoredFile, MediaType.VIDEO, vaultItem.originalFolder.ifBlank { "Restored" })
            }
            vaultDao.deleteVaultItem(vaultItem.id)
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun deleteVaultItemPermanently(vaultItem: VaultItemEntity) = withContext(Dispatchers.IO) {
        runCatching { File(vaultItem.vaultFilePath).delete() }
        vaultDao.deleteVaultItem(vaultItem.id)
    }

    suspend fun recordPlayback(
        uri: String,
        title: String,
        mediaType: MediaType,
        durationMs: Long,
        positionMs: Long,
        incrementPlayCount: Boolean = false
    ) {
        mediaDao.updatePlaybackPosition(
            uri = uri,
            positionMs = positionMs,
            playedAtMs = System.currentTimeMillis(),
            incrementCount = if (incrementPlayCount) 1 else 0
        )
        historyDao.upsertHistory(
            PlaybackHistoryEntity(
                uri = uri,
                title = title,
                mediaType = mediaType,
                durationMs = durationMs,
                positionMs = positionMs,
                playedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = mediaDao.setFavorite(id, favorite)
    suspend fun renameMedia(id: Long, newTitle: String) = mediaDao.rename(id, newTitle.trim())
    suspend fun setExternalSubtitle(mediaUri: String, subUri: String?) = mediaDao.setSubtitleUri(mediaUri, subUri)

    /**
     * Soft-deletes items into Recently Deleted without erasing user files on disk.
     */
    suspend fun moveToTrash(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        mediaDao.setTrashed(items.map { it.id }, System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(items: List<MediaItemEntity>) {
        if (items.isEmpty()) return
        mediaDao.setTrashed(items.map { it.id }, 0L)
    }

    /**
     * Permanently removes items only after explicit user confirmation.
     */
    suspend fun deleteMediaItemsPermanently(items: List<MediaItemEntity>) = withContext(Dispatchers.IO) {
        items.forEach { item ->
            val u = Uri.parse(item.uri)
            if (u.scheme == "file" && u.path != null) {
                val f = File(u.path!!)
                if (f.absolutePath.startsWith(context.filesDir.absolutePath)) {
                    runCatching { f.delete() }
                }
            }
        }
        mediaDao.deleteByIds(items.map { it.id })
    }

    suspend fun createPlaylist(name: String): Long = playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    suspend fun deletePlaylist(id: Long) = playlistDao.deletePlaylist(id)
    suspend fun addTrackToPlaylist(playlistId: Long, mediaId: Long) =
        playlistDao.addTrackToPlaylist(PlaylistItemCrossRef(playlistId, mediaId))

    suspend fun removeTrackFromPlaylist(playlistId: Long, mediaId: Long) =
        playlistDao.removeTrackFromPlaylist(playlistId, mediaId)

    suspend fun clearHistory() = historyDao.clearHistory()

    suspend fun recordTransfer(
        direction: String,
        fileName: String,
        sizeBytes: Long,
        peerAddress: String,
        status: String
    ) {
        toolsDao.insertTransferHistory(
            TransferHistoryEntity(
                direction = direction,
                fileName = fileName,
                sizeBytes = sizeBytes,
                peerAddress = peerAddress,
                status = status
            )
        )
    }

    suspend fun clearTransferHistory() = toolsDao.clearTransferHistory()

    suspend fun saveCustomEqPreset(name: String, bandLevelsMb: List<Short>, bassBoost: Int, virtualizer: Int) {
        toolsDao.insertCustomEqPreset(
            CustomEqPresetEntity(
                name = name.trim(),
                bandLevelsCsv = bandLevelsMb.joinToString(","),
                bassBoost = bassBoost,
                virtualizer = virtualizer
            )
        )
    }

    suspend fun deleteCustomEqPreset(id: Long) = toolsDao.deleteCustomEqPreset(id)

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        calculateDirSize(context.cacheDir)
    }

    suspend fun clearAppCaches(): Long = withContext(Dispatchers.IO) {
        val before = calculateDirSize(context.cacheDir)
        VaultCryptoManager.wipeTempPlaybackCache(context)
        context.cacheDir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        before
    }

    private fun calculateDirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { calculateDirSize(it) } ?: 0L
    }

    fun getShareableUri(item: MediaItemEntity): Uri {
        val parsed = Uri.parse(item.uri)
        if (parsed.scheme == "file" && parsed.path != null) {
            val file = File(parsed.path!!)
            if (file.exists()) {
                return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        }
        return parsed
    }

    companion object {
        private val VIDEO_EXTS = setOf("mp4", "mkv", "m4v", "mov", "avi", "flv", "3gp", "wmv", "ts", "rmvb", "webm", "m3u8")
        private val AUDIO_EXTS = setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma", "amr")

        fun detectMediaType(mime: String, ext: String): MediaType? = when {
            mime.startsWith("video/") || ext in VIDEO_EXTS -> MediaType.VIDEO
            mime.startsWith("audio/") || ext in AUDIO_EXTS -> MediaType.AUDIO
            else -> null
        }
    }
}
