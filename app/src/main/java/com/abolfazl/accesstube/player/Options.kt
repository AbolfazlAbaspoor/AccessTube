package com.abolfazl.accesstube.player

import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.VideoStream

/** A choice shown in the quality picker. [id] is stable text so it can be used as a list value. */
data class QualityChoice(val id: String, val label: String, val option: PlaybackOption)

object Options {
    const val DEFAULT_HEIGHT = 720

    /** Best audio stream. M4A is preferred because it merges cleanly with MP4 video. */
    fun bestAudio(info: StreamInfo): AudioStream? {
        val all = info.audioStreams
        val m4a = all.filter { it.format == MediaFormat.M4A }
        return (m4a.ifEmpty { all }).maxByOrNull { it.averageBitrate }
    }

    /** One entry per resolution (highest first), then "Audio only". */
    fun build(info: StreamInfo, audioOnlyLabel: String): List<QualityChoice> {
        val audio = bestAudio(info)
        val byHeight = LinkedHashMap<Int, VideoStream>()

        val candidates = (info.videoOnlyStreams + info.videoStreams)
            // Video-only streams need an audio stream to be played.
            .filter { !it.isVideoOnly() || audio != null }
            .sortedWith(compareByDescending<VideoStream> { it.height }.thenByDescending { it.fps })

        for (stream in candidates) {
            val current = byHeight[stream.height]
            // Prefer MP4 (H.264): it plays on every device. Other formats are the fallback.
            if (current == null || (current.format != MediaFormat.MPEG_4 && stream.format == MediaFormat.MPEG_4)) {
                byHeight[stream.height] = stream
            }
        }

        val choices = byHeight.values.map { video ->
            val fps = if (video.fps > 30) video.fps.toString() else ""
            QualityChoice(
                id = "v${video.itag}",
                label = "${video.height}p$fps",
                option = PlaybackOption.Video(video, if (video.isVideoOnly()) audio else null),
            )
        }.toMutableList()

        if (audio != null) {
            choices += QualityChoice("audio", audioOnlyLabel, PlaybackOption.AudioOnly(audio))
        }
        return choices
    }

    /** Highest quality that is not above [DEFAULT_HEIGHT]; otherwise the lowest available. */
    fun defaultChoice(choices: List<QualityChoice>): QualityChoice? {
        val videos = choices.filter { it.option is PlaybackOption.Video }
        val fit = videos.firstOrNull { (it.option as PlaybackOption.Video).video.height <= DEFAULT_HEIGHT }
        return fit ?: videos.lastOrNull() ?: choices.firstOrNull()
    }
}
