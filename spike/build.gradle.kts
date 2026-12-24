// Task 012 GeckoView spike: modul eksperimen terpisah (branch
// experiment/geckoview-spike). Aplikasi utama :app tidak diubah.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.multimuse.geckospike"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.multimuse.geckospike"
        // Task 012C-fix: Redmi pemilik gagal parse APK minSdk 31.
        // GeckoView 140 AAR minSdk 21 dan SpikeActivity hanya API
        // dasar, jadi spike diturunkan ke 26 (Android 8+) agar
        // terpasang di Redmi Note 9 Pro Android 10/11/12. Modul
        // utama :app tetap minSdk 31, tidak diubah.
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.1.2-spike"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    // Satu APK per ABI lewat flavor (varian GeckoView per ABI
    // bentrok capability bila digabung): arm64 untuk Redmi Note 9
    // Pro, x86_64 untuk emulator.
    flavorDimensions += "abi"
    productFlavors {
        create("arm64") {
            dimension = "abi"
            ndk { abiFilters += "arm64-v8a" }
        }
        create("x86_64") {
            dimension = "abi"
            ndk { abiFilters += "x86_64" }
        }
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // Kompres native lib di APK (libxul ~143MB mentah);
        // tanpa ini APK debug ~186MB.
        jniLibs { useLegacyPackaging = true }
    }
}

dependencies {
    // GeckoView 140 (rilis stabil Mozilla, maven.mozilla.org).
    "arm64Implementation"("org.mozilla.geckoview:geckoview-arm64-v8a:140.0.20250707120347")
    "x86_64Implementation"("org.mozilla.geckoview:geckoview-x86_64:140.0.20250707120347")
}
