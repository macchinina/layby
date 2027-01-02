plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

// Room keeps each database version's schema in app/schemas (in the repository), for migrations and their tests.
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

android {
    namespace = "app.layby"
    compileSdk = 35

    testOptions { unitTests.isReturnDefaultValues = true }

    defaultConfig {
        applicationId = "app.layby"
        minSdk = 26
        targetSdk = 35
        versionCode = 164
        versionName = "6.2.0"
    }

    // Release signing: the key is never stored in the repository. GitHub Actions passes it in from
    // repository secrets (see docs/RELEASING.md). Without it, release builds fall back to the debug key.
    val keystore = System.getenv("LAYBY_KEYSTORE")
    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("LAYBY_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("LAYBY_KEY_ALIAS")
            keyPassword = System.getenv("LAYBY_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystore != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.car.app:app:1.4.0")
    implementation("androidx.car.app:app-projected:1.4.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.webkit:webkit:1.12.1")
    // WireGuard inside Layby (built from wg/ by CI with gomobile; see .github/workflows/build.yml)
    implementation(files("libs/laybywg.aar"))
    // Live TV: player (HLS + DASH + MPEG-TS) and background checks of the sources
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-extractor:1.4.1") // IcyInfo: the song a radio station announces
    implementation("androidx.media3:media3-exoplayer-dash:1.4.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    // 5.0: podcasts, your music and play positions (a small database on the phone; nothing is sent anywhere)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    // Subtitles on screen, and Chromecast
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
    // 6.2: reads the car's pairing QR code through Google Play services; no camera permission for Layby.
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    // LSPosed / Vector module API: provided by the framework on rooted phones, so compile-only.
    compileOnly("de.robv.android.xposed:api:82")
    // "Fix with Shizuku": Layby reinstalls itself as Google Play through Shizuku (Apache 2.0)
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    // Unit tests on pure logic only (no screen, network or disk): run by CI on every build.
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("com.willowtreeapps.assertk:assertk:0.28.1")
    testImplementation("net.sf.kxml:kxml2:2.3.0") // a real XML parser for the podcast feed tests
    testImplementation("org.json:json:20231013") // the real org.json for the backup tests (Android's is a stub there)
}

tasks.withType<Test>().configureEach { useJUnitPlatform(); testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }

// Convenience: running the unit-test task in Android Studio also produces the installable APK
// (app/build/outputs/apk/debug/app-debug.apk).
tasks.matching { it.name == "testDebugUnitTest" }.configureEach { dependsOn("assembleDebug") }
