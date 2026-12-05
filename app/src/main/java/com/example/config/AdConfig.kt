package com.example.config

/**
 * Non-Play-Store Ad System Configuration (Adsterra / Direct Web Script Ready).
 *
 * Flip [ENABLE_LIVE_ADS] to `true` and paste your live 320x50 banner script / Smartlink URL
 * to serve live web ads inside an isolated WebView container without affecting Compose UI
 * or interrupting active video/audio playback.
 */
object AdConfig {
    const val ENABLE_LIVE_ADS: Boolean = false

    const val BANNER_WIDTH_DP: Int = 320
    const val BANNER_HEIGHT_DP: Int = 50

    /**
     * Paste your Adsterra / direct-network 320x50 HTML/JS snippet here.
     */
    const val BANNER_320X50_SCRIPT: String = """
        <!-- Replace with your live 320x50 Adsterra invoke script -->
        <script type="text/javascript">
            atOptions = {
                'key' : 'REPLACE_WITH_YOUR_320X50_KEY',
                'format' : 'iframe',
                'height' : 50,
                'width' : 320,
                'params' : {}
            };
        </script>
        <script type="text/javascript" src="https://www.highperformanceformat.com/REPLACE_WITH_YOUR_320X50_KEY/invoke.js"></script>
    """

    /**
     * Optional Smartlink URL for user-initiated external promotion links (never auto-triggered during playback).
     */
    const val SMARTLINK_URL: String = "https://example.com/your-smartlink-placeholder"
}
