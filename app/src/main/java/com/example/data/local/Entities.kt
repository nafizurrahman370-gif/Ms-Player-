package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ConversionStatus
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType

@Entity(
    tableName = "media_items",
    indices = [
        Index(value = ["uri"], unique = true),
        Index(value = ["mediaType", "isHidden"]),
        Index(value = ["folderName"])
    ]
)
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val title: String,
    val displayName: String,
    val folderName: String,
    val mediaType: MediaType,
    val mimeType: String,
    val formatExtension: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val artist: String = "Unknown Artist",
    val album: String = "Unknown Album",
    val dateAddedMs: Long = System.currentTimeMillis(),
    val lastPositionMs: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isDownloaded: Boolean = false,
    val externalSubtitleUri: String? = null,
    @ColumnInfo(defaultValue = "0") val playCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val trashedAtMs: Long = 0L
)

@Entity(
    tableName = "playback_history",
    indices = [Index(value = ["uri"], unique = true)]
)
data class PlaybackHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val title: String,
    val mediaType: MediaType,
    val durationMs: Long,
    val positionMs: Long,
    val playedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "mediaId"]
)
data class PlaylistItemCrossRef(
    val playlistId: Long,
    val mediaId: Long,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vaultFilePath: String,
    val originalTitle: String,
    val originalFolder: String,
    val originalUri: String,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val hiddenAtMs: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val isEncrypted: Boolean = false,
    @ColumnInfo(defaultValue = "''") val ivBase64: String = ""
)

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val localFilePath: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversion_jobs")
data class ConversionJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceUri: String,
    val sourceTitle: String,
    val outputFilePath: String,
    val outputTitle: String,
    val bitrateKbps: Int,
    val format: String,
    val progress: Float = 0f,
    val status: ConversionStatus = ConversionStatus.QUEUED,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "transfer_history")
data class TransferHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: String, // "SEND" or "RECEIVE"
    val fileName: String,
    val sizeBytes: Long,
    val peerAddress: String,
    val status: String, // "COMPLETED", "CANCELLED", "FAILED"
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_eq_presets")
data class CustomEqPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bandLevelsCsv: String,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
)
