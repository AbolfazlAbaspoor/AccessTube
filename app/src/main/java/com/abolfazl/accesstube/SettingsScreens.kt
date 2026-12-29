package com.abolfazl.accesstube

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.abolfazl.accesstube.settings.AppSettings

object SettingsRoutes {
    const val PREFIX = "settings/"
    val categories = listOf("appearance", "playback", "downloads", "accessibility", "actions", "account", "updates", "community", "about")
}

fun categoryTitle(id: String): Int = when (id) {
    "appearance" -> R.string.cat_appearance
    "playback" -> R.string.cat_playback
    "downloads" -> R.string.cat_downloads
    "accessibility" -> R.string.cat_accessibility
    "actions" -> R.string.cat_actions
    "actions_list" -> R.string.actions_list_title
    "actions_player" -> R.string.actions_player_title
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
    "actions" -> R.string.cat_actions_sum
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

            "actions" -> {
                SettingsChoice(
                    title = stringResource(R.string.actions_mode),
                    options = listOf(
                        "direct" to stringResource(R.string.actions_mode_direct),
                        "grouped" to stringResource(R.string.actions_mode_grouped),
                    ),
                    selected = settings.actionsMode.value,
                    onSelect = settings.actionsMode::set,
                )
                SettingsSwitch(
                    stringResource(R.string.actions_buttons_without_reader),
                    stringResource(R.string.actions_buttons_without_reader_sum),
                    settings.buttonsWithoutReader.value,
                    settings.buttonsWithoutReader::set,
                )
                SettingsLink(
                    stringResource(R.string.actions_list_title),
                    stringResource(R.string.actions_list_sum),
                ) { onOpenRoute(SettingsRoutes.PREFIX + "actions_list") }
                SettingsLink(
                    stringResource(R.string.actions_player_title),
                    stringResource(R.string.actions_player_sum),
                ) { onOpenRoute(SettingsRoutes.PREFIX + "actions_player") }
            }

            "actions_list" -> ActionConfigEditor(settings.listActions, LIST_ACTION_DEFAULTS)

            "actions_player" -> ActionConfigEditor(settings.playerActions, PLAYER_ACTION_DEFAULTS)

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

/** Lets the person choose where each action is shown and in which order. */
@Composable
private fun ActionConfigEditor(pref: com.abolfazl.accesstube.settings.StringPref, defaults: List<ActionEntry>) {
    val config = ActionConfig.decode(pref.value, defaults)
    val placementOptions = listOf(
        Placement.MENU.code to stringResource(R.string.placement_menu),
        Placement.BUTTON.code to stringResource(R.string.placement_button),
        Placement.HIDDEN.code to stringResource(R.string.placement_hidden),
    )
    Text(
        stringResource(R.string.actions_editor_hint),
        modifier = androidx.compose.ui.Modifier.padding(16.dp),
    )
    config.entries.forEach { entry ->
        val name = stringResource(actionLabelRes(entry.id))
        SettingsChoice(
            title = name,
            options = placementOptions,
            selected = entry.placement.code,
            onSelect = { code ->
                Placement.fromCode(code)?.let { pref.set(config.setPlacement(entry.id, it).encode()) }
            },
        )
        val upDescription = stringResource(R.string.move_up_for, name)
        val downDescription = stringResource(R.string.move_down_for, name)
        androidx.compose.foundation.layout.Row(
            androidx.compose.ui.Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            androidx.compose.material3.OutlinedButton(
                onClick = { pref.set(config.moveUp(entry.id).encode()) },
                enabled = config.canMoveUp(entry.id),
                modifier = androidx.compose.ui.Modifier.semantics { contentDescription = upDescription },
            ) { Text(stringResource(R.string.move_up)) }
            androidx.compose.material3.OutlinedButton(
                onClick = { pref.set(config.moveDown(entry.id).encode()) },
                enabled = config.canMoveDown(entry.id),
                modifier = androidx.compose.ui.Modifier.semantics { contentDescription = downDescription },
            ) { Text(stringResource(R.string.move_down)) }
        }
    }
    androidx.compose.material3.OutlinedButton(
        onClick = { pref.set("") },
        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(16.dp),
    ) { Text(stringResource(R.string.actions_reset)) }
}
