plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ritvic.focuslock"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ritvic.focuslock"
        minSdk = 26          // Android 8.0+
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    // A fixed signing key is committed so every build can install over the previous one.
    // It's a personal-use app; don't reuse this key for anything you publish.
    signingConfigs {
        create("release") {
            storeFile = file("focuslock.jks")
            storeType = "pkcs12"
            storePassword = "focuslock"
            keyAlias = "focuslock"
            keyPassword = "focuslock"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}
