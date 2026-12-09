package com.abolfazl.accesstube

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Shows whatever the update flow needs right now: checking, result, progress, errors. */
@Composable
fun UpdateDialogs(updates: UpdateController) {
    when (val s = updates.state) {
        UpdateController.State.Idle -> Unit

        UpdateController.State.Checking -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.update_checking)) },
            text = { LinearProgressIndicator() },
            confirmButton = {},
        )

        UpdateController.State.UpToDate -> AlertDialog(
            onDismissRequest = updates::dismiss,
            title = { Text(stringResource(R.string.update_uptodate)) },
            confirmButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.ok)) } },
        )

        is UpdateController.State.Available -> AlertDialog(
            onDismissRequest = updates::dismiss,
            title = { Text(stringResource(R.string.update_available_title, s.info.versionName)) },
            text = {
                Column(
                    Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (s.info.notes.isNotBlank()) Text(s.info.notes)
                }
            },
            confirmButton = {
                TextButton(onClick = { updates.download(s.info) }) { Text(stringResource(R.string.update_download)) }
            },
            dismissButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.update_later)) } },
        )

        is UpdateController.State.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.update_downloading, s.percent)) },
            text = { LinearProgressIndicator(progress = { s.percent / 100f }) },
            confirmButton = {},
        )

        UpdateController.State.NeedPermission -> AlertDialog(
            onDismissRequest = updates::dismiss,
            title = { Text(stringResource(R.string.update_permission_title)) },
            text = { Text(stringResource(R.string.update_permission_text)) },
            confirmButton = {
                TextButton(onClick = updates::openPermissionSettings) {
                    Text(stringResource(R.string.update_permission_open))
                }
            },
            dismissButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.cancel)) } },
        )

        is UpdateController.State.Failed -> AlertDialog(
            onDismissRequest = updates::dismiss,
            title = { Text(stringResource(R.string.update_error)) },
            text = { Text(s.message) },
            confirmButton = { TextButton(onClick = updates::dismiss) { Text(stringResource(R.string.ok)) } },
        )
    }
}
