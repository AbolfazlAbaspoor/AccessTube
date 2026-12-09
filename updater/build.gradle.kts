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
// No dependencies on purpose: this module only uses the Android SDK, so any app can drop it in.
