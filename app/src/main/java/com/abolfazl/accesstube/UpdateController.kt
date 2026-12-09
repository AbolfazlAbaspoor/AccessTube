package com.abolfazl.accesstube

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.abolfazl.updater.ApkInstaller
import com.abolfazl.updater.UpdateChecker
import com.abolfazl.updater.UpdateConfig
import com.abolfazl.updater.UpdateInfo
import com.abolfazl.updater.UpdateResult

/** Connects the reusable :updater module to this app's UI state. */
class UpdateController(private val context: Context) {

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val info: UpdateInfo) : State
        data class Downloading(val percent: Int) : State
        data object NeedPermission : State
        data class Failed(val message: String) : State
    }

    var state: State by mutableStateOf(State.Idle)
        private set

    val isConfigured: Boolean
        get() = Config.GITHUB_OWNER.isNotBlank() && Config.GITHUB_REPO.isNotBlank()

    private val installer = ApkInstaller(context, userAgent = "AccessTube-Updater")

    private fun currentVersion(): String =
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
        } catch (_: Exception) {
            "0"
        }

    /** [silent] = automatic check at launch: only speak up when an update exists. */
    fun check(silent: Boolean) {
        if (!isConfigured) return
        if (!silent) state = State.Checking
        UpdateChecker(UpdateConfig(Config.GITHUB_OWNER, Config.GITHUB_REPO), "AccessTube-Updater")
            .checkAsync(currentVersion()) { result ->
                state = when (result) {
                    is UpdateResult.Available -> State.Available(result.info)
                    UpdateResult.UpToDate -> if (silent) State.Idle else State.UpToDate
                    is UpdateResult.Failed -> if (silent) State.Idle else State.Failed(result.message)
                }
            }
    }

    fun download(info: UpdateInfo) {
        if (!installer.canInstall()) {
            state = State.NeedPermission
            return
        }
        state = State.Downloading(0)
        installer.downloadAndInstall(
            info,
            onProgress = { state = State.Downloading(it) },
            onHandedToInstaller = { state = State.Idle },
            onError = { state = State.Failed(it) },
        )
    }

    fun openPermissionSettings() {
        installer.openInstallPermissionSettings()
        state = State.Idle
    }

    fun dismiss() {
        state = State.Idle
    }
}
