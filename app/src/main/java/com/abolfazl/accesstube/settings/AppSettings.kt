package com.abolfazl.accesstube.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class BoolPref(private val sp: SharedPreferences, private val key: String, default: Boolean) {
    var value by mutableStateOf(sp.getBoolean(key, default))
        private set

    fun set(newValue: Boolean) {
        value = newValue
        sp.edit().putBoolean(key, newValue).apply()
    }
}

class StringPref(private val sp: SharedPreferences, private val key: String, default: String) {
    var value by mutableStateOf(sp.getString(key, default) ?: default)
        private set

    fun set(newValue: String) {
        value = newValue
        sp.edit().putString(key, newValue).apply()
    }
}

/** Every user-facing option lives here so each settings page just binds to it. */
class AppSettings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // Appearance
    val themeMode = StringPref(sp, "theme_mode", "system")
    val dynamicColor = BoolPref(sp, "dynamic_color", true)

    // Playback
    val autoplay = BoolPref(sp, "autoplay", true)
    val backgroundPlayback = BoolPref(sp, "background_playback", true)
    val pictureInPicture = BoolPref(sp, "picture_in_picture", true)

    // Downloads
    val downloadQuality = StringPref(sp, "download_quality", "best")
    val wifiOnlyDownloads = BoolPref(sp, "wifi_only_downloads", false)

    // Actions (TalkBack menu or buttons). The lists are saved as text like "copy_link:menu,share_link:button".
    val actionsMode = StringPref(sp, "actions_mode", "direct")
    val buttonsWithoutReader = BoolPref(sp, "actions_buttons_without_reader", true)
    val listActions = StringPref(sp, "actions_list", "")
    val playerActions = StringPref(sp, "actions_player", "")

    // Accessibility
    val hapticFeedback = BoolPref(sp, "haptic_feedback", true)
    val announceProgress = BoolPref(sp, "announce_progress", true)

    // Updates (off until the person agrees, like asking once on the second start)
    val updatesAsked = BoolPref(sp, "updates_asked", false)
    val autoCheckUpdates = BoolPref(sp, "auto_check_updates", false)
    val autoDownloadUpdates = BoolPref(sp, "auto_download_updates", false)
    val wifiOnlyUpdates = BoolPref(sp, "wifi_only_updates", false)

    // Community
    val showChannelPrompt = BoolPref(sp, "show_channel_prompt", true)
}
