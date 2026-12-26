package com.abolfazl.updater

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Finds new versions on GitHub Releases, downloads them with Android's download manager
 * (so the download goes on in the background and survives a restart) and hands the file to the installer.
 * Reusable: give it the owner and repository of any public GitHub project.
 */
class UpdateManager(context: Context, private val config: UpdateConfig) {
    private val app = context.applicationContext
    private val store = UpdateStore(app)
    private val main = Handler(Looper.getMainLooper())

    val currentVersion: String get() = installedVersion(app)
    val lastCheckMillis: Long get() = store.lastCheck

    /** Counts app starts; the app can use it to ask for permission on the second start. */
    fun bumpLaunchCount(): Int {
        val n = store.launches + 1
        store.launches = n
        return n
    }

    fun isCheckDue(intervalMs: Long): Boolean = System.currentTimeMillis() - store.lastCheck >= intervalMs

    // ---- Checking -------------------------------------------------------------------------

    /** Looks for a newer version. The result arrives on the main thread. */
    fun checkAsync(onResult: (CheckResult) -> Unit) {
        val current = currentVersion
        executor.execute {
            val result = fetch(current)
            main.post {
                if (result !is CheckResult.Failed) store.lastCheck = System.currentTimeMillis()
                when (result) {
                    is CheckResult.Available -> store.waiting = result.info
                    is CheckResult.UpToDate -> store.waiting = null
                    is CheckResult.Failed -> Unit
                }
                onResult(result)
            }
        }
    }

    private fun fetch(current: String): CheckResult {
        return try {
            val url = URL("https://api.github.com/repos/${config.owner}/${config.repo}/releases?per_page=20")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", config.userAgent)
            try {
                when (val code = conn.responseCode) {
                    200 -> ReleaseParser.parse(conn.inputStream.bufferedReader().use { it.readText() }, current, config.assetPrefix)
                    403, 429 -> CheckResult.Failed("GitHub asked the app to wait (HTTP $code). Try again later.")
                    404 -> CheckResult.Failed("The repository or its releases were not found (HTTP 404).")
                    else -> CheckResult.Failed("GitHub answered with HTTP $code")
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            CheckResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    /** The newer version found by the last check (it works offline), or null. */
    fun waiting(): UpdateInfo? = store.waiting?.takeIf { Version.isNewer(it.version, currentVersion) }

    fun skip(version: String) { store.skipVersion = version }

    fun isSkipped(version: String): Boolean = store.skipVersion == version

    // ---- Downloading ----------------------------------------------------------------------

    /** Starts the download in Android's download manager. Returns false if it could not be started. */
    fun startDownload(info: UpdateInfo, wifiOnly: Boolean): Boolean {
        val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
        return try {
            val dm = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            if (store.downloadId >= 0) runCatching { dm.remove(store.downloadId) }
            File(dir, info.apkName).delete()
            val label = app.applicationInfo.loadLabel(app.packageManager).toString()
            val request = DownloadManager.Request(Uri.parse(info.apkUrl))
                .setTitle("$label ${info.version}")
                .setDescription(app.getString(R.string.updater_downloading_desc))
                .setMimeType(APK_MIME)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(!wifiOnly)
                .setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, info.apkName)
            store.beginDownload(dm.enqueue(request), info)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Where the download stands now. Call it every second or so while the page is open. */
    fun progress(): DownloadProgress {
        val pending = store.pendingVersion
        if (pending != null) {
            val dm = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val cursor = dm.query(DownloadManager.Query().setFilterById(store.downloadId))
            cursor.use {
                if (it == null || !it.moveToFirst()) {
                    // The download was removed (for example from the notification).
                    store.clearPending()
                    return DownloadProgress(DownloadStatus.NONE)
                }
                val status = when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                    DownloadManager.STATUS_PENDING -> DownloadStatus.WAITING
                    DownloadManager.STATUS_RUNNING -> DownloadStatus.RUNNING
                    DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
                    DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.VERIFYING
                    else -> DownloadStatus.FAILED
                }
                val done = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                if (status == DownloadStatus.FAILED) {
                    store.failedVersion = pending
                    store.clearPending()
                }
                return DownloadProgress(status, pending, done, total)
            }
        }
        readyFile()?.let { return DownloadProgress(DownloadStatus.READY, store.readyVersion, verified = store.readyVerified) }
        store.corruptVersion?.let { return DownloadProgress(DownloadStatus.CORRUPT, it) }
        store.failedVersion?.let { return DownloadProgress(DownloadStatus.FAILED, it) }
        return DownloadProgress(DownloadStatus.NONE)
    }

    /** The downloaded and checked file of a version newer than the installed one, or null. */
    fun readyFile(): File? {
        val version = store.readyVersion ?: return null
        val name = store.readyFile ?: return null
        val file = File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name)
        return if (file.exists() && Version.isNewer(version, currentVersion)) file else null
    }

    fun cancelDownload() {
        if (store.downloadId >= 0) {
            runCatching { (app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(store.downloadId) }
        }
        store.clearPending()
    }

    // ---- Installing -----------------------------------------------------------------------

    /** The user must allow "install unknown apps" for this app once (Android 8 and later). */
    fun needsInstallPermission(): Boolean =
        Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(): Intent? =
        if (Build.VERSION.SDK_INT >= 26) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            null
        }

    /** An intent that opens Android's installer for the downloaded file; null if nothing is ready. */
    fun installIntent(): Intent? = readyFile()?.let { buildInstallIntent(app, it) }

    companion object {
        private const val APK_MIME = "application/vnd.android.package-archive"
        private const val CHANNEL = "updater_updates"
        private val executor = Executors.newSingleThreadExecutor()

        fun installedVersion(context: Context): String = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
        } catch (e: Exception) {
            "0"
        }

        private fun buildInstallIntent(context: Context, file: File): Intent {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updater.files", file)
            return Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, APK_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        /** Called by [UpdateReceiver] (on a background thread) when the download manager finishes. */
        internal fun onDownloadComplete(context: Context, id: Long) {
            val store = UpdateStore(context)
            if (id < 0 || id != store.downloadId) return
            val version = store.pendingVersion ?: return
            val name = store.pendingFile ?: return
            val expectedSha = store.pendingSha

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val succeeded = dm.query(DownloadManager.Query().setFilterById(id)).use {
                it != null && it.moveToFirst() &&
                    it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
            }
            val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name)

            when {
                !succeeded || !file.exists() -> store.failedVersion = version
                expectedSha != null && sha256(file) != expectedSha -> {
                    file.delete()
                    store.corruptVersion = version
                }
                else -> {
                    store.readyVersion = version
                    store.readyFile = name
                    store.readyVerified = expectedSha != null
                    store.failedVersion = null
                    store.corruptVersion = null
                    notifyReady(context, file, version)
                }
            }
            store.clearPending()
        }

        private fun notifyReady(context: Context, file: File, version: String) {
            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= 26) {
                    nm.createNotificationChannel(
                        NotificationChannel(CHANNEL, context.getString(R.string.updater_channel), NotificationManager.IMPORTANCE_DEFAULT)
                    )
                }
                val label = context.applicationInfo.loadLabel(context.packageManager).toString()
                val tap = PendingIntent.getActivity(
                    context, 0, buildInstallIntent(context, file),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val notification = NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(context.getString(R.string.updater_ready_title, label, version))
                    .setContentText(context.getString(R.string.updater_ready_text))
                    .setContentIntent(tap)
                    .setAutoCancel(true)
                    .build()
                nm.notify(NOTIFICATION_ID, notification)
            } catch (_: Exception) {
                // No notification permission: the update page still shows the install button.
            }
        }

        private const val NOTIFICATION_ID = 4711
    }
}
