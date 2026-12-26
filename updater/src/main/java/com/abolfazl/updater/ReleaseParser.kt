package com.abolfazl.updater

import org.json.JSONArray
import org.json.JSONObject

/** Turns the answer of GitHub's "list releases" request into a [CheckResult]. No Android classes. */
object ReleaseParser {

    /** org.json returns the text "null" for a JSON null; this returns "" instead. */
    private fun text(o: JSONObject, key: String): String = if (o.isNull(key)) "" else o.optString(key)

    /** "sha256:<64 hex>" -> the hex in lower case; anything else -> null. */
    fun parseDigest(raw: String?): String? {
        val hex = raw?.trim()?.removePrefix("sha256:")?.lowercase() ?: return null
        return if (raw.trim().startsWith("sha256:") && hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }) hex else null
    }

    fun parse(json: String, currentVersion: String, assetPrefix: String = ""): CheckResult {
        val releases = try { JSONArray(json) } catch (e: Exception) { return CheckResult.Failed("GitHub sent an answer the app cannot read") }
        var latest: UpdateInfo? = null
        val newer = ArrayList<VersionNotes>()
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
            val version = text(release, "tag_name").trim().removePrefix("v").removePrefix("V")
            if (version.isBlank()) continue
            val apk = findApk(release.optJSONArray("assets"), assetPrefix) ?: continue
            if (latest == null || Version.isNewer(version, latest.version)) {
                latest = UpdateInfo(
                    version = version,
                    apkName = text(apk, "name"),
                    apkUrl = text(apk, "browser_download_url"),
                    apkSize = apk.optLong("size", -1L),
                    sha256 = parseDigest(text(apk, "digest").ifBlank { null }),
                    pageUrl = text(release, "html_url"),
                    notes = emptyList(),
                )
            }
            if (Version.isNewer(version, currentVersion)) {
                val body = text(release, "body").trim()
                if (body.isNotEmpty()) newer.add(VersionNotes(version, body))
            }
        }
        val best = latest ?: return CheckResult.Failed("No release with an APK file was found")
        if (!Version.isNewer(best.version, currentVersion)) return CheckResult.UpToDate(currentVersion)
        val sorted = newer.sortedWith { a, b ->
            when {
                Version.isNewer(a.version, b.version) -> -1
                Version.isNewer(b.version, a.version) -> 1
                else -> 0
            }
        }
        return CheckResult.Available(best.copy(notes = sorted))
    }

    private fun findApk(assets: JSONArray?, prefix: String): JSONObject? {
        if (assets == null) return null
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = text(a, "name")
            if (name.endsWith(".apk", ignoreCase = true) && name.startsWith(prefix, ignoreCase = true) &&
                text(a, "browser_download_url").isNotBlank()
            ) return a
        }
        return null
    }

    /**
     * A release text may hold two blocks, "## English" and "## فارسی". Returns the block for [language]
     * ("fa" or anything else = English). If the text has no such blocks, it is returned as it is.
     */
    fun notesForLanguage(body: String, language: String): String {
        val blocks = LinkedHashMap<String, StringBuilder>()
        var current: StringBuilder? = null
        for (line in body.lines()) {
            val heading = line.trim().takeIf { it.startsWith("## ") }?.removePrefix("## ")?.trim()?.lowercase()
            val key = when (heading) {
                "english", "en" -> "en"
                "فارسی", "persian", "fa" -> "fa"
                else -> null
            }
            if (key != null) {
                current = blocks.getOrPut(key) { StringBuilder() }
            } else if (current != null) {
                current.appendLine(line)
            }
        }
        if (blocks.isEmpty()) return body.trim()
        val wanted = if (language == "fa") "fa" else "en"
        return (blocks[wanted] ?: blocks.values.first()).toString().trim().ifEmpty { body.trim() }
    }
}
