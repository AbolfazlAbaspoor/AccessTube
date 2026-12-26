package com.abolfazl.accesstube

import android.content.Context
import java.util.Locale

/** Reads the bundled change lists (English and Persian) and picks the one for the phone's language. */
object ChangelogStore {
    fun language(): String = Locale.getDefault().language

    fun load(context: Context): List<ChangeRelease> {
        val names = if (language() == "fa") listOf("changelog-fa.txt", "changelog.txt") else listOf("changelog.txt", "changelog-fa.txt")
        for (name in names) {
            try {
                val text = context.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val parsed = ChangelogParser.parse(text)
                if (parsed.isNotEmpty()) return parsed
            } catch (_: Exception) {
                // try the next file
            }
        }
        return emptyList()
    }
}
