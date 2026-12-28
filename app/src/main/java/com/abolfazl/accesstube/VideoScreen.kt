package com.abolfazl.accesstube

import android.view.SurfaceView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import com.abolfazl.accesstube.data.YouTubeRepository
import com.abolfazl.accesstube.data.runAsync
import com.abolfazl.accesstube.player.Options
import com.abolfazl.accesstube.player.PlayerController
import com.abolfazl.accesstube.player.QualityChoice
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType

private sealed interface Loaded {
    data object Loading : Loaded
    data class Failed(val message: String) : Loaded
    data class Ready(val info: StreamInfo, val choices: List<QualityChoice>) : Loaded
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoScreen(url: String, controller: PlayerController) {
    var loaded by remember(url) { mutableStateOf<Loaded>(Loaded.Loading) }
    var selectedId by remember(url) { mutableStateOf<String?>(null) }
    var reload by remember(url) { mutableStateOf(0) }
    val audioOnlyLabel = stringResource(R.string.audio_only)

    // Load the stream details, then start playing the default quality.
    androidx.compose.runtime.LaunchedEffect(url, reload) {
        loaded = Loaded.Loading
        controller.stop()
        runAsync({ YouTubeRepository.streamInfo(url) }) { result ->
            result.onSuccess { info ->
                val live = info.streamType != StreamType.VIDEO_STREAM && info.streamType != StreamType.AUDIO_STREAM
                val choices = Options.build(info, audioOnlyLabel)
                val first = Options.defaultChoice(choices)
                if (live) {
                    loaded = Loaded.Failed("unsupported_live")
                } else if (first == null) {
                    loaded = Loaded.Failed("no_streams")
                } else {
                    loaded = Loaded.Ready(info, choices)
                    selectedId = first.id
                    controller.play(first.option, info.duration)
                }
            }.onFailure { loaded = Loaded.Failed(it.message ?: it.javaClass.simpleName) }
        }
    }
    DisposableEffect(url) { onDispose { controller.stop() } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        when (val state = loaded) {
            Loaded.Loading -> Text(stringResource(R.string.loading), Modifier.padding(16.dp))

            is Loaded.Failed -> {
                val text = when (state.message) {
                    "unsupported_live" -> stringResource(R.string.live_unsupported)
                    "no_streams" -> stringResource(R.string.no_streams)
                    else -> stringResource(R.string.error_prefix, state.message)
                }
                Text(text, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                Button(onClick = { reload++ }, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.retry))
                }
            }

            is Loaded.Ready -> ReadyContent(state, selectedId, controller) { choice ->
                Usage.mark("quality")
                if (choice.id == "audio") Usage.mark("audio_only")
                selectedId = choice.id
                controller.play(choice.option, state.info.duration, controller.positionMs)
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ReadyContent(
    state: Loaded.Ready,
    selectedId: String?,
    controller: PlayerController,
    onQuality: (QualityChoice) -> Unit,
) {
    val info = state.info
    val audioOnly = selectedId == "audio"

    if (!audioOnly) {
        AndroidView(
            factory = { context -> SurfaceView(context).also { controller.attachSurface(it) } },
            onRelease = { controller.detachSurface(it) },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(controller.videoAspect)
                // The picture has nothing for a screen reader to read.
                .clearAndSetSemantics { },
        )
    }

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(info.name, style = MaterialTheme.typography.titleLarge)
        Text(
            info.uploaderName ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    controller.errorMessage?.let {
        Text(
            stringResource(R.string.error_prefix, it),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }

    // Seek bar: read as "1:20 of 5:00" by screen readers.
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    val duration = controller.durationMs
    val shown = if (dragging) dragValue else if (duration > 0) controller.positionMs.toFloat() / duration else 0f
    val timeText = stringResource(
        R.string.time_of,
        formatDuration((shown * duration / 1000).toLong()),
        formatDuration(duration / 1000),
    )
    Slider(
        value = shown.coerceIn(0f, 1f),
        onValueChange = {
            dragging = true
            dragValue = it
        },
        onValueChangeFinished = {
            controller.seekTo((dragValue * duration).toLong())
            dragging = false
        },
        enabled = duration > 0,
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .semantics { stateDescription = timeText },
    )

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = { controller.seekBy(-10_000) }) { Text(stringResource(R.string.back_10)) }
        Button(onClick = { controller.togglePlay() }) {
            Text(stringResource(if (controller.isPlaying) R.string.pause else R.string.play))
        }
        Button(onClick = { controller.seekBy(10_000) }) { Text(stringResource(R.string.forward_10)) }
    }
    if (controller.isBuffering) {
        Text(stringResource(R.string.buffering), Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    }

    SettingsChoice(
        title = stringResource(R.string.quality),
        options = state.choices.map { it.id to it.label },
        selected = selectedId ?: "",
        onSelect = { id -> state.choices.firstOrNull { it.id == id }?.let(onQuality) },
    )
    val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
    SettingsChoice(
        title = stringResource(R.string.speed),
        options = speeds.map { it.toString() to "${it}x" },
        selected = controller.speed.toString(),
        onSelect = {
            Usage.mark("speed")
            controller.setPlaybackSpeed(it.toFloat())
        },
    )

    val description = info.description?.content().orEmpty()
    if (description.isNotBlank()) {
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
    }
}
