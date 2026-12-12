import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.msplayer.vqxkrm"
    minSdk = 24
    targetSdk = 36
    versionCode = 5
    versionName = "2.0.2"

    manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  fun readAdMobConfig(name: String): String {
    val raw = providers.gradleProperty(name)
      .orElse(providers.environmentVariable(name))
      .orNull
      .orEmpty()
    return raw
      .replace(Regex("\\s+"), "")
      .replace("\"", "")
      .replace("\\", "")
  }

  val admobAppIdPattern = Regex("^ca-app-pub-\\d{16}~\\d{10}$")
  val admobUnitIdPattern = Regex("^ca-app-pub-\\d{16}/\\d{10}$")
  val demoAdMobAppId = "ca-app-pub-3940256099942544~3347511713"

  val prodAdMobAppId = readAdMobConfig("ADMOB_APP_ID")
    .takeIf { admobAppIdPattern.matches(it) && !it.startsWith("ca-app-pub-3940256099942544") }
    .orEmpty()
  val prodAdMobBannerId = readAdMobConfig("ADMOB_BANNER_ID")
    .takeIf { admobUnitIdPattern.matches(it) && !it.startsWith("ca-app-pub-3940256099942544") }
    .orEmpty()
  val prodAdMobInterstitialId = readAdMobConfig("ADMOB_INTERSTITIAL_ID")
    .takeIf { admobUnitIdPattern.matches(it) && !it.startsWith("ca-app-pub-3940256099942544") }
    .orEmpty()
  val prodAdMobRewardedId = readAdMobConfig("ADMOB_REWARDED_ID")
    .takeIf { admobUnitIdPattern.matches(it) && !it.startsWith("ca-app-pub-3940256099942544") }
    .orEmpty()
  val prodAdMobAppOpenId = readAdMobConfig("ADMOB_APP_OPEN_ID")
    .takeIf { admobUnitIdPattern.matches(it) && !it.startsWith("ca-app-pub-3940256099942544") }
    .orEmpty()
  val hasValidProdAdMobConfig =
    prodAdMobAppId.isNotBlank() &&
      (
        prodAdMobBannerId.isNotBlank() ||
          prodAdMobInterstitialId.isNotBlank() ||
          prodAdMobRewardedId.isNotBlank() ||
          prodAdMobAppOpenId.isNotBlank()
      )

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Release uses validated production AdMob IDs supplied via environment / Gradle properties.
      // When omitted or invalid, ADMOB_ADS_ENABLED stays false so MobileAds never initializes or requests ads.
      manifestPlaceholders["admobAppId"] = prodAdMobAppId.ifBlank { demoAdMobAppId }
      buildConfigField("boolean", "ADMOB_TEST_MODE", "false")
      buildConfigField("boolean", "ADMOB_ADS_ENABLED", hasValidProdAdMobConfig.toString())
      buildConfigField("String", "ADMOB_APP_ID", "\"$prodAdMobAppId\"")
      buildConfigField("String", "ADMOB_BANNER_ID", "\"$prodAdMobBannerId\"")
      buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$prodAdMobInterstitialId\"")
      buildConfigField("String", "ADMOB_REWARDED_ID", "\"$prodAdMobRewardedId\"")
      buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"$prodAdMobAppOpenId\"")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Development uses official Google AdMob Demo IDs exclusively.
      manifestPlaceholders["admobAppId"] = demoAdMobAppId
      buildConfigField("boolean", "ADMOB_TEST_MODE", "true")
      buildConfigField("boolean", "ADMOB_ADS_ENABLED", "true")
      buildConfigField("String", "ADMOB_APP_ID", "\"$demoAdMobAppId\"")
      buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-3940256099942544/9214589741\"")
      buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
      buildConfigField("String", "ADMOB_REWARDED_ID", "\"ca-app-pub-3940256099942544/5224354917\"")
      buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"ca-app-pub-3940256099942544/9257395921\"")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  sourceSets {
    getByName("main") {
      kotlin.directories.addAll(listOf("src/main/java", "../shared/src/commonMain/kotlin"))
    }
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  ignoreList.add("ADMOB_.*")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.biometric)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.documentfile)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.media3.common)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.exoplayer.dash)
  implementation(libs.androidx.media3.exoplayer.hls)
  implementation(libs.androidx.media3.session)
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.coil.video)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.play.services.ads)
  implementation(libs.user.messaging.platform)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  implementation(libs.zxing.core)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
