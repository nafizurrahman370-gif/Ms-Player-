# MS Player

**MS Player** (`v1.0.1`) is a modern, high-performance native Android video and music player built with **Kotlin**, **Jetpack Compose**, **Media3 / ExoPlayer**, and **Room Database**, featuring an iPhone-inspired **Liquid Glass** Material 3 interface and 120Hz smooth rendering.

Developed by **Musfikur07**.

---

## Key Features

### All-Format HD & 4K Video Player
- Plays major local video formats (`MKV`, `MP4`, `M4V`, `MOV`, `AVI`, `FLV`, `3GP`, `WMV`, `TS`, `RMVB`, `WebM`) and network streams (`HLS/M3U8`, `DASH`, `HTTP/HTTPS`).
- Real-time **HW**, **HW+**, and **SW** decoder switching.
- Multi-track audio selector and audio sync offset control.

### Smart Controls & Gestures
- **Gestures:** Left vertical swipe for brightness, right vertical swipe for volume, horizontal swipe for precision seeking with timecode preview, double-tap left/right to skip, and pinch-to-zoom.
- **Playback Tools:** Variable playback speed (`0.25x` – `4.0x`), aspect ratio switcher (`Fit`, `Fill`, `Stretch`, `16:9`, `4:3`, `100%`), child/screen lock, orientation lock, A-B loop repeat, quick screenshot capture, and Night Mode filter.

### Picture-in-Picture & Background Play
- Native Android **Picture-in-Picture (PiP)** plus a draggable, resizable in-app floating video window.
- One-tap **Background Play** powered by Media3 `MediaSessionService` with lock-screen controls, audio focus handling, and headphone-disconnect auto-pause.

### Advanced Subtitle Engine
- Load local `.SRT`, `.ASS`, `.SSA`, and `.VTT` subtitle files.
- Built-in online subtitle search (OpenSubtitles REST lookup).
- Customize font size, text color, background opacity, vertical position, and timing sync delay (`+/- ms`).

### Music Studio & Audio Equalizer
- Automatic device audio indexing organized by **Songs**, **Albums**, **Artists**, **Folders**, and **Playlists**.
- Real-time **5-Band Audio Equalizer** with presets (`Flat`, `Rock`, `Pop`, `Classical`, `Bass Boost`, `Cinema`, `Custom`), **3D Virtualizer**, **Bass Boost**, and **Sleep Timer**.

### Pro Tools & Private Vault
- **Video to Audio Converter:** Native hardware-accelerated audio extractor (`128k` / `192k` / `320k`) saving straight into Music Studio.
- **Private Vault:** PIN, 3x3 Pattern, Password, and Biometric-protected hidden video folder with `.nomedia` isolation and security question recovery.
- **Download Manager:** Resumable HTTP/HTTPS media downloader with pause, resume, and automatic library indexing.
- **Offline P2P File Transfer:** Local Wi-Fi / Hotspot LAN file sharing with instant scannable **QR code** pairing.
- **Smart Library & Cleaner:** Automatic MediaStore discovery, Folder/All-Video toggle, search, sorting, batch actions, and duplicate/large file detection.

---

## Ad Configuration (Non-Play-Store)

Ad banner settings live in `app/src/main/java/com/example/config/AdConfig.kt`:
- Set `ENABLE_LIVE_ADS = true` and replace `BANNER_320X50_SCRIPT` / `SMARTLINK_URL` with your live ad script.
- While `ENABLE_LIVE_ADS = false`, a clean `320x50` Liquid Glass preview placeholder is shown at the top of the **Video**, **Music**, and **Tools** tabs without interrupting playback.

---

## Download APK

Pre-built APKs are automatically compiled and published via GitHub Actions on every push to `main`:

1. Open the repository's **Releases** tab on GitHub.
2. Download **`MS-Player-v1.0.1.apk`** from the latest release.
3. Install on Android 7.0+ (API 24+).

*(You can also download workflow build artifacts from the **Actions -> Build MS Player APK** tab.)*

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material Design 3, Liquid Glass components
- **Media:** AndroidX Media3 (`ExoPlayer`, `HLS`, `DASH`, `MediaSessionService`)
- **Persistence:** Room Database (KSP) & DataStore Preferences
- **Thumbnails & Utilities:** Coil (`coil-video`), AndroidX Biometric, OkHttp, ZXing QR

---

## Building Locally

```bash
# Generate a debug keystore if not present
keytool -genkeypair -v -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"

# Build Debug APK
gradle assembleDebug
```

The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.
