package com.youtubly.app.domain.repository

import com.youtubly.app.domain.model.Video

data class SearchPage(val videos: List<Video>, val next: Any?)

interface SearchRepository {
    suspend fun search(query: String): Result<List<Video>>
    /** Results with paging: [next] is an opaque handle for the page after [videos], null on the last one. */
    suspend fun searchPage(query: String, next: Any? = null): Result<SearchPage>
    suspend fun suggestions(query: String): Result<List<String>>
}
