package com.abolfazl.accesstube

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.abolfazl.accesstube.data.SearchPage
import com.abolfazl.accesstube.data.VideoItem
import com.abolfazl.accesstube.settings.AppSettings
import com.abolfazl.accesstube.data.YouTubeRepository
import com.abolfazl.accesstube.data.runAsync
import java.text.NumberFormat

/** Search state lives outside the screen so it survives going to the player and back. */
class SearchState {
    var query by mutableStateOf("")
    val items = mutableStateListOf<VideoItem>()
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var searched by mutableStateOf(false); private set
    private var page: SearchPage? = null

    val canLoadMore: Boolean get() = page?.nextPage != null

    fun search() {
        val q = query.trim()
        if (q.isEmpty() || loading) return
        loading = true
        error = null
        runAsync({ YouTubeRepository.search(q) }) { result ->
            loading = false
            searched = true
            result.onSuccess {
                Usage.mark("search")
                page = it
                items.clear()
                items.addAll(it.items)
            }.onFailure { error = it.message ?: it.javaClass.simpleName }
        }
    }

    fun loadMore() {
        val current = page ?: return
        if (loading || current.nextPage == null) return
        loading = true
        error = null
        runAsync({ YouTubeRepository.searchMore(current) }) { result ->
            loading = false
            result.onSuccess {
                page = it
                items.addAll(it.items)
            }.onFailure { error = it.message ?: it.javaClass.simpleName }
        }
    }
}

fun formatDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

@Composable
fun SearchScreen(state: SearchState, settings: AppSettings, onOpen: (url: String, audioOnly: Boolean) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { state.query = it },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { state.search() }),
            )
            Button(onClick = { state.search() }, enabled = !state.loading) {
                Text(stringResource(R.string.search_button))
            }
        }

        val error = state.error
        if (error != null) {
            Text(
                stringResource(R.string.error_prefix, error),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (state.loading) {
            Text(stringResource(R.string.loading), Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (state.searched && !state.loading && error == null && state.items.isEmpty()) {
            Text(stringResource(R.string.no_results), Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }

        LazyColumn(Modifier.fillMaxSize()) {
            items(state.items) { video -> VideoRow(video, state, settings, onOpen) }
            if (state.canLoadMore && !state.loading) {
                item {
                    Button(
                        onClick = { state.loadMore() },
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    ) { Text(stringResource(R.string.load_more)) }
                }
            }
        }
    }
}

/**
 * One result. Tapping opens it. Its other actions are in TalkBack's actions menu, or as buttons
 * below it, or hidden, exactly as the person arranged them in Settings > Actions.
 */
@Composable
private fun VideoRow(
    video: VideoItem,
    state: SearchState,
    settings: AppSettings,
    onOpen: (url: String, audioOnly: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val views = if (video.viewCount >= 0) {
        stringResource(R.string.views_fmt, NumberFormat.getInstance().format(video.viewCount))
    } else {
        ""
    }
    val details = listOf(video.uploader, formatDuration(video.durationSeconds), views)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

    val readerOn = rememberScreenReaderActive()
    val layout = ActionConfig.decode(settings.listActions.value, LIST_ACTION_DEFAULTS)
        .resolve(readerOn, settings.buttonsWithoutReader.value)

    fun labelOf(id: String): String = context.getString(actionLabelRes(id))

    fun runAction(id: String) {
        when (id) {
            ActionIds.AUDIO_ONLY -> onOpen(video.url, true)
            ActionIds.COPY_LINK -> copyText(context, "link", video.url, R.string.toast_link_copied)
            ActionIds.SHARE_LINK -> shareText(context, video.url)
            ActionIds.OPEN_BROWSER -> openInBrowser(context, video.url)
            ActionIds.COPY_TITLE -> copyText(context, "title", video.title, R.string.toast_title_copied)
            ActionIds.MORE_CHANNEL -> if (video.uploader.isNotBlank()) {
                state.query = video.uploader
                state.search()
            }
        }
    }

    var groupOpen by remember { mutableStateOf(false) }
    val customActions = buildCustomActions(
        menuIds = layout.menu,
        grouped = settings.actionsMode.value == "grouped",
        groupLabel = stringResource(R.string.actions_menu_title),
        labelOf = ::labelOf,
        onRun = ::runAction,
        onOpenGroup = { groupOpen = true },
    )

    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { onOpen(video.url, false) }
                .semantics(mergeDescendants = true) {
                    contentDescription = "${video.title}. $details"
                    this.customActions = customActions
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(video.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Actions that are not in TalkBack's menu are buttons of their own, outside the merged item.
        ActionButtonRow(layout.buttons, ::labelOf, ::runAction)
    }

    if (groupOpen) {
        ActionListDialog(layout.menu, ::labelOf, ::runAction) { groupOpen = false }
    }
}
