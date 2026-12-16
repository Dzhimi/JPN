// Internal test build for JPN 1.5.1
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jpn.app"

    buildFeatures {
        buildConfig = true
    }
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jpn.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 19
        versionName = "1.5.1"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    // The TURN Go core is an executable packaged in jniLibs. Force extraction
    // so ProcessBuilder can launch it from ApplicationInfo.nativeLibraryDir.
    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += "**/libvkturn.so"
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("JPN_KEYSTORE_PATH")
            storeFile = keystorePath?.let { file(it) }
            storePassword = System.getenv("JPN_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("JPN_KEY_ALIAS")
            keyPassword = System.getenv("JPN_KEY_PASSWORD")
        }
    }

    buildTypes {
        getByName("release") {
            // A release APK can be built unsigned for internal testing.
            // When a keystore is supplied, use it for the official signed build.
            signingConfig = if (System.getenv("JPN_KEYSTORE_PATH").isNullOrBlank()) {
                null
            } else {
                signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
        }
    }

}

dependencies {
    implementation(files("libs/libXray.aar"))
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.webkit:webkit:1.12.1")
}
