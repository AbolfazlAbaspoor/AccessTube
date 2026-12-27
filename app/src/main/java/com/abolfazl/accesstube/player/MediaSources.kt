package com.abolfazl.accesstube.player

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import org.schabi.newpipe.extractor.services.youtube.dashmanifestcreators.YoutubeOtfDashManifestCreator
import org.schabi.newpipe.extractor.services.youtube.dashmanifestcreators.YoutubeProgressiveDashManifestCreator
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.VideoStream
import java.io.ByteArrayInputStream

/** What the user chose to play. */
sealed interface PlaybackOption {
    data class AudioOnly(val audio: AudioStream) : PlaybackOption
    data class Video(val video: VideoStream, val audio: AudioStream?) : PlaybackOption
}

/**
 * Builds Media3 media sources for YouTube streams, following the same rules as the NewPipe app:
 * muxed streams are played progressively; separate video/audio streams go through a DASH manifest
 * created by the Extractor and are merged; YouTube needs [YoutubeHttpDataSource] for all of them.
 */
@UnstableApi
class MediaSources {
    private val progressiveFactory = YoutubeHttpDataSource.Factory()
        .setRangeParameterEnabled(false)
        .setRnParameterEnabled(true)
    private val dashFactory = YoutubeHttpDataSource.Factory()
        .setRangeParameterEnabled(true)
        .setRnParameterEnabled(true)
    private val hlsFactory = YoutubeHttpDataSource.Factory()
        .setRangeParameterEnabled(false)
        .setRnParameterEnabled(false)

    fun build(option: PlaybackOption, durationSeconds: Long): MediaSource = when (option) {
        is PlaybackOption.AudioOnly -> single(option.audio, durationSeconds)
        is PlaybackOption.Video -> {
            val video = single(option.video, durationSeconds)
            if (!option.video.isVideoOnly() || option.audio == null) {
                video
            } else {
                MergingMediaSource(video, single(option.audio, durationSeconds))
            }
        }
    }

    private fun single(stream: Stream, durationSeconds: Long): MediaSource {
        val url = stream.content
        // YouTube streams always carry an itag. Streams of other services may not, so it can be null.
        val itag = stream.itagItem
        return when (stream.deliveryMethod) {
            DeliveryMethod.HLS ->
                HlsMediaSource.Factory(hlsFactory).createMediaSource(MediaItem.fromUri(url))

            DeliveryMethod.DASH -> {
                if (itag != null) {
                    // YouTube "OTF" stream: the Extractor builds a DASH manifest from the stream address.
                    dash(YoutubeOtfDashManifestCreator.fromOtfStreamingUrl(url, itag, durationSeconds), stream)
                } else {
                    // Without an itag nothing can be built: the content is already a DASH manifest,
                    // either its address or its text.
                    if (stream.isUrl) {
                        DashMediaSource.Factory(dashFactory).createMediaSource(MediaItem.fromUri(url))
                    } else {
                        dash(url, stream)
                    }
                }
            }

            else -> {
                // PROGRESSIVE_HTTP. Muxed video+audio streams, and streams without an itag
                // (no manifest can be built for them), are played as they are.
                val muxed = stream is VideoStream && !stream.isVideoOnly()
                if (muxed || itag == null) {
                    progressive(url)
                } else {
                    try {
                        val manifest =
                            YoutubeProgressiveDashManifestCreator.fromProgressiveStreamingUrl(url, itag, durationSeconds)
                        dash(manifest, stream)
                    } catch (_: Exception) {
                        // Same fallback as NewPipe: plain progressive playback.
                        progressive(url)
                    }
                }
            }
        }
    }

    private fun progressive(url: String): MediaSource =
        ProgressiveMediaSource.Factory(progressiveFactory).createMediaSource(MediaItem.fromUri(url))

    private fun dash(manifestText: String, stream: Stream): MediaSource {
        val uri = Uri.parse(stream.manifestUrl ?: "")
        val manifest = DashManifestParser().parse(uri, ByteArrayInputStream(manifestText.toByteArray(Charsets.UTF_8)))
        return DashMediaSource.Factory(DefaultDashChunkSource.Factory(dashFactory), dashFactory)
            .createMediaSource(manifest, MediaItem.fromUri(uri))
    }
}
