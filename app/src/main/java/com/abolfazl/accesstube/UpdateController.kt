package com.abolfazl.accesstube

import android.content.ActivityNotFoundException
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.abolfazl.accesstube.settings.AppSettings
import com.abolfazl.updater.CheckResult
import com.abolfazl.updater.DownloadStatus
import com.abolfazl.updater.UpdateConfig
import com.abolfazl.updater.UpdateInfo
import com.abolfazl.updater.UpdateManager

/** What the update flow wants to tell the person right now. */
sealed interface UpdateDialog {
    data object AskAuto : UpdateDialog
    data class Offer(val info: UpdateInfo) : UpdateDialog
    data object ReadyToInstall : UpdateDialog
    data object NeedInstallPermission : UpdateDialog
    data class Message(val textRes: Int) : UpdateDialog
    data class Failure(val detail: String) : UpdateDialog
}

/** Connects the reusable :updater module to this app's screens. */
class UpdateController(private val context: Context) {

    val manager = UpdateManager(
        context,
        UpdateConfig(Config.GITHUB_OWNER, Config.GITHUB_REPO, Config.UPDATE_ASSET_PREFIX, "AccessTube-Updater"),
    )

    val isConfigured: Boolean
        get() = Config.GITHUB_OWNER.isNotBlank() && Config.GITHUB_REPO.isNotBlank()

    var checking by mutableStateOf(false); private set
    var waiting by mutableStateOf(manager.waiting()); private set
    var progress by mutableStateOf(manager.progress()); private set
    var lastCheck by mutableLongStateOf(manager.lastCheckMillis); private set
    var checkError by mutableStateOf<String?>(null); private set
    var dialog by mutableStateOf<UpdateDialog?>(null)

    /** Set by the screen: asks for the notification permission on Android 13 and later. */
    var requestNotifications: (() -> Unit)? = null

    // ---- Watching the download ----------------------------------------------------------
    private val handler = Handler(Looper.getMainLooper())
    private var watchers = 0
    private var loopRunning = false
    private val loop = object : Runnable {
        override fun run() {
            refresh()
            if (watchers > 0 || isBusy(progress.status)) handler.postDelayed(this, 1000) else loopRunning = false
        }
    }

    private fun isBusy(s: DownloadStatus) =
        s == DownloadStatus.WAITING || s == DownloadStatus.RUNNING || s == DownloadStatus.PAUSED || s == DownloadStatus.VERIFYING

    private fun ensureLoop() {
        if (!loopRunning) {
            loopRunning = true
            handler.post(loop)
        }
    }

    /** Call while a page that shows the download is on screen. */
    fun watch() { watchers++; ensureLoop() }
    fun unwatch() { watchers = (watchers - 1).coerceAtLeast(0) }

    fun refresh() {
        waiting = manager.waiting()
        progress = manager.progress()
        lastCheck = manager.lastCheckMillis
    }

    // ---- Flows --------------------------------------------------------------------------

    /** Runs on every app start: asks once (second start), then checks every 12 hours if allowed. */
    fun onAppStart(settings: AppSettings) {
        if (!isConfigured) return
        val launches = manager.bumpLaunchCount()
        refresh()
        if (!settings.updatesAsked.value) {
            if (launches >= 2) dialog = UpdateDialog.AskAuto
            return
        }
        if (!settings.autoCheckUpdates.value) return
        if (manager.readyFile() != null) {
            dialog = UpdateDialog.ReadyToInstall
            return
        }
        if (manager.isCheckDue(CHECK_INTERVAL_MS)) check(manual = false, settings = settings)
    }

    fun check(manual: Boolean, settings: AppSettings) {
        if (!isConfigured || checking) return
        checking = true
        checkError = null
        manager.checkAsync { result ->
            checking = false
            refresh()
            when (result) {
                is CheckResult.Failed -> {
                    checkError = result.message
                    if (manual) dialog = UpdateDialog.Failure(result.message)
                }
                is CheckResult.UpToDate -> if (manual) dialog = UpdateDialog.Message(R.string.update_uptodate)
                is CheckResult.Available -> {
                    val info = result.info
                    when {
                        manager.readyFile() != null && progress.version == info.version -> dialog = UpdateDialog.ReadyToInstall
                        !manual && manager.isSkipped(info.version) -> Unit
                        !manual && settings.autoDownloadUpdates.value -> startDownload(info, settings, silent = true)
                        else -> dialog = UpdateDialog.Offer(info)
                    }
                }
            }
        }
    }

    fun startDownload(info: UpdateInfo, settings: AppSettings, silent: Boolean = false) {
        if (!manager.startDownload(info, settings.wifiOnlyUpdates.value)) {
            dialog = UpdateDialog.Failure(context.getString(R.string.updates_start_failed))
            return
        }
        requestNotifications?.invoke()
        refresh()
        ensureLoop()
        dialog = if (silent) null else UpdateDialog.Message(R.string.download_started)
    }

    fun cancelDownload() {
        manager.cancelDownload()
        refresh()
    }

    fun skip(info: UpdateInfo) {
        manager.skip(info.version)
        dialog = null
    }

    fun install(from: Context) {
        if (manager.needsInstallPermission()) {
            dialog = UpdateDialog.NeedInstallPermission
            return
        }
        val intent = manager.installIntent() ?: return
        try {
            from.startActivity(intent)
            dialog = null
        } catch (e: ActivityNotFoundException) {
            dialog = UpdateDialog.Failure(e.message ?: e.javaClass.simpleName)
        }
    }

    fun openInstallPermissionSettings(from: Context) {
        manager.installPermissionIntent()?.let {
            try { from.startActivity(it) } catch (_: ActivityNotFoundException) { }
        }
        dialog = null
    }

    fun dismiss() { dialog = null }

    companion object {
        const val CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000
    }
}
