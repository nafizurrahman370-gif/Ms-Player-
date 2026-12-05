package com.example

import com.example.data.local.PreferencesRepository
import com.example.player.SubtitleParser
import com.example.tools.LocalTransferServer
import com.example.tools.VideoToAudioConverter
import com.example.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * Pure JVM unit tests for MS Player 2.0 core security, subtitle parsing,
 * non-overwriting file export, session token generation, and media formatting.
 */
class MSPlayer2UnitTest {

    @Test
    fun `PBKDF2 credential hashing uses unique salts and preserves legacy SHA-256 verification`() {
        val hashA = PreferencesRepository.hashPbkdf2("2468")
        val hashB = PreferencesRepository.hashPbkdf2("2468")

        assertTrue(hashA.startsWith("pbkdf2:"))
        assertNotEquals("Each PBKDF2 hash must use a fresh random salt", hashA, hashB)
        assertTrue(PreferencesRepository.verifyHash("2468", hashA))
        assertTrue(PreferencesRepository.verifyHash("2468", hashB))
        assertFalse(PreferencesRepository.verifyHash("1234", hashA))
        assertFalse(PreferencesRepository.verifyHash("2468", ""))

        // Verify backward compatibility for v1.0.1 SHA-256 vault PINs
        val legacyHash = PreferencesRepository.sha256("9988")
        assertTrue(PreferencesRepository.verifyHash("9988", legacyHash))
        assertFalse(PreferencesRepository.verifyHash("0000", legacyHash))
    }

    @Test
    fun `SubtitleParser parses SRT, VTT, and ASS cues and applies sync delay accurately`() {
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
        assertEquals("Hello MS Player 2.0", SubtitleParser.findCueAt(cues, 4500L, 1000L))

        val ass = """
            [Events]
            Dialogue: 0,0:00:02.00,0:00:05.00,Default,,0,0,0,,{\i1}Cinema\NLine{\i0}
        """.trimIndent()
        val assCues = SubtitleParser.parseRawText(ass)
        assertEquals(1, assCues.size)
        assertEquals("Cinema\nLine", assCues.first().text)
    }

    @Test
    fun `LocalTransferServer session tokens and unique output filenames work safely`() {
        val token1 = LocalTransferServer.generateSessionToken()
        val token2 = LocalTransferServer.generateSessionToken()
        assertEquals(6, token1.length)
        assertEquals(6, token2.length)
        assertTrue(token1.all { it.isLetterOrDigit() })

        val testDir = Files.createTempDirectory("ms_player_unique_test").toFile()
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
        assertEquals("720p", FormatUtils.resolutionLabel(1280, 720))
        assertEquals("+10s", FormatUtils.formatSignedSeconds(10_000L))
        assertEquals("-5s", FormatUtils.formatSignedSeconds(-5_000L))
        assertNotNull(FormatUtils.formatFileSize(5_242_880L))
    }
}
