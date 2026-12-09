package com.abolfazl.updater

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Asks GitHub for the latest release of a repository and compares its tag
 * (for example "v0.2.0") with the installed versionName.
 */
class UpdateChecker(private val config: UpdateConfig, private val userAgent: String = "AppUpdater") {

    /** Blocking. Call it from a background thread. */
    fun check(currentVersionName: String): UpdateResult {
        return try {
            val url = URL("https://api.github.com/repos/${config.owner}/${config.repo}/releases/latest")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", userAgent)
            try {
                when (val code = conn.responseCode) {
                    200 -> parse(conn.inputStream.bufferedReader().use { it.readText() }, currentVersionName)
                    404 -> UpdateResult.Failed("No release found (HTTP 404)")
                    else -> UpdateResult.Failed("GitHub answered with HTTP $code")
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            UpdateResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    /** Runs [check] in the background and delivers the result on the main thread. */
    fun checkAsync(currentVersionName: String, onResult: (UpdateResult) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        Executors.newSingleThreadExecutor().execute {
            val result = check(currentVersionName)
            main.post { onResult(result) }
        }
    }

    private fun parse(json: String, currentVersionName: String): UpdateResult {
        val release = JSONObject(json)
        val tag = release.optString("tag_name")
        if (tag.isBlank()) return UpdateResult.Failed("The release has no tag")
        if (!Version.isNewer(tag, currentVersionName)) return UpdateResult.UpToDate

        val assets = release.optJSONArray("assets")
        var apk: JSONObject? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apk = asset
                    break
                }
            }
        }
        if (apk == null) return UpdateResult.Failed("The latest release has no APK file")

        return UpdateResult.Available(
            UpdateInfo(
                versionName = tag.removePrefix("v").removePrefix("V"),
                notes = release.optString("body"),
                pageUrl = release.optString("html_url"),
                apkName = apk.getString("name"),
                apkUrl = apk.getString("browser_download_url"),
                apkSize = apk.optLong("size", -1L),
            )
        )
    }
}
