package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.ExploreFeed
import com.akashiverse.core.model.MediaItem

/** Catálogo aislado para la sección opcional «Explorar». */
interface ExploreRepository {
    suspend fun getCatalog(
        feed: ExploreFeed = ExploreFeed.BEST,
        page: Int = 1,
        providerId: String? = null,
    ): Result<List<CatalogSection>>

    suspend fun search(
        query: String,
        page: Int = 1,
        feed: ExploreFeed = ExploreFeed.BEST,
        providerId: String? = null,
    ): Result<List<MediaItem>>

    suspend fun getRecommendations(
        mediaId: String,
        genres: List<String>,
        title: String,
        limit: Int = 16,
    ): Result<List<MediaItem>>
}
