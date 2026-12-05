# MS Player 2.0

**MS Player** (`v2.0.0`) is a modern, high-performance native Android video and music player built with **Kotlin**, **Jetpack Compose**, **Media3 / ExoPlayer**, and **Room Database**, featuring a **Liquid Glass** Material 3 interface, 5 customizable accent palettes, and hardware-backed **AES-256-GCM Private Vault** encryption.

Developed by **Musfikur07**.

---

## Key Features

### 5-Tab Experience & Home Dashboard
- **Home:** Continue Watching, Recently Played, Recently Added, Most Played, Favorites, local-history recommendations, Recently Played Music, instant global search, and pull-to-refresh.
- **Videos:** Automatic MediaStore discovery, Grid/List toggle, Folder browser, Excluded Folders filtering, multi-select actions, Video Info sheet, Add to Playlist, and soft-delete to Recently Deleted.
- **Music:** Songs, Recent, Most Played, Favorites, Albums, Artists, Folders, and Playlists with gapless ExoPlayer Queue management, Shuffle, Repeat (`Off` / `All` / `One`), honest hardware Equalizer support, and custom saved EQ presets.
- **Files & Pro Tools:** Recently Deleted recovery bin, Authenticated multi-file Local Wi-Fi File Share (with per-session token, QR code, Receive mode, and Transfer History), cancellable Video-to-Audio Converter (`AAC .m4a` & `MP3`), MP4 Container Optimizer, Network Stream Player (`HLS/M3U8`, `DASH`, `HTTP/HTTPS`), Download Manager, and Android Cast shortcut.
- **Me (Settings):** Organized across Playback, Appearance, Audio, Subtitles, Privacy & Security, Storage & Library, and About & Developer.

### Security & Privacy Safeguards
- **AES-256-GCM Private Vault:** Photos and videos hidden in Private Vault are encrypted on-device with keys stored in Android Keystore, isolated with `.nomedia`, and temporary playback files are wiped when leaving the Vault.
- **Salted PBKDF2-HMAC-SHA256 Credentials:** Vault & App Lock PINs/Passwords are stored using salted PBKDF2 hashes with backward compatibility for v1.0.1 users, plus BiometricPrompt support.
- **Authenticated Wi-Fi Share:** Every local Wi-Fi Share session requires a randomly generated per-session secret token.

### Compliant Monetization
- Uses official **Google AdMob** test App ID & Banner Unit ID (`app/src/main/java/com/example/config/AdConfig.kt`), respects user consent in **Settings -> Privacy**, and never shows ads during video or audio playback.

---

## Download APK

Pre-built APKs are automatically compiled and published via GitHub Actions on every push to `main`:

1. Open the repository's **Releases** tab on GitHub.
2. Download **`MS-Player-v2.0.0.apk`** from the latest release.
3. Install on Android 7.0+ (API 24+).

---

## Building & Testing Locally

```bash
# Build Debug APK
gradle assembleDebug

# Run JVM & Robolectric unit tests
gradle :app:testDebugUnitTest
```
