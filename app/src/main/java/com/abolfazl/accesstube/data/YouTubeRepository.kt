package com.abolfazl.accesstube.data

import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.Locale

data class VideoItem(
    val title: String,
    val url: String,
    val uploader: String,
    val durationSeconds: Long,
    val viewCount: Long,
)

/** One page of search results plus what is needed to ask for the next page. */
class SearchPage(
    val items: List<VideoItem>,
    val handler: SearchQueryHandler,
    val nextPage: Page?,
)

/** Blocking calls: always run them with [runAsync]. */
object YouTubeRepository {
    private var initialized = false

    @Synchronized
    private fun ensureInit() {
        if (!initialized) {
            NewPipe.init(AppDownloader(), Localization.fromLocale(Locale.getDefault()))
            initialized = true
        }
    }

    fun search(query: String): SearchPage {
        ensureInit()
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(
            query,
            listOf(YoutubeSearchQueryHandlerFactory.VIDEOS),
            "",
        )
        val info = SearchInfo.getInfo(service, handler)
        return SearchPage(toVideos(info.relatedItems), handler, info.nextPage)
    }

    fun searchMore(previous: SearchPage): SearchPage {
        ensureInit()
        val next = previous.nextPage ?: return SearchPage(emptyList(), previous.handler, null)
        val page = SearchInfo.getMoreItems(ServiceList.YouTube, previous.handler, next)
        return SearchPage(toVideos(page.items), previous.handler, page.nextPage)
    }

    fun streamInfo(url: String): StreamInfo {
        ensureInit()
        return StreamInfo.getInfo(url)
    }

    private fun toVideos(items: List<InfoItem>): List<VideoItem> =
        items.filterIsInstance<StreamInfoItem>().map {
            VideoItem(
                title = it.name,
                url = it.url,
                uploader = it.uploaderName ?: "",
                durationSeconds = it.duration,
                viewCount = it.viewCount,
            )
        }
}
