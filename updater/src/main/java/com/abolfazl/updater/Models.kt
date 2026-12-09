package com.abolfazl.updater

/** Which GitHub repository publishes the app's releases (the repo must be public). */
data class UpdateConfig(val owner: String, val repo: String)

data class UpdateInfo(
    val versionName: String,
    val notes: String,
    val pageUrl: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
)

sealed interface UpdateResult {
    data object UpToDate : UpdateResult
    data class Available(val info: UpdateInfo) : UpdateResult
    data class Failed(val message: String) : UpdateResult
}
