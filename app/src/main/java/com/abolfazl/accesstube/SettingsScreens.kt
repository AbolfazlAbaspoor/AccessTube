package com.abolfazl.accesstube

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.abolfazl.accesstube.settings.AppSettings

object SettingsRoutes {
    const val PREFIX = "settings/"
    val categories = listOf("appearance", "playback", "downloads", "accessibility", "account", "updates", "community", "about")
}

fun categoryTitle(id: String): Int = when (id) {
    "appearance" -> R.string.cat_appearance
    "playback" -> R.string.cat_playback
    "downloads" -> R.string.cat_downloads
    "accessibility" -> R.string.cat_accessibility
    "account" -> R.string.cat_account
    "updates" -> R.string.cat_updates
    "community" -> R.string.cat_community
    else -> R.string.cat_about
}

private fun categorySummary(id: String): Int = when (id) {
    "appearance" -> R.string.cat_appearance_sum
    "playback" -> R.string.cat_playback_sum
    "downloads" -> R.string.cat_downloads_sum
    "accessibility" -> R.string.cat_accessibility_sum
    "account" -> R.string.cat_account_sum
    "updates" -> R.string.cat_updates_sum
    "community" -> R.string.cat_community_sum
    else -> R.string.cat_about_sum
}

fun openChannel(context: Context) {
    Usage.mark("joined_channel")
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(Config.CHANNEL_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: ActivityNotFoundException) {
        // No app can open the link; nothing to do.
    }
}

/** Main settings page: one row per category. Tapping a row opens that category's own page. */
@Composable
fun SettingsHomeScreen(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SettingsRoutes.categories.forEach { id ->
            SettingsLink(
                title = stringResource(categoryTitle(id)),
                summary = stringResource(categorySummary(id)),
                onClick = { onOpen(id) },
            )
        }
    }
}

@Composable
fun SettingsCategoryScreen(
    id: String,
    settings: AppSettings,
    updates: UpdateController,
    onOpenRoute: (String) -> Unit,
    onNeedNotifications: () -> Unit,
) {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(id) { Usage.mark("visited_$id") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        when (id) {
            "appearance" -> {
                SettingsChoice(
                    title = stringResource(R.string.theme),
                    options = listOf(
                        "system" to stringResource(R.string.theme_system),
                        "light" to stringResource(R.string.theme_light),
                        "dark" to stringResource(R.string.theme_dark),
                    ),
                    selected = settings.themeMode.value,
                    onSelect = settings.themeMode::set,
                )
                SettingsSwitch(
                    stringResource(R.string.dynamic_color),
                    stringResource(R.string.dynamic_color_sum),
                    settings.dynamicColor.value,
                    settings.dynamicColor::set,
                )
            }

            "playback" -> {
                SettingsSwitch(stringResource(R.string.autoplay), null, settings.autoplay.value, settings.autoplay::set)
                SettingsSwitch(
                    stringResource(R.string.background_playback),
                    stringResource(R.string.background_playback_sum),
                    settings.backgroundPlayback.value,
                    settings.backgroundPlayback::set,
                )
                SettingsSwitch(
                    stringResource(R.string.pip),
                    null,
                    settings.pictureInPicture.value,
                    settings.pictureInPicture::set,
                )
            }

            "downloads" -> {
                SettingsChoice(
                    title = stringResource(R.string.download_quality),
                    options = listOf(
                        "best" to stringResource(R.string.quality_best),
                        "1080" to stringResource(R.string.quality_1080),
                        "720" to stringResource(R.string.quality_720),
                        "480" to stringResource(R.string.quality_480),
                        "360" to stringResource(R.string.quality_360),
                        "audio" to stringResource(R.string.quality_audio),
                    ),
                    selected = settings.downloadQuality.value,
                    onSelect = settings.downloadQuality::set,
                )
                SettingsSwitch(
                    stringResource(R.string.wifi_only),
                    null,
                    settings.wifiOnlyDownloads.value,
                    settings.wifiOnlyDownloads::set,
                )
            }

            "accessibility" -> {
                SettingsSwitch(
                    stringResource(R.string.haptics),
                    stringResource(R.string.haptics_sum),
                    settings.hapticFeedback.value,
                    settings.hapticFeedback::set,
                )
                SettingsSwitch(
                    stringResource(R.string.announce_progress),
                    stringResource(R.string.announce_progress_sum),
                    settings.announceProgress.value,
                    settings.announceProgress::set,
                )
            }

            "account" -> {
                SettingsInfo(stringResource(R.string.cat_account), stringResource(R.string.account_info))
            }

            "updates" -> {
                SettingsLink(
                    stringResource(R.string.updates_title),
                    stringResource(R.string.updates_open_page_sum),
                ) { onOpenRoute("updates") }
                if (!updates.isConfigured) {
                    SettingsInfo(stringResource(R.string.cat_updates), stringResource(R.string.update_not_configured))
                } else {
                    SettingsSwitch(
                        stringResource(R.string.auto_check_updates),
                        stringResource(R.string.auto_check_updates_sum),
                        settings.autoCheckUpdates.value,
                    ) {
                        settings.autoCheckUpdates.set(it)
                        settings.updatesAsked.set(true)
                        if (it) onNeedNotifications()
                    }
                    SettingsSwitch(
                        stringResource(R.string.auto_download_updates),
                        stringResource(R.string.auto_download_updates_sum),
                        settings.autoDownloadUpdates.value,
                    ) {
                        settings.autoDownloadUpdates.set(it)
                        if (it) onNeedNotifications()
                    }
                    SettingsSwitch(
                        stringResource(R.string.wifi_only_updates),
                        stringResource(R.string.wifi_only_updates_sum),
                        settings.wifiOnlyUpdates.value,
                        settings.wifiOnlyUpdates::set,
                    )
                }
            }

            "community" -> {
                SettingsLink(
                    stringResource(R.string.join_channel),
                    stringResource(R.string.join_channel_sum),
                ) { openChannel(context) }
                SettingsSwitch(
                    stringResource(R.string.show_invite),
                    null,
                    settings.showChannelPrompt.value,
                    settings.showChannelPrompt::set,
                )
            }

            else -> {
                val versionName = remember(context) {
                    try {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
                    } catch (_: Exception) {
                        ""
                    }
                }
                SettingsInfo(stringResource(R.string.version), versionName)
                SettingsInfo(stringResource(R.string.open_source), stringResource(R.string.open_source_sum))
            }
        }
    }
}
