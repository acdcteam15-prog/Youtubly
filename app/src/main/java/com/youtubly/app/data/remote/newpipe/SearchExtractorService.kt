package com.youtubly.app.data.remote.newpipe

import org.schabi.newpipe.extractor.Page
import com.youtubly.app.domain.model.Video
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import javax.inject.Inject

class SearchExtractorService @Inject constructor(
    private val streamingService: StreamingService
) {
    fun search(query: String): List<Video> {
        val handler = streamingService.searchQHFactory.fromQuery(query)
        val info = SearchInfo.getInfo(streamingService, handler)
        return info.relatedItems.filterIsInstance<StreamInfoItem>().toVideosWithoutShorts()
    }

    /** One page of results; [next] is null on the last one. */
    fun searchPage(query: String, next: Page? = null): Pair<List<Video>, Page?> {
        val handler = streamingService.searchQHFactory.fromQuery(query)
        if (next == null) {
            val info = SearchInfo.getInfo(streamingService, handler)
            val page = info.nextPage?.takeIf { info.hasNextPage() }
            return info.relatedItems.filterIsInstance<StreamInfoItem>().toVideosWithoutShorts() to page
        }
        val more = SearchInfo.getMoreItems(streamingService, handler, next)
        val page = more.nextPage?.takeIf { more.hasNextPage() }
        return more.items.filterIsInstance<StreamInfoItem>().toVideosWithoutShorts() to page
    }

    fun suggestions(query: String): List<String> =
        streamingService.suggestionExtractor.suggestionList(query)
}
