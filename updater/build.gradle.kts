plugins {
    id("com.android.library")
}

android {
    namespace = "com.abolfazl.updater"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 23
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // FileProvider (to hand the downloaded APK to Android's installer) and NotificationCompat.
    implementation("androidx.core:core-ktx:1.19.1")
}
