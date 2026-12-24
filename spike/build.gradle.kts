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
        minSdk = 31
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-spike"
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
