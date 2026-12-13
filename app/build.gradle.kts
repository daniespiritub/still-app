import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing comes from signing.properties (never committed) or from
// environment variables in CI. Without them the release APK is left unsigned.
val signing = Properties().apply {
    val f = rootProject.file("signing.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val UPDATE_REPO = "daniespiritub/still-app"

fun secret(key: String, env: String): String? = signing.getProperty(key) ?: System.getenv(env)

android {
    namespace = "io.github.stillapp.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.stillapp.android"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.4.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Updates come from the public releases repository (APKs only, no source).
        buildConfigField("String", "UPDATE_API", "\"https://api.github.com/repos/$UPDATE_REPO/releases/latest\"")
        buildConfigField("String", "UPDATE_DOWNLOADS", "\"https://github.com/$UPDATE_REPO/releases/download/\"")
    }

    signingConfigs {
        create("release") {
            val store = secret("storeFile", "STILL_KEYSTORE_FILE")
            if (store != null) {
                storeFile = file(store)
                storePassword = secret("storePassword", "STILL_KEYSTORE_PASSWORD")
                keyAlias = secret("keyAlias", "STILL_KEY_ALIAS")
                keyPassword = secret("keyPassword", "STILL_KEY_PASSWORD")
            }
            // v3 as well as v2: lets the signing key be rotated later if it ever has to be.
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (secret("storeFile", "STILL_KEYSTORE_FILE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            // Debug builds test updates against a local server (adb reverse tcp:8765).
            buildConfigField("String", "UPDATE_API", "\"http://127.0.0.1:8765/releases/latest\"")
            buildConfigField("String", "UPDATE_DOWNLOADS", "\"http://127.0.0.1:8765/download/\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(bom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    // Talks to Android's own wireless debugging (adbd) from inside the app,
    // so skipping works without installing Shizuku. Dual licence: Apache-2.0 chosen.
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.87")
    // Lets the library reach the platform TLS exporter it needs for pairing.
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
    testImplementation("junit:junit:4.13.2")
}
