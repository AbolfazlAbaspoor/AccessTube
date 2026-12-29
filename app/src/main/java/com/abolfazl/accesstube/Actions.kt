package com.abolfazl.accesstube

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.dp

/** Names of every action the person can arrange. They are saved, so never rename them. */
object ActionIds {
    // Actions of a video in a list
    const val AUDIO_ONLY = "audio_only"
    const val COPY_LINK = "copy_link"
    const val SHARE_LINK = "share_link"
    const val OPEN_BROWSER = "open_browser"
    const val COPY_TITLE = "copy_title"
    const val MORE_CHANNEL = "more_channel"

    // Actions of the player
    const val PLAY_PAUSE = "play_pause"
    const val BACK_10 = "back_10"
    const val FORWARD_10 = "forward_10"
    const val SPEED_UP = "speed_up"
    const val SPEED_DOWN = "speed_down"
}

/** First choice for everything: all in TalkBack's actions menu. */
val LIST_ACTION_DEFAULTS = listOf(
    ActionEntry(ActionIds.AUDIO_ONLY, Placement.MENU),
    ActionEntry(ActionIds.COPY_LINK, Placement.MENU),
    ActionEntry(ActionIds.SHARE_LINK, Placement.MENU),
    ActionEntry(ActionIds.OPEN_BROWSER, Placement.MENU),
    ActionEntry(ActionIds.COPY_TITLE, Placement.MENU),
    ActionEntry(ActionIds.MORE_CHANNEL, Placement.MENU),
)

/** The three basic player buttons stay visible, like before; the extra actions go to the menu. */
val PLAYER_ACTION_DEFAULTS = listOf(
    ActionEntry(ActionIds.BACK_10, Placement.BUTTON),
    ActionEntry(ActionIds.PLAY_PAUSE, Placement.BUTTON),
    ActionEntry(ActionIds.FORWARD_10, Placement.BUTTON),
    ActionEntry(ActionIds.SPEED_UP, Placement.MENU),
    ActionEntry(ActionIds.SPEED_DOWN, Placement.MENU),
)

fun actionLabelRes(id: String): Int = when (id) {
    ActionIds.AUDIO_ONLY -> R.string.act_audio_only
    ActionIds.COPY_LINK -> R.string.act_copy_link
    ActionIds.SHARE_LINK -> R.string.act_share_link
    ActionIds.OPEN_BROWSER -> R.string.act_open_browser
    ActionIds.COPY_TITLE -> R.string.act_copy_title
    ActionIds.MORE_CHANNEL -> R.string.act_more_channel
    ActionIds.PLAY_PAUSE -> R.string.act_play_pause
    ActionIds.BACK_10 -> R.string.back_10
    ActionIds.FORWARD_10 -> R.string.forward_10
    ActionIds.SPEED_UP -> R.string.act_speed_up
    else -> R.string.act_speed_down
}

/** True while TalkBack (or another touch-exploration screen reader) is on. */
@Composable
fun rememberScreenReaderActive(): Boolean {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager }
    var active by remember { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { active = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return active
}

/**
 * The entries of TalkBack's actions menu for one item.
 * Direct mode: one entry per action. Grouped mode: one entry "Actions" that opens a list.
 */
fun buildCustomActions(
    menuIds: List<String>,
    grouped: Boolean,
    groupLabel: String,
    labelOf: (String) -> String,
    onRun: (String) -> Unit,
    onOpenGroup: () -> Unit,
): List<CustomAccessibilityAction> = when {
    menuIds.isEmpty() -> emptyList()
    grouped -> listOf(CustomAccessibilityAction(groupLabel) { onOpenGroup(); true })
    else -> menuIds.map { id -> CustomAccessibilityAction(labelOf(id)) { onRun(id); true } }
}

/** The second level of grouped mode: all actions of one item in a plain list. */
@Composable
fun ActionListDialog(ids: List<String>, labelOf: (String) -> String, onRun: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.actions_menu_title)) },
        text = {
            Column {
                ids.forEach { id ->
                    TextButton(
                        onClick = {
                            onDismiss()
                            onRun(id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(labelOf(id)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Visible buttons next to an item (actions that are not in TalkBack's menu). */
@Composable
fun ActionButtonRow(ids: List<String>, labelOf: (String) -> String, onRun: (String) -> Unit, modifier: Modifier = Modifier) {
    if (ids.isEmpty()) return
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ids.forEach { id -> OutlinedButton(onClick = { onRun(id) }) { Text(labelOf(id)) } }
    }
}

// ---- Things the actions do ----------------------------------------------------------------

fun copyText(context: Context, label: String, text: String, toastRes: Int) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
}

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    try {
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        // No app can share text.
    }
}

fun openInBrowser(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        // No browser installed.
    }
}
