package com.abolfazl.updater

/**
 * Which GitHub repository publishes the releases (it must be public).
 * [assetPrefix] picks the right APK when a release has several (for example "AccessTube-").
 */
data class UpdateConfig(
    val owner: String,
    val repo: String,
    val assetPrefix: String = "",
    val userAgent: String = "AppUpdater",
)

/** The release text of one version. */
data class VersionNotes(val version: String, val body: String)

data class UpdateInfo(
    val version: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
    /** SHA-256 (lower-case hex) that GitHub recorded for the file, or null when GitHub has none. */
    val sha256: String?,
    val pageUrl: String,
    /** Release texts of every version newer than the installed one, newest first. */
    val notes: List<VersionNotes>,
)

sealed interface CheckResult {
    data class UpToDate(val current: String) : CheckResult
    data class Available(val info: UpdateInfo) : CheckResult
    data class Failed(val message: String) : CheckResult
}

enum class DownloadStatus {
    NONE, WAITING, RUNNING, PAUSED, VERIFYING,

    /** Downloaded and ready to install. */
    READY,
    FAILED,

    /** The file does not match the checksum GitHub recorded. It was deleted. */
    CORRUPT,
}

data class DownloadProgress(
    val status: DownloadStatus,
    val version: String? = null,
    val bytesDone: Long = 0,
    val bytesTotal: Long = 0,
    /** True when the file was compared with GitHub's SHA-256 and matched. */
    val verified: Boolean = false,
) {
    val percent: Int
        get() = if (bytesTotal > 0) (bytesDone * 100 / bytesTotal).toInt().coerceIn(0, 100) else 0
}
