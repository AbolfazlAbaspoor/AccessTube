package com.abolfazl.updater

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Everything the updater remembers, in a file of its own (not part of any backup). */
internal class UpdateStore(context: Context) {
    private val sp = context.getSharedPreferences("updater_state", Context.MODE_PRIVATE)

    var lastCheck: Long
        get() = sp.getLong("last_check", 0)
        set(v) = sp.edit().putLong("last_check", v).apply()

    var launches: Int
        get() = sp.getInt("launches", 0)
        set(v) = sp.edit().putInt("launches", v).apply()

    var skipVersion: String?
        get() = sp.getString("skip_version", null)
        set(v) = sp.edit().putString("skip_version", v).apply()

    /** The newer version found by the last check, with its notes (kept so the page works offline). */
    var waiting: UpdateInfo?
        get() = sp.getString("waiting", null)?.let { fromJson(it) }
        set(v) = sp.edit().apply { if (v == null) remove("waiting") else putString("waiting", toJson(v)) }.apply()

    // ---- download state ----
    var downloadId: Long
        get() = sp.getLong("download_id", -1)
        set(v) = sp.edit().putLong("download_id", v).apply()
    var pendingVersion: String?
        get() = sp.getString("pending_version", null)
        set(v) = sp.edit().putString("pending_version", v).apply()
    var pendingFile: String?
        get() = sp.getString("pending_file", null)
        set(v) = sp.edit().putString("pending_file", v).apply()
    var pendingSha: String?
        get() = sp.getString("pending_sha", null)
        set(v) = sp.edit().putString("pending_sha", v).apply()
    var readyVersion: String?
        get() = sp.getString("ready_version", null)
        set(v) = sp.edit().putString("ready_version", v).apply()
    var readyFile: String?
        get() = sp.getString("ready_file", null)
        set(v) = sp.edit().putString("ready_file", v).apply()
    var readyVerified: Boolean
        get() = sp.getBoolean("ready_verified", false)
        set(v) = sp.edit().putBoolean("ready_verified", v).apply()
    var corruptVersion: String?
        get() = sp.getString("corrupt_version", null)
        set(v) = sp.edit().putString("corrupt_version", v).apply()
    var failedVersion: String?
        get() = sp.getString("failed_version", null)
        set(v) = sp.edit().putString("failed_version", v).apply()

    fun beginDownload(id: Long, info: UpdateInfo) {
        sp.edit()
            .putLong("download_id", id)
            .putString("pending_version", info.version)
            .putString("pending_file", info.apkName)
            .putString("pending_sha", info.sha256)
            .remove("corrupt_version").remove("failed_version")
            .apply()
    }

    fun clearPending() {
        sp.edit().remove("pending_version").remove("pending_file").remove("pending_sha").putLong("download_id", -1).apply()
    }

    companion object {
        fun toJson(i: UpdateInfo): String = JSONObject()
            .put("version", i.version).put("apkName", i.apkName).put("apkUrl", i.apkUrl)
            .put("apkSize", i.apkSize).put("sha256", i.sha256 ?: JSONObject.NULL).put("pageUrl", i.pageUrl)
            .put("notes", JSONArray().apply {
                i.notes.forEach { put(JSONObject().put("version", it.version).put("body", it.body)) }
            }).toString()

        fun fromJson(text: String): UpdateInfo? = try {
            val o = JSONObject(text)
            val notes = o.optJSONArray("notes")
            UpdateInfo(
                version = o.getString("version"),
                apkName = o.getString("apkName"),
                apkUrl = o.getString("apkUrl"),
                apkSize = o.optLong("apkSize", -1),
                sha256 = if (o.isNull("sha256")) null else o.optString("sha256"),
                pageUrl = o.optString("pageUrl"),
                notes = if (notes == null) emptyList() else (0 until notes.length()).map {
                    VersionNotes(notes.getJSONObject(it).getString("version"), notes.getJSONObject(it).getString("body"))
                },
            )
        } catch (e: Exception) {
            null
        }
    }
}
