package com.abolfazl.updater

object Version {
    /** "v1.2.3" -> [1, 2, 3]. Anything after the numbers (like "-beta") is ignored. */
    fun parse(raw: String): List<Int> =
        raw.trim().removePrefix("v").removePrefix("V")
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    /** True when [remote] is a higher version than [current]. */
    fun isNewer(remote: String, current: String): Boolean {
        val a = parse(remote)
        val b = parse(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
