package com.abolfazl.accesstube

import android.content.Context
import android.content.SharedPreferences

/** Remembers, on this phone only, which features were used (for the tips) and which version was seen last. */
object Usage {
    private var sp: SharedPreferences? = null

    fun init(context: Context) {
        if (sp == null) sp = context.applicationContext.getSharedPreferences("usage", Context.MODE_PRIVATE)
    }

    fun mark(key: String) {
        sp?.edit()?.putBoolean("used_$key", true)?.apply()
    }

    fun used(): Set<String> =
        sp?.all?.filter { it.key.startsWith("used_") && it.value == true }?.keys?.map { it.removePrefix("used_") }?.toSet() ?: emptySet()

    var lastSeenVersion: String?
        get() = sp?.getString("last_seen_version", null)
        set(value) {
            sp?.edit()?.putString("last_seen_version", value)?.apply()
        }
}
