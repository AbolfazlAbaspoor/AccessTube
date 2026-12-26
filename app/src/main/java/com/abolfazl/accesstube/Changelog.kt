package com.abolfazl.accesstube

import com.abolfazl.updater.Version

data class ChangeItem(val text: String, val tag: String?, val action: String?)
data class ChangeRelease(val version: String, val items: List<ChangeItem>)

/**
 * changelog.txt format (one file per language, newest version first):
 *   ## 0.2.0
 *   - [new] Text of the change. {action}
 * [tag] is new, fix or improved. {action} (optional) is the screen the item can open.
 */
object ChangelogParser {
    private val actionRegex = Regex("""\s*\{([a-z_]+)\}\s*$""")
    private val tagRegex = Regex("""^\[(new|fix|improved)]\s*""")

    fun parse(text: String): List<ChangeRelease> {
        val releases = ArrayList<ChangeRelease>()
        var version: String? = null
        var items = ArrayList<ChangeItem>()
        fun flush() {
            version?.let { releases.add(ChangeRelease(it, items)) }
            items = ArrayList()
        }
        for (raw in text.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("## ") -> {
                    flush()
                    version = line.removePrefix("## ").trim()
                }
                line.startsWith("- ") && version != null -> {
                    var body = line.removePrefix("- ").trim()
                    val action = actionRegex.find(body)?.groupValues?.get(1)
                    if (action != null) body = body.replace(actionRegex, "")
                    val tag = tagRegex.find(body)?.groupValues?.get(1)
                    if (tag != null) body = body.replace(tagRegex, "")
                    if (body.isNotBlank()) items.add(ChangeItem(body.trim(), tag, action))
                }
            }
        }
        flush()
        return releases
    }

    /** Versions newer than [lastSeen] (all of them when null) up to and including [current]. */
    fun since(releases: List<ChangeRelease>, lastSeen: String?, current: String): List<ChangeRelease> =
        releases.filter { r ->
            !Version.isNewer(r.version, current) && (lastSeen == null || Version.isNewer(r.version, lastSeen))
        }
}

data class Tip(val id: String, val action: String?)

/** Tips come only from features that exist today and that this person has not used yet. */
object Tips {
    fun pick(used: Set<String>, autoCheckOn: Boolean, max: Int = 3): List<Tip> {
        val candidates = listOf(
            Tip("search", "search") to ("search" !in used),
            Tip("audio_only", "search") to ("audio_only" !in used),
            Tip("speed", "search") to ("speed" !in used),
            Tip("quality", "search") to ("quality" !in used),
            Tip("accessibility", "settings_accessibility") to ("visited_accessibility" !in used),
            Tip("auto_updates", "settings_updates") to !autoCheckOn,
            Tip("channel", "settings_community") to ("joined_channel" !in used),
        )
        return candidates.filter { it.second }.map { it.first }.take(max)
    }
}
