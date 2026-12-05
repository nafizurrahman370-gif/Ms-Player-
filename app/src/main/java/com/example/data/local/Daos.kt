package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ConversionStatus
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items WHERE mediaType = :type AND isHidden = 0 AND trashedAtMs = 0 ORDER BY dateAddedMs DESC")
    fun observeByType(type: MediaType): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isHidden = 0 AND trashedAtMs = 0 ORDER BY dateAddedMs DESC")
    fun observeAllVisible(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE trashedAtMs > 0 ORDER BY trashedAtMs DESC")
    fun observeTrashed(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): MediaItemEntity?

    @Query("SELECT uri FROM media_items")
    suspend fun getAllUris(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<MediaItemEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaItemEntity): Long

    @Update
    suspend fun update(item: MediaItemEntity)

    @Query(
        """
        UPDATE media_items
        SET lastPositionMs = :positionMs,
            lastPlayedAtMs = :playedAtMs,
            playCount = CASE WHEN :incrementCount = 1 THEN playCount + 1 ELSE playCount END
        WHERE uri = :uri
        """
    )
    suspend fun updatePlaybackPosition(
        uri: String,
        positionMs: Long,
        playedAtMs: Long = System.currentTimeMillis(),
        incrementCount: Int = 0
    )

    @Query("UPDATE media_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE media_items SET title = :newTitle WHERE id = :id")
    suspend fun rename(id: Long, newTitle: String)

    @Query("UPDATE media_items SET externalSubtitleUri = :subtitleUri WHERE uri = :mediaUri")
    suspend fun setSubtitleUri(mediaUri: String, subtitleUri: String?)

    @Query("UPDATE media_items SET trashedAtMs = :trashedAtMs WHERE id IN (:ids)")
    suspend fun setTrashed(ids: List<Long>, trashedAtMs: Long)

    @Query("DELETE FROM media_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM media_items WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM playback_history ORDER BY playedAtMs DESC LIMIT 40")
    fun observeRecentHistory(): Flow<List<PlaybackHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history")
    suspend fun clearHistory()
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(ref: PlaylistItemCrossRef)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, mediaId: Long)

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN playlist_items pi ON m.id = pi.mediaId
        WHERE pi.playlistId = :playlistId AND m.isHidden = 0 AND m.trashedAtMs = 0
        ORDER BY pi.addedAtMs DESC
        """
    )
    fun observeTracksForPlaylist(playlistId: Long): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM playlist_items")
    fun observeAllCrossRefs(): Flow<List<PlaylistItemCrossRef>>
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY hiddenAtMs DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(item: VaultItemEntity): Long

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteVaultItem(id: Long)
}

@Dao
interface ToolsDao {
    @Query("SELECT * FROM download_tasks ORDER BY createdAtMs DESC")
    fun observeDownloads(): Flow<List<DownloadTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(task: DownloadTaskEntity): Long

    @Query("UPDATE download_tasks SET downloadedBytes = :downloaded, totalBytes = :total, status = :status, errorMessage = :error WHERE id = :id")
    suspend fun updateDownloadProgress(
        id: Long,
        downloaded: Long,
        total: Long,
        status: DownloadStatus,
        error: String? = null
    )

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteDownload(id: Long)

    @Query("SELECT * FROM conversion_jobs ORDER BY createdAtMs DESC")
    fun observeConversions(): Flow<List<ConversionJobEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversion(job: ConversionJobEntity): Long

    @Query("UPDATE conversion_jobs SET progress = :progress, status = :status, errorMessage = :error WHERE id = :id")
    suspend fun updateConversionProgress(
        id: Long,
        progress: Float,
        status: ConversionStatus,
        error: String? = null
    )

    @Query("DELETE FROM conversion_jobs WHERE id = :id")
    suspend fun deleteConversion(id: Long)

    @Query("SELECT * FROM transfer_history ORDER BY timestampMs DESC LIMIT 50")
    fun observeTransferHistory(): Flow<List<TransferHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransferHistory(entry: TransferHistoryEntity): Long

    @Query("DELETE FROM transfer_history")
    suspend fun clearTransferHistory()

    @Query("SELECT * FROM custom_eq_presets ORDER BY createdAtMs DESC")
    fun observeCustomEqPresets(): Flow<List<CustomEqPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomEqPreset(preset: CustomEqPresetEntity): Long

    @Query("DELETE FROM custom_eq_presets WHERE id = :id")
    suspend fun deleteCustomEqPreset(id: Long)
}
