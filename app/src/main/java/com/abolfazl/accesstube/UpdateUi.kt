package com.abolfazl.accesstube

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.abolfazl.accesstube.settings.AppSettings
import com.abolfazl.updater.DownloadStatus
import com.abolfazl.updater.ReleaseParser
import com.abolfazl.updater.UpdateInfo
import java.text.DateFormat
import java.util.Date

private fun releaseNotesText(info: UpdateInfo): String =
    info.notes.joinToString("\n\n") { n ->
        "${n.version}\n" + ReleaseParser.notesForLanguage(n.body, ChangelogStore.language())
    }

private fun formatSize(bytes: Long): String =
    if (bytes <= 0) "" else "%.1f MB".format(bytes / 1048576.0)

/** All the pop-ups of the update flow. Put it once near the top of the app. */
@Composable
fun UpdateDialogHost(updates: UpdateController, settings: AppSettings) {
    val context = LocalContext.current
    when (val d = updates.dialog) {
        null -> Unit

        UpdateDialog.AskAuto -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.ask_title)) },
            text = { Text(stringResource(R.string.ask_text)) },
            confirmButton = {
                TextButton(onClick = {
                    settings.updatesAsked.set(true)
                    settings.autoCheckUpdates.set(true)
                    updates.requestNotifications?.invoke()
                    updates.dismiss()
                    updates.check(manual = false, settings = settings)
                }) { Text(stringResource(R.string.ask_yes)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    settings.updatesAsked.set(true)
                    updates.dismiss()
                }) { Text(stringResource(R.string.ask_no)) }
            },
        )

        is UpdateDialog.Offer -> AlertDialog(
            onDismissRequest = updates::dismiss,
            title = { Text(stringResource(R.string.update_available_title, d.info.version)) },
            text = {
                Column(
                    Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val notes = releaseNotesText(d.info)
                    if (notes.isNotBlank()) Text(notes)
                    TextButton(onClick = { updates.skip(d.info) }) { Text(stringResource(R.string.updates_skip)) }
                }
            },
            confirmButton = {
                TextButton(onClick = { updates.startDownload(d.info, settings) }) { Text(stringResource(R.string.updates_download)) }
            },
            dismissButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.update_later)) } },
        )

        UpdateDialog.ReadyToInstall -> AlertDialog(
            onDismissRequest = updates::dismiss,
            title = { Text(stringResource(R.string.ready_title)) },
            text = { Text(stringResource(R.string.ready_text, updates.progress.version ?: "")) },
            confirmButton = { TextButton(onClick = { updates.install(context) }) { Text(stringResource(R.string.updates_install)) } },
            dismissButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.update_later)) } },
        )

        UpdateDialog.NeedInstallPermission -> AlertDialog(
            onDismissRequest = updates::dismiss,
            title = { Text(stringResource(R.string.update_permission_title)) },
            text = { Text(stringResource(R.string.update_permission_text)) },
            confirmButton = {
                TextButton(onClick = { updates.openInstallPermissionSettings(context) }) {
                    Text(stringResource(R.string.update_permission_open))
                }
            },
            dismissButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.cancel)) } },
        )

        is UpdateDialog.Message -> AlertDialog(
            onDismissRequest = updates::dismiss,
            text = { Text(stringResource(d.textRes)) },
            confirmButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.ok)) } },
        )

        is UpdateDialog.Failure -> AlertDialog(
            onDismissRequest = updates::dismiss,
            title = { Text(stringResource(R.string.update_error)) },
            text = { Text(d.detail) },
            confirmButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.ok)) } },
        )
    }
}

private fun tipText(id: String): Int = when (id) {
    "search" -> R.string.tip_search
    "audio_only" -> R.string.tip_audio_only
    "speed" -> R.string.tip_speed
    "quality" -> R.string.tip_quality
    "accessibility" -> R.string.tip_accessibility
    "auto_updates" -> R.string.tip_auto_updates
    else -> R.string.tip_channel
}

private fun tagText(tag: String?): Int? = when (tag) {
    "new" -> R.string.tag_new
    "fix" -> R.string.tag_fix
    "improved" -> R.string.tag_improved
    else -> null
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

/** One page for: the installed version, a waiting update, tips made for this person, and what changed. */
@Composable
fun UpdatesScreen(updates: UpdateController, settings: AppSettings, onAction: (String) -> Unit) {
    val context = LocalContext.current
    val current = remember { updates.manager.currentVersion }
    val all = remember { ChangelogStore.load(context) }
    // Decided when the page opens, so marking the version as seen does not empty the list.
    val sinceLast = remember {
        ChangelogParser.since(all, Usage.lastSeenVersion, current).ifEmpty { all.filter { it.version == current } }
    }
    val tips = remember { Tips.pick(Usage.used(), settings.autoCheckUpdates.value) }
    var showAll by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Usage.lastSeenVersion = current
        Usage.mark("opened_updates")
        updates.refresh()
    }
    DisposableEffect(Unit) {
        updates.watch()
        onDispose { updates.unwatch() }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ---- Installed version and checking ----
        Heading(stringResource(R.string.updates_version_line, current))
        Text(
            if (updates.lastCheck > 0) {
                stringResource(R.string.updates_last_check, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(updates.lastCheck)))
            } else {
                stringResource(R.string.updates_never_checked)
            },
        )
        if (!updates.isConfigured) {
            Text(stringResource(R.string.update_not_configured))
        } else {
            Button(
                onClick = { updates.check(manual = true, settings = settings) },
                enabled = !updates.checking,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(if (updates.checking) R.string.updates_checking else R.string.updates_check_now)) }
            updates.checkError?.let { Text(stringResource(R.string.error_prefix, it), color = MaterialTheme.colorScheme.error) }
        }

        // ---- A newer version ----
        val info = updates.waiting
        val progress = updates.progress
        if (info != null) {
            HorizontalDivider()
            Heading(stringResource(R.string.updates_available_heading, info.version))
            val size = formatSize(info.apkSize)
            if (size.isNotEmpty()) Text(stringResource(R.string.updates_size, size))
            Text(stringResource(if (info.sha256 != null) R.string.updates_integrity_yes else R.string.updates_integrity_no))
            if (updates.manager.isSkipped(info.version)) Text(stringResource(R.string.updates_skipped))

            val forThis = progress.version == info.version
            when (if (forThis) progress.status else DownloadStatus.NONE) {
                DownloadStatus.WAITING, DownloadStatus.RUNNING, DownloadStatus.PAUSED -> {
                    val statusText = when (progress.status) {
                        DownloadStatus.WAITING -> stringResource(R.string.updates_waiting)
                        DownloadStatus.PAUSED -> stringResource(R.string.updates_paused)
                        else -> stringResource(R.string.updates_downloading)
                    }
                    // Only a change of status is announced; the percentage is read when focused.
                    Text(statusText, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    if (progress.bytesTotal > 0) {
                        LinearProgressIndicator(progress = { progress.percent / 100f }, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.updates_percent, progress.percent))
                    }
                    OutlinedButton(onClick = { updates.cancelDownload() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.updates_cancel))
                    }
                }

                DownloadStatus.VERIFYING ->
                    Text(stringResource(R.string.updates_verifying), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })

                DownloadStatus.READY -> {
                    Text(
                        stringResource(if (progress.verified) R.string.updates_ready_verified else R.string.updates_ready),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Button(onClick = { updates.install(context) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.updates_install))
                    }
                }

                else -> {
                    if (forThis && progress.status == DownloadStatus.FAILED) Text(stringResource(R.string.updates_failed), color = MaterialTheme.colorScheme.error)
                    if (forThis && progress.status == DownloadStatus.CORRUPT) Text(stringResource(R.string.updates_corrupt), color = MaterialTheme.colorScheme.error)
                    Button(onClick = { updates.startDownload(info, settings) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.updates_download))
                    }
                }
            }
            if (!updates.manager.isSkipped(info.version)) {
                OutlinedButton(onClick = { updates.skip(info); updates.refresh() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.updates_skip))
                }
            }

            if (info.notes.isNotEmpty()) {
                Heading(stringResource(R.string.updates_notes_heading, info.version))
                info.notes.forEach { n ->
                    Text(stringResource(R.string.updates_version_heading, n.version), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                    Text(ReleaseParser.notesForLanguage(n.body, ChangelogStore.language()))
                }
            }
        } else if (updates.isConfigured && updates.lastCheck > 0) {
            Text(stringResource(R.string.updates_uptodate_page))
        }

        // ---- Tips ----
        if (tips.isNotEmpty()) {
            HorizontalDivider()
            Heading(stringResource(R.string.updates_tips_heading))
            tips.forEach { tip ->
                val text = stringResource(tipText(tip.id))
                val action = tip.action
                if (action != null) {
                    Text(
                        text,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onAction(action) }.padding(vertical = 8.dp),
                    )
                } else {
                    Text(text, modifier = Modifier.padding(vertical = 8.dp))
                }
            }
        }

        // ---- What changed ----
        HorizontalDivider()
        Heading(stringResource(R.string.updates_changes_heading))
        val shown = if (showAll) all else sinceLast
        Text(stringResource(if (showAll) R.string.updates_changes_all else R.string.updates_changes_since))
        shown.forEach { release ->
            Text(
                stringResource(R.string.updates_version_heading, release.version),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() },
            )
            release.items.forEach { item ->
                val tag = tagText(item.tag)?.let { stringResource(it) + ": " }.orEmpty()
                val action = item.action
                if (action != null) {
                    Text(
                        tag + item.text,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onAction(action) }.padding(vertical = 6.dp),
                    )
                } else {
                    Text(tag + item.text, modifier = Modifier.padding(vertical = 6.dp))
                }
            }
        }
        if (all.size > sinceLast.size || showAll) {
            OutlinedButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (showAll) R.string.updates_show_less else R.string.updates_show_all))
            }
        }
    }
}
