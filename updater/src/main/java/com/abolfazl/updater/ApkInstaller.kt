package com.abolfazl.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Downloads an APK and hands it to Android's package installer.
 * Android shows its own confirmation screen; the update is installed over the old version
 * as long as the new APK has the same package name and the same signing key.
 */
class ApkInstaller(context: Context, private val userAgent: String = "AppUpdater") {
    private val appContext = context.applicationContext

    /** On Android 8+ the user must allow "install unknown apps" for this app once. */
    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < 26 || appContext.packageManager.canRequestPackageInstalls()

    /** Opens the system page where the user allows installs from this app. */
    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= 26) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${appContext.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        }
    }

    /**
     * Downloads in the background. All callbacks arrive on the main thread.
     * [onHandedToInstaller] means Android's install screen is about to appear.
     */
    fun downloadAndInstall(
        info: UpdateInfo,
        onProgress: (percent: Int) -> Unit,
        onHandedToInstaller: () -> Unit,
        onError: (message: String) -> Unit,
    ) {
        val main = Handler(Looper.getMainLooper())
        Executors.newSingleThreadExecutor().execute {
            try {
                val file = download(info) { percent -> main.post { onProgress(percent) } }
                install(file)
                main.post { onHandedToInstaller() }
            } catch (e: Exception) {
                main.post { onError(e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    private fun download(info: UpdateInfo, onProgress: (Int) -> Unit): File {
        val dir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // remove old downloads
        val file = File(dir, info.apkName)

        val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("User-Agent", userAgent)
        try {
            if (conn.responseCode != 200) error("Download failed (HTTP ${conn.responseCode})")
            val total = if (conn.contentLengthLong > 0) conn.contentLengthLong else info.apkSize
            var done = 0L
            var lastPercent = -1
            conn.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) {
                            val percent = (done * 100 / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        if (file.length() == 0L) error("The downloaded file is empty")
        return file
    }

    private fun install(file: File) {
        val installer = appContext.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            file.inputStream().use { input ->
                session.openWrite("update.apk", 0, file.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(appContext, InstallResultReceiver::class.java)
            // The system fills in extras, so the PendingIntent must be mutable on Android 12+.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val pending = PendingIntent.getBroadcast(appContext, sessionId, intent, flags)
            session.commit(pending.intentSender)
        }
    }
}
