plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "de.hendrik.brainrotblock"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.hendrik.brainrotblock"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "0.3"
    }

    // Optional fester Schlüssel aus GitHub-Secrets (KEYSTORE_PASSWORD), damit Updates
    // über die alte Version installiert werden können. Ohne Secret: normaler Debug-Schlüssel.
    val ks = file("brainrot.keystore")
    val ksPass = System.getenv("KEYSTORE_PASSWORD")
    signingConfigs {
        if (ks.exists() && ksPass != null) {
            create("brainrot") {
                storeFile = ks
                storePassword = ksPass
                keyAlias = "brainrot"
                keyPassword = ksPass
            }
        }
    }

    buildTypes {
        val cfg = signingConfigs.findByName("brainrot") ?: signingConfigs.getByName("debug")
        getByName("debug") { signingConfig = cfg }
        release {
            isMinifyEnabled = false
            signingConfig = cfg
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    androidResources {
        // Blockliste unkomprimiert lassen -> schnelleres Laden
        noCompress += "bin"
    }
}
