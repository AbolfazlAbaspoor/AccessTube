package com.abolfazl.accesstube.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/** Owns the ExoPlayer and exposes its state to Compose. */
@UnstableApi
class PlayerController(context: Context) {
    private val sources = MediaSources()
    private val handler = Handler(Looper.getMainLooper())

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    var isPlaying by mutableStateOf(false); private set
    var isBuffering by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set
    var durationMs by mutableLongStateOf(0L); private set
    var speed by mutableFloatStateOf(1f); private set
    var videoAspect by mutableFloatStateOf(16f / 9f); private set
    var errorMessage by mutableStateOf<String?>(null); private set
    var hasMedia by mutableStateOf(false); private set

    private val ticker = object : Runnable {
        override fun run() {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            val d = player.duration
            durationMs = if (d == C.TIME_UNSET) 0L else d
            handler.postDelayed(this, 500)
        }
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@PlayerController.isPlaying = isPlaying
        }

        override fun onPlaybackStateChanged(state: Int) {
            isBuffering = state == Player.STATE_BUFFERING
        }

        override fun onVideoSizeChanged(size: VideoSize) {
            if (size.width > 0 && size.height > 0) {
                videoAspect = size.width * size.pixelWidthHeightRatio / size.height
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            errorMessage = error.errorCodeName + (error.message?.let { ": $it" } ?: "")
        }
    }

    init {
        player.addListener(listener)
        handler.post(ticker)
    }

    fun attachSurface(view: SurfaceView) = player.setVideoSurfaceView(view)

    fun detachSurface(view: SurfaceView) = player.clearVideoSurfaceView(view)

    /** Starts [option]. When switching quality, pass the old position to continue from there. */
    fun play(option: PlaybackOption, durationSeconds: Long, startPositionMs: Long = 0L) {
        errorMessage = null
        val source = try {
            sources.build(option, durationSeconds)
        } catch (e: Exception) {
            // For example when the Extractor cannot build a manifest. Show it instead of crashing.
            errorMessage = e.message ?: e.javaClass.simpleName
            return
        }
        player.setMediaSource(source, startPositionMs)
        player.prepare()
        player.playWhenReady = true
        hasMedia = true
    }

    fun togglePlay() {
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.playWhenReady = !player.playWhenReady
    }

    fun seekTo(ms: Long) {
        player.seekTo(ms.coerceIn(0L, if (durationMs > 0) durationMs else Long.MAX_VALUE))
        positionMs = player.currentPosition
    }

    fun seekBy(deltaMs: Long) = seekTo(player.currentPosition + deltaMs)

    // Not named setSpeed: the property "speed" already has a JVM method setSpeed(float).
    fun setPlaybackSpeed(value: Float) {
        speed = value
        player.playbackParameters = PlaybackParameters(value)
    }

    fun stop() {
        player.stop()
        player.clearMediaItems()
        hasMedia = false
        isPlaying = false
        positionMs = 0L
        durationMs = 0L
    }

    fun release() {
        handler.removeCallbacks(ticker)
        player.removeListener(listener)
        player.release()
    }
}
