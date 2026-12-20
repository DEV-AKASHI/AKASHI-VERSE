package com.akashiverse.core.testing.fake

import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.MediaType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Fake simple para tests de ViewModels. Sin red, sin base de datos. */
class FakeCatalogRepository(
    sections: List<CatalogSection> = emptyList(),
) : CatalogRepository {

    private val home = MutableStateFlow(sections)

    var searchResult: List<MediaItem> = emptyList()
    var searchFailure: Throwable? = null
    var searchDelayMs: Long = 0L
    val searchCalls: MutableList<String> = mutableListOf()

    var detailResult: Result<MediaDetail>? = null
    var refreshFailure: Throwable? = null
    var streamsResult: List<StreamSource> = emptyList()
    var streamsFailure: Throwable? = null
    var previewResult: String? = null

    override suspend fun previewUrl(title: String, type: MediaType, year: Int?): String? = previewResult

    override fun observeHome(): Flow<List<CatalogSection>> = home

    override suspend fun refreshHome(): Result<List<CatalogSection>> =
        refreshFailure?.let { Result.failure(it) } ?: Result.success(home.value)

    override suspend fun search(query: String, page: Int): Result<List<MediaItem>> {
        searchCalls += query
        if (searchDelayMs > 0) delay(searchDelayMs)
        searchFailure?.let { return Result.failure(it) }
        return Result.success(searchResult.filter { it.title.contains(query, ignoreCase = true) })
    }

    override suspend fun detail(mediaId: String): Result<MediaDetail> =
        detailResult ?: Result.failure(NoSuchElementException(mediaId))

    override suspend fun streams(episodeIdOrMediaId: String): Result<List<StreamSource>> =
        streamsFailure?.let { Result.failure(it) } ?: Result.success(streamsResult)
}
