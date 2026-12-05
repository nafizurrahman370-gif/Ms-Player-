package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.MSPlayerDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.TransferHistoryEntity
import com.example.player.SubtitleParser
import com.example.tools.LocalTransferServer
import com.example.tools.VideoToAudioConverter
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MSPlayer2Tests {

    @Test
    fun `Room MIGRATION_1_2 preserves v1 media and vault rows and creates new tables`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "ms_player_migration_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Create a real MS Player v1.0.1 SQLite schema with pre-existing user data
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.use { db ->
            db.execSQL(
                """
                CREATE TABLE media_items (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    uri TEXT NOT NULL,
                    title TEXT NOT NULL,
                    displayName TEXT NOT NULL,
                    folderName TEXT NOT NULL,
                    mediaType TEXT NOT NULL,
                    mimeType TEXT NOT NULL,
                    formatExtension TEXT NOT NULL,
                    durationMs INTEGER NOT NULL,
                    sizeBytes INTEGER NOT NULL,
                    width INTEGER NOT NULL,
                    height INTEGER NOT NULL,
                    artist TEXT NOT NULL,
                    album TEXT NOT NULL,
                    dateAddedMs INTEGER NOT NULL,
                    lastPositionMs INTEGER NOT NULL,
                    lastPlayedAtMs INTEGER NOT NULL,
                    isFavorite INTEGER NOT NULL,
                    isHidden INTEGER NOT NULL,
                    isDownloaded INTEGER NOT NULL,
                    externalSubtitleUri TEXT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX index_media_items_uri ON media_items (uri)")
            db.execSQL("CREATE INDEX index_media_items_mediaType_isHidden ON media_items (mediaType, isHidden)")
            db.execSQL("CREATE INDEX index_media_items_folderName ON media_items (folderName)")

            db.execSQL(
                """
                CREATE TABLE playback_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    uri TEXT NOT NULL,
                    title TEXT NOT NULL,
                    mediaType TEXT NOT NULL,
                    durationMs INTEGER NOT NULL,
                    positionMs INTEGER NOT NULL,
                    playedAtMs INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX index_playback_history_uri ON playback_history (uri)")

            db.execSQL(
                """
                CREATE TABLE playlists (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    createdAtMs INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE playlist_items (
                    playlistId INTEGER NOT NULL,
                    mediaId INTEGER NOT NULL,
                    addedAtMs INTEGER NOT NULL,
                    PRIMARY KEY(playlistId, mediaId)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE vault_items (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    vaultFilePath TEXT NOT NULL,
                    originalTitle TEXT NOT NULL,
                    originalFolder TEXT NOT NULL,
                    originalUri TEXT NOT NULL,
                    mimeType TEXT NOT NULL,
                    durationMs INTEGER NOT NULL,
                    sizeBytes INTEGER NOT NULL,
                    width INTEGER NOT NULL,
                    height INTEGER NOT NULL,
                    hiddenAtMs INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE download_tasks (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    url TEXT NOT NULL,
                    fileName TEXT NOT NULL,
                    localFilePath TEXT NOT NULL,
                    downloadedBytes INTEGER NOT NULL,
                    totalBytes INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    errorMessage TEXT,
                    createdAtMs INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE conversion_jobs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    sourceUri TEXT NOT NULL,
                    sourceTitle TEXT NOT NULL,
                    outputFilePath TEXT NOT NULL,
                    outputTitle TEXT NOT NULL,
                    bitrateKbps INTEGER NOT NULL,
                    format TEXT NOT NULL,
                    progress REAL NOT NULL,
                    status TEXT NOT NULL,
                    errorMessage TEXT,
                    createdAtMs INTEGER NOT NULL
                )
                """.trimIndent()
            )

            // Seed v1 user video + vault item
            db.execSQL(
                """
                INSERT INTO media_items (
                    uri, title, displayName, folderName, mediaType, mimeType, formatExtension,
                    durationMs, sizeBytes, width, height, artist, album, dateAddedMs,
                    lastPositionMs, lastPlayedAtMs, isFavorite, isHidden, isDownloaded, externalSubtitleUri
                ) VALUES (
                    'content://media/video/42', 'Vacation 4K', 'Vacation_4K.mp4', 'Camera', 'VIDEO',
                    'video/mp4', 'MP4', 120000, 45000000, 3840, 2160, 'Unknown', 'Unknown', 1700000000,
                    35000, 1700000500, 1, 0, 0, NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO vault_items (
                    vaultFilePath, originalTitle, originalFolder, originalUri, mimeType,
                    durationMs, sizeBytes, width, height, hiddenAtMs
                ) VALUES (
                    '/data/vault/secret.mp4', 'Private Clip', 'Camera', 'content://media/video/99',
                    'video/mp4', 45000, 8000000, 1920, 1080, 1700000100
                )
                """.trimIndent()
            )
            db.version = 1
        }

        // Open with Room v2 and run MIGRATION_1_2
        val migratedDb = Room.databaseBuilder(context, MSPlayerDatabase::class.java, dbName)
            .addMigrations(MSPlayerDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val videos = migratedDb.mediaDao().observeByType(com.example.data.model.MediaType.VIDEO).first()
            assertEquals(1, videos.size)
            assertEquals("Vacation 4K", videos.first().title)
            assertEquals(35000L, videos.first().lastPositionMs)
            assertEquals(0, videos.first().playCount)
            assertEquals(0L, videos.first().trashedAtMs)

            val vault = migratedDb.vaultDao().observeVaultItems().first()
            assertEquals(1, vault.size)
            assertEquals("Private Clip", vault.first().originalTitle)
            assertFalse(vault.first().isEncrypted)
            assertEquals("", vault.first().ivBase64)

            // Verify new v2 tables accept inserts cleanly
            migratedDb.toolsDao().insertTransferHistory(
                TransferHistoryEntity(
                    direction = "SEND",
                    fileName = "Vacation_4K.mp4",
                    sizeBytes = 45000000L,
                    peerAddress = "192.168.1.42",
                    status = "COMPLETED"
                )
            )
            val transfers = migratedDb.toolsDao().observeTransferHistory().first()
            assertEquals(1, transfers.size)

            migratedDb.toolsDao().insertCustomEqPreset(
                CustomEqPresetEntity(
                    name = "Night Cinema",
                    bandLevelsCsv = "200,100,0,150,300",
                    bassBoost = 400,
                    virtualizer = 250
                )
            )
            val presets = migratedDb.toolsDao().observeCustomEqPresets().first()
            assertEquals(1, presets.size)
            assertEquals("Night Cinema", presets.first().name)
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `PBKDF2 credential hashing uses unique salts and preserves legacy SHA-256 verification`() {
        val hashA = PreferencesRepository.hashPbkdf2("2468")
        val hashB = PreferencesRepository.hashPbkdf2("2468")

        assertTrue(hashA.startsWith("pbkdf2:"))
        assertNotEquals("Each PBKDF2 hash must use a fresh random salt", hashA, hashB)
        assertTrue(PreferencesRepository.verifyHash("2468", hashA))
        assertTrue(PreferencesRepository.verifyHash("2468", hashB))
        assertFalse(PreferencesRepository.verifyHash("1234", hashA))

        // Verify backward compatibility for v1.0.1 SHA-256 vault PINs
        val legacyHash = PreferencesRepository.sha256("9988")
        assertTrue(PreferencesRepository.verifyHash("9988", legacyHash))
        assertFalse(PreferencesRepository.verifyHash("0000", legacyHash))
    }

    @Test
    fun `SubtitleParser parses SRT and VTT cues and applies sync delay accurately`() {
        val srt = """
            1
            00:00:01,000 --> 00:00:04,000
            Hello <b>MS Player 2.0</b>

            2
            00:00:05,500 --> 00:00:08,000
            Second cue line
        """.trimIndent()

        val cues = SubtitleParser.parseRawText(srt)
        assertEquals(2, cues.size)
        assertEquals("Hello MS Player 2.0", cues[0].text)
        assertEquals("Hello MS Player 2.0", SubtitleParser.findCueAt(cues, 2000L, 0L))
        assertNull(SubtitleParser.findCueAt(cues, 4500L, 0L))

        // With +1000ms subtitle delay, cue 1 (1000..4000) appears at playback time 2000..5000
        assertEquals("Hello MS Player 2.0", SubtitleParser.findCueAt(cues, 4500L, 1000L))
    }

    @Test
    fun `LocalTransferServer session tokens and unique output filenames work safely`() {
        val token1 = LocalTransferServer.generateSessionToken()
        val token2 = LocalTransferServer.generateSessionToken()
        assertEquals(6, token1.length)
        assertEquals(6, token2.length)
        assertTrue(token1.all { it.isLetterOrDigit() })

        val context = ApplicationProvider.getApplicationContext<Context>()
        val testDir = File(context.cacheDir, "unique_name_test_${System.nanoTime()}")
        try {
            val first = VideoToAudioConverter.buildUniqueFile(testDir, "Concert Live", "m4a")
            assertEquals("Concert Live.m4a", first.name)
            first.writeText("audio-bytes")

            val second = VideoToAudioConverter.buildUniqueFile(testDir, "Concert Live", "m4a")
            assertNotEquals(first.name, second.name)
            assertEquals("Concert Live_2.m4a", second.name)
        } finally {
            testDir.deleteRecursively()
        }
    }

    @Test
    fun `FormatUtils formats durations and resolutions cleanly`() {
        assertEquals("02:05", FormatUtils.formatDuration(125_000L))
        assertEquals("1:01:01", FormatUtils.formatDuration(3_661_000L))
        assertEquals("4K UHD", FormatUtils.resolutionLabel(3840, 2160))
        assertEquals("1080p", FormatUtils.resolutionLabel(1920, 1080))
        assertNotNull(FormatUtils.formatFileSize(5_242_880L))
    }
}
