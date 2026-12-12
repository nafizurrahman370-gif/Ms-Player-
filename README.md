# MS Player 2.0.2

**MS Player** (`v2.0.2`, `versionCode = 5`, package `com.aistudio.msplayer.vqxkrm`) is a fast, native Android HD/4K video and hi-res music player built with **Kotlin**, **Jetpack Compose**, **Media3 / ExoPlayer**, **Room Database**, and **DataStore**, developed by **Musfikur07**.

---

## Core Capabilities

- **5-Tab Experience:** Home Dashboard (Continue Watching, Recently Played, Favorites, Local Recommendations, Global Search), Videos (MediaStore discovery, Grid/List, Folder browser, Excluded folders, Soft-delete recovery), Music (Songs, Albums, Artists, Folders, Playlists, Queue, Shuffle/Repeat, Hardware Equalizer), Files & Pro Tools (Authenticated Local Wi-Fi File Share, Video-to-Audio Converter, MP4 Optimizer, HLS/DASH/HTTP Network Streamer, Download Manager), and Me (Settings).
- **Material 3 Studio UI & Customization:** Lag-free solid Material 3 surfaces for Android 10–16, Light / Dark / System theme modes, 5 accent palettes, 6 App Font styles (`Poppins`, `Inter`, `Montserrat`, `Nunito`, `Outfit Classic`, `Device System`), and sensor Auto-Rotate.
- **Security & Privacy:** Hardware-backed **AES-256-GCM Private Vault** (Android Keystore), salted **PBKDF2-HMAC-SHA256** Vault/App Lock credentials with BiometricPrompt support, and authenticated local Wi-Fi transfer sessions.

---

## Monetization, Consent & Privacy Configuration (v2.0.2)

### 1. Centralized AdMob Configuration (`com.example.monetization.AdMobConfig`)

Debug and Release builds are strictly separated in `app/build.gradle.kts` and `AndroidManifest.xml` (`${admobAppId}`):

| Variable | Debug Build (`TEST_MODE = true`) | Release Build (`TEST_MODE = false`) |
| --- | --- | --- |
| `ADMOB_APP_ID` | Official Google Demo App ID (`ca-app-pub-3940256099942544~3347511713`) | Supplied via `ADMOB_APP_ID` env/Gradle property (never invented) |
| `ADMOB_BANNER_ID` | Official Google Adaptive Banner Demo ID (`ca-app-pub-3940256099942544/9214589741`) | Supplied via `ADMOB_BANNER_ID` env/Gradle property |
| `ADMOB_INTERSTITIAL_ID` | Official Google Demo ID (controller disabled by default) | Supplied via `ADMOB_INTERSTITIAL_ID` (disabled by default) |
| `ADMOB_REWARDED_ID` | Official Google Demo ID (controller disabled by default) | Supplied via `ADMOB_REWARDED_ID` (disabled by default) |
| `ADMOB_APP_OPEN_ID` | Official Google Demo ID (controller disabled by default) | Supplied via `ADMOB_APP_OPEN_ID` (disabled by default) |
| `ADS_ENABLED` | `true` | Automatically `false` until real production IDs are supplied |

> **Important:** Release builds never invent production IDs and never serve Google test ad units. If production IDs are omitted during a release build, `ADMOB_ADS_ENABLED` automatically becomes `false` and the Mobile Ads SDK is not initialized.

#### Providing Your Production AdMob IDs

**Option A — GitHub Actions (Recommended):**
Add the following repository secrets in **GitHub → Settings → Secrets and variables → Actions**:
- `ADMOB_APP_ID` (format: `ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY`)
- `ADMOB_BANNER_ID` (format: `ca-app-pub-XXXXXXXXXXXXXXXX/YYYYYYYYYY`)
- Optional (only if you later review & enable those formats in `AdMobConfig.kt`): `ADMOB_INTERSTITIAL_ID`, `ADMOB_REWARDED_ID`, `ADMOB_APP_OPEN_ID`

**Option B — Local Release Build:**
```bash
ADMOB_APP_ID="ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY" \
ADMOB_BANNER_ID="ca-app-pub-XXXXXXXXXXXXXXXX/YYYYYYYYYY" \
KEYSTORE_PATH=./my-upload-key.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
gradle assembleRelease bundleRelease
```

### 2. Adaptive Banners & Playback Safety
- `AdBanner` uses **Anchored Adaptive Banner** sizing (`AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize`) strictly inside browsing tabs (`Home`, `Videos`, `Music`, `Files`).
- Banners automatically hide during full-screen video playback, floating video playback, and active audio/background playback, and never overlap navigation or player controls.
- Single-flight loading prevents duplicate requests, lifecycle hooks pause/resume/destroy the `AdView`, and failed ad requests collapse gracefully to `0dp` in release builds.

### 3. Google UMP Privacy & Consent (`ConsentManager`)
- Runs `UserMessagingPlatform.requestConsentInfoUpdate` and `loadAndShowConsentFormIfRequired` on each launch without duplicate concurrent requests.
- Enforces `canRequestAds()` before initializing `MobileAds` or issuing any ad request.
- Automatically attaches `npa = "1"` (Non-Personalized Ads) whenever consent does not explicitly allow personalized ads.
- Exposes **Enable Advertisements**, live **Consent Status**, **Privacy Options** (UMP privacy options form), and **Advertising Information** inside **Me → Privacy & Security**.

### 4. Optional Ad Formats (Disabled by Default)
Reusable controllers are included in `com.example.monetization.OptionalAdControllers.kt`:
- `InterstitialAdController` (3-minute cooldown + active playback guard)
- `RewardedAdController` (explicit opt-in `RewardedBenefit` disclosure)
- `AppOpenAdController` (4-hour freshness check + active playback guard)

All three flags (`INTERSTITIAL_ADS_ENABLED`, `REWARDED_ADS_ENABLED`, `APP_OPEN_ADS_ENABLED`) remain `false` by default in `AdMobConfig.kt` until production units are configured and placements reviewed.

### 5. Optional AdMob Mediation Setup (`AdMediationRegistry`)
MS Player operates 100% independently with **Google AdMob Direct** and adds zero third-party ad SDK bloat. To add an official mediation partner later:
1. Configure the partner network and mediation group in your **Google AdMob Console** (linked to your production Ad Unit IDs).
2. Add the official Google mediation adapter dependency in `app/build.gradle.kts` (examples):
   - AppLovin: `implementation("com.google.ads.mediation:applovin:<official-version>")`
   - Unity Ads: `implementation("com.google.ads.mediation:unity:<official-version>")`
   - Meta Audience Network: `implementation("com.google.ads.mediation:facebook:<official-version>")`
   - InMobi: `implementation("com.google.ads.mediation:inmobi:<official-version>")`
   - Liftoff / Vungle: `implementation("com.google.ads.mediation:vungle:<official-version>")`
3. Update `AndroidManifest.xml` / ProGuard rules per that partner's official Google AdMob Mediation documentation and verify partner consent strings in your UMP European/US regulations message.
4. `AdMediationRegistry` automatically detects official installed adapters on `MobileAds.initialize` and reports their active status in **Settings → Privacy → Ad Information**.

### 6. Premium Entitlement Architecture (`PremiumEntitlementProvider`)
- `PremiumEntitlementProvider` defines a store-agnostic entitlement interface (`AD_FREE_BROWSING`, `AD_FREE_PLAYBACK`, `PRIORITY_SUPPORT`).
- `StandardFreeEntitlementProvider` is active by default — it never fakes purchase verification, never unlocks premium with an insecure local boolean, and avoids adding store-incompatible billing SDKs (keeping the build compatible with both PhonePe Indus Appstore and Google Play).

---

## Release Signing & GitHub Actions

Add these repository secrets in **GitHub → Settings → Secrets and variables → Actions** to sign every automated release with your permanent `.jks` keystore (`alias: upload`):
- `KEYSTORE_BASE64` — Base64-encoded `my-upload-key.jks`
- `STORE_PASSWORD` — Keystore password
- `KEY_PASSWORD` — Key password for alias `upload`

### Local Build & Test Commands

```bash
# Debug APK (uses official Google AdMob Demo IDs)
gradle assembleDebug

# Release APK & AAB (requires .jks keystore env vars; add ADMOB_* env vars when ready for live ads)
KEYSTORE_PATH=./my-upload-key.jks STORE_PASSWORD=your_store_pass KEY_PASSWORD=your_key_pass gradle assembleRelease bundleRelease

# Pure JVM unit tests
gradle :app:testDebugUnitTest --tests "com.example.MSPlayer2UnitTest" --tests "com.example.ExampleUnitTest"
```
