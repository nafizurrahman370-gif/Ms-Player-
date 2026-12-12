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

    @Test
    fun `ThemeManager and SharedThemeResolver resolve Light, Dark, and System Default accurately`() {
        assertFalse(com.example.ui.theme.ThemeManager.resolveDarkTheme(com.msplayer.shared.ThemeMode.LIGHT, systemInDarkTheme = true))
        assertFalse(com.example.ui.theme.ThemeManager.resolveDarkTheme(com.msplayer.shared.ThemeMode.LIGHT, systemInDarkTheme = false))
        assertTrue(com.example.ui.theme.ThemeManager.resolveDarkTheme(com.msplayer.shared.ThemeMode.DARK, systemInDarkTheme = false))
        assertTrue(com.example.ui.theme.ThemeManager.resolveDarkTheme(com.msplayer.shared.ThemeMode.DARK, systemInDarkTheme = true))
        assertTrue(com.example.ui.theme.ThemeManager.resolveDarkTheme(com.msplayer.shared.ThemeMode.SYSTEM, systemInDarkTheme = true))
        assertFalse(com.example.ui.theme.ThemeManager.resolveDarkTheme(com.msplayer.shared.ThemeMode.SYSTEM, systemInDarkTheme = false))

        // Persistence round-trip & legacy v1.0.1 boolean migration
        assertEquals(com.msplayer.shared.ThemeMode.LIGHT, com.msplayer.shared.SharedThemeResolver.parseThemeMode("LIGHT", true))
        assertEquals(com.msplayer.shared.ThemeMode.DARK, com.msplayer.shared.SharedThemeResolver.parseThemeMode("DARK", false))
        assertEquals(com.msplayer.shared.ThemeMode.SYSTEM, com.msplayer.shared.SharedThemeResolver.parseThemeMode("SYSTEM", true))
        assertEquals(com.msplayer.shared.ThemeMode.LIGHT, com.msplayer.shared.SharedThemeResolver.parseThemeMode(null, false))
        assertEquals(com.msplayer.shared.ThemeMode.DARK, com.msplayer.shared.SharedThemeResolver.parseThemeMode(null, true))
        assertEquals(com.msplayer.shared.ThemeMode.SYSTEM, com.msplayer.shared.SharedThemeResolver.parseThemeMode(null, null))

        // Verify distinct light & dark color schemes and glass tokens across all 5 accent palettes
        com.example.data.model.AccentPalette.entries.forEach { accent ->
            val darkScheme = com.example.ui.theme.ThemeManager.colorScheme(isDark = true, accent = accent)
            val lightScheme = com.example.ui.theme.ThemeManager.colorScheme(isDark = false, accent = accent)
            assertNotEquals(darkScheme.background, lightScheme.background)
            assertNotEquals(darkScheme.onSurface, lightScheme.onSurface)

            val darkGlass = com.example.ui.theme.ThemeManager.glassColors(isDark = true, accent = accent)
            val lightGlass = com.example.ui.theme.ThemeManager.glassColors(isDark = false, accent = accent)
            assertTrue(darkGlass.isDark)
            assertFalse(lightGlass.isDark)
        }

        // Verify shared cross-platform formatter matches Android FormatUtils
        assertEquals("02:05", com.msplayer.shared.SharedMediaFormatter.formatDuration(125_000L))
        assertEquals("4K UHD", com.msplayer.shared.SharedMediaFormatter.resolutionLabel(3840, 2160))
    }

    @Test
    fun `AdMobConfig enforces strict test vs production ID separation and keeps optional formats off by default`() {
        val demoAppId = com.example.monetization.AdMobConfig.OFFICIAL_DEMO_APP_ID
        val demoBannerId = com.example.monetization.AdMobConfig.OFFICIAL_DEMO_BANNER_ID
        val fakeProdAppId = "ca-app-pub-1234567890123456~1234567890"
        val fakeProdBannerId = "ca-app-pub-1234567890123456/0987654321"

        assertTrue(com.example.monetization.AdMobConfig.isValidAppId(demoAppId))
        assertTrue(com.example.monetization.AdMobConfig.isValidAdUnitId(demoBannerId))
        assertTrue(com.example.monetization.AdMobConfig.isOfficialGoogleTestId(demoAppId))
        assertFalse(com.example.monetization.AdMobConfig.isOfficialGoogleTestId(fakeProdAppId))

        // Debug mode accepts official demo IDs and rejects production IDs
        assertTrue(com.example.monetization.AdMobConfig.isAllowedForCurrentBuild(demoAppId, demoBannerId, testMode = true))
        assertFalse(com.example.monetization.AdMobConfig.isAllowedForCurrentBuild(fakeProdAppId, fakeProdBannerId, testMode = true))

        // Release mode rejects official demo IDs and empty placeholders, and accepts real production IDs
        assertFalse(com.example.monetization.AdMobConfig.isAllowedForCurrentBuild(demoAppId, demoBannerId, testMode = false))
        assertFalse(com.example.monetization.AdMobConfig.isAllowedForCurrentBuild("", "", testMode = false))
        assertTrue(com.example.monetization.AdMobConfig.isAllowedForCurrentBuild(fakeProdAppId, fakeProdBannerId, testMode = false))

        // Optional ad formats remain strictly disabled by default
        assertFalse(com.example.monetization.AdMobConfig.INTERSTITIAL_ADS_ENABLED)
        assertFalse(com.example.monetization.AdMobConfig.REWARDED_ADS_ENABLED)
        assertFalse(com.example.monetization.AdMobConfig.APP_OPEN_ADS_ENABLED)
    }

    @Test
    fun `AdDisplayPolicy, PremiumEntitlementProvider, and AdMediationRegistry uphold playback, consent, and free defaults`() {
        // Browsing ads are allowed only when enabled, consented, non-premium, and not playing media
        assertTrue(
            com.example.monetization.AdDisplayPolicy.canShowBrowsingAd(
                buildAdsEnabled = true,
                hasActiveUnitId = true,
                userAdsEnabled = true,
                isPremiumAdFree = false,
                canRequestConsentAds = true,
                isVideoPlaybackOpen = false
            )
        )
        // Blocked during playback, when user disables ads, when UMP consent disallows, or for premium users
        assertFalse(
            com.example.monetization.AdDisplayPolicy.canShowBrowsingAd(
                buildAdsEnabled = true,
                hasActiveUnitId = true,
                userAdsEnabled = true,
                isPremiumAdFree = false,
                canRequestConsentAds = true,
                isVideoPlaybackOpen = true
            )
        )
        assertFalse(
            com.example.monetization.AdDisplayPolicy.canShowBrowsingAd(
                buildAdsEnabled = true,
                hasActiveUnitId = true,
                userAdsEnabled = false,
                isPremiumAdFree = false,
                canRequestConsentAds = true,
                isVideoPlaybackOpen = false
            )
        )
        assertFalse(
            com.example.monetization.AdDisplayPolicy.canShowBrowsingAd(
                buildAdsEnabled = true,
                hasActiveUnitId = true,
                userAdsEnabled = true,
                isPremiumAdFree = true,
                canRequestConsentAds = true,
                isVideoPlaybackOpen = false
            )
        )
        assertFalse(
            com.example.monetization.AdDisplayPolicy.canShowBrowsingAd(
                buildAdsEnabled = true,
                hasActiveUnitId = true,
                userAdsEnabled = true,
                isPremiumAdFree = false,
                canRequestConsentAds = false,
                isVideoPlaybackOpen = false
            )
        )

        // Default entitlement provider never grants insecure local premium unlock
        val entitlement = com.example.monetization.StandardFreeEntitlementProvider()
        assertFalse(entitlement.entitlementState.value.isPremiumActive)
        assertFalse(entitlement.entitlementState.value.isAdFree)
        assertFalse(entitlement.hasFeature(com.example.monetization.PremiumFeature.AD_FREE_BROWSING))

        // Mediation registry runs independently with AdMob Direct active and optional partners unbundled
        val registry = com.example.monetization.AdMediationRegistry()
        val snapshots = registry.getSnapshots()
        val admob = snapshots.first { it.partnerId == com.example.monetization.MediationPartnerId.ADMOB_DIRECT }
        assertEquals(com.example.monetization.MediationAdapterState.READY, admob.state)
        assertTrue(registry.activePartnersSummary().contains("Google AdMob"))
    }
}
