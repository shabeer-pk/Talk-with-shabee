plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// CI sets GITHUB_RUN_NUMBER, so every build gets a higher version and installs over the old one.
val runNo = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
// Release signing key comes from GitHub Secrets (see android/README.md). Same key every time = updates install cleanly.
val signFile = System.getenv("SIGN_STORE_FILE")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "com.shebi.talk"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.shebi.talk"
        minSdk = 26
        targetSdk = 34
        versionCode = 100 + runNo
        versionName = "1.12.$runNo"
    }
    signingConfigs {
        if (signFile != null) create("shebi") {
            storeFile = signFile
            storePassword = System.getenv("SIGN_STORE_PASS")
            keyAlias = System.getenv("SIGN_KEY_ALIAS") ?: "shebi"
            keyPassword = System.getenv("SIGN_KEY_PASS") ?: System.getenv("SIGN_STORE_PASS")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (signFile != null) signingConfigs.getByName("shebi") else signingConfigs.getByName("debug")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
