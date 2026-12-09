plugins {
    id("com.android.application") version "9.1.1" apply false
    id("com.android.library") version "9.1.1" apply false
    // AGP 9 has built-in Kotlin (runtime KGP 2.2.10), so the compose plugin version is matched to it.
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
