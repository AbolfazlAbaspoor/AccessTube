import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// ---- Versioning -----------------------------------------------------------
// versionCode = minutes since 2026-01-01 UTC. It always grows, no matter which
// machine builds, so a newer build can always be installed over an older one.
val versionCodeValue: Int = ((System.currentTimeMillis() / 1000L - 1767225600L) / 60L).toInt()
val versionNameValue: String = providers.gradleProperty("appVersionName").getOrElse("0.1.0")

// ---- Signing --------------------------------------------------------------
// The SAME key must sign every release, otherwise Android refuses the update
// ("App not installed"). Values come from GitHub Secrets (env) or a local
// keystore.properties file that is never committed.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(env: String, key: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(key)

val keystorePath: String? = signingValue("KEYSTORE_FILE", "storeFile")

android {
    namespace = "com.abolfazl.accesstube"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.abolfazl.accesstube"
        minSdk = 24
        targetSdk = 36
        versionCode = versionCodeValue
        versionName = versionNameValue
    }

    signingConfigs {
        create("release") {
            if (keystorePath != null) {
                storeFile = rootProject.file(keystorePath)
                storePassword = signingValue("KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signingValue("KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("KEY_PASSWORD", "keyPassword")
            }
            enableV1Signing = true // needed for Android 6 (API 23)
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // Required by NewPipe Extractor on Android versions below 13.
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            // Same precaution as NewPipe, which uses the same Extractor: stray files of jsoup
            excludes += setOf("META-INF/README.md", "META-INF/CHANGES", "META-INF/COPYRIGHT")
        }
    }
}

gradle.taskGraph.whenReady {
    if (hasTask(":app:assembleRelease") && keystorePath == null) {
        throw GradleException(
            "Release signing key not found. Set the KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS and " +
                "KEY_PASSWORD environment variables (GitHub Secrets) or create keystore.properties."
        )
    }
}

dependencies {
    implementation(project(":updater"))
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")

    // YouTube data (search, stream URLs)
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")

    // Playback
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
}
