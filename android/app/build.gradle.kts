import java.net.URLEncoder

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// CI sets GITHUB_RUN_NUMBER, so every build gets a higher version and installs over the old one.
val runNo = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
// Release signing key comes from GitHub Secrets (see android/README.md). Same key every time = updates install cleanly.
val signFile = System.getenv("SIGN_STORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
// One app per person (android/people.json): CI sets PERSON_ID / PERSON_NAME. Empty = Shebi's own app.
val personId = System.getenv("PERSON_ID")?.trim()?.takeIf { it.matches(Regex("[a-z0-9]{2,20}")) }
val personName = (System.getenv("PERSON_NAME") ?: "").trim().replace("\"", "").take(20)
val appTitle = if (personId != null) "Talk with $personName" else "Talk with Shebi"
val appUrl = "https://shabeer-pk.github.io/Talk-with-shabee/" +
    (if (personId != null) "?me=" + URLEncoder.encode(personName, "UTF-8") else "")

android {
    namespace = "com.shebi.talk"
    compileSdk = 34

    defaultConfig {
        applicationId = if (personId != null) "com.shebi.talk.$personId" else "com.shebi.talk"   // installs next to Shebi's app
        resValue("string", "app_name", appTitle)
        buildConfigField("String", "APP_URL", "\"$appUrl\"")
        buildConfigField("String", "APP_TITLE", "\"$appTitle\"")
        buildConfigField("String", "TAG_PREFIX", "\"android-" + (personId?.let { "$it-" } ?: "") + "v\"")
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
