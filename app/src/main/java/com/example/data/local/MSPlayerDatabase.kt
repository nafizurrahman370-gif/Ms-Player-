package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.ConversionStatus
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType

class MSTypeConverters {
    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(value: String): MediaType = runCatching { MediaType.valueOf(value) }.getOrDefault(MediaType.VIDEO)

    @TypeConverter
    fun fromDownloadStatus(value: DownloadStatus): String = value.name

    @TypeConverter
    fun toDownloadStatus(value: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.QUEUED)

    @TypeConverter
    fun fromConversionStatus(value: ConversionStatus): String = value.name

    @TypeConverter
    fun toConversionStatus(value: String): ConversionStatus =
        runCatching { ConversionStatus.valueOf(value) }.getOrDefault(ConversionStatus.QUEUED)
}

@Database(
    entities = [
        MediaItemEntity::class,
        PlaybackHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistItemCrossRef::class,
        VaultItemEntity::class,
        DownloadTaskEntity::class,
        ConversionJobEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(MSTypeConverters::class)
abstract class MSPlayerDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun historyDao(): HistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun vaultDao(): VaultDao
    abstract fun toolsDao(): ToolsDao

    companion object {
        @Volatile
        private var INSTANCE: MSPlayerDatabase? = null

        fun getInstance(context: Context): MSPlayerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MSPlayerDatabase::class.java,
                    "ms_player.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
