import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// İmza bilgileri git'e girmeyen keystore.properties dosyasından okunur
val imzaDosyasi = rootProject.file("keystore.properties")
val imza = Properties().apply {
    if (imzaDosyasi.exists()) imzaDosyasi.inputStream().use { load(it) }
}

android {
    namespace = "tr.com.techsai.mp3donusturucu"
    compileSdk = 35

    defaultConfig {
        applicationId = "tr.com.techsai.mp3donusturucu"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (imzaDosyasi.exists()) {
            create("yayin") {
                storeFile = rootProject.file(imza.getProperty("storeFile"))
                storePassword = imza.getProperty("storePassword")
                keyAlias = imza.getProperty("keyAlias")
                keyPassword = imza.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Kütüphane yansıma (Jackson) kullandığı için küçültme kapalı
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("yayin")
        }
    }

    // Telefon işlemcisine göre ayrı APK'lar (hepsi bir arada olunca 200 MB'ı geçiyor).
    // x86_64 yalnızca bilgisayardaki emülatörde denemek için.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }

    // Python / ffmpeg ikili dosyaları diske açılmalı, yoksa çalıştırılamaz
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
}
