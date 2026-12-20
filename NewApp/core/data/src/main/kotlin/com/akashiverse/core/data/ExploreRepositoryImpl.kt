package com.akashiverse.core.data

import com.akashiverse.core.domain.repository.ExploreRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.ExploreFeed
import com.akashiverse.core.model.MediaItem
import com.akashiverse.providers.explore.ExploreProvider
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExploreRepositoryImpl @Inject constructor(
    private val exploreProvider: ExploreProvider,
    private val settingsRepository: SettingsRepository,
) : ExploreRepository {

    override suspend fun getCatalog(
        feed: ExploreFeed,
        page: Int,
        providerId: String?,
    ): Result<List<CatalogSection>> {
        if (!settingsRepository.exploreEnabled.first()) {
            return Result.failure(IllegalStateException("Explorar está desactivado"))
        }
        return exploreProvider.getCatalog(feed = feed, page = page, providerId = providerId)
    }

    override suspend fun search(
        query: String,
        page: Int,
        feed: ExploreFeed,
        providerId: String?,
    ): Result<List<MediaItem>> {
        if (!settingsRepository.exploreEnabled.first()) {
            return Result.failure(IllegalStateException("Explorar está desactivado"))
        }
        return exploreProvider.search(query = query, page = page, feed = feed, providerId = providerId)
    }

    override suspend fun getRecommendations(
        mediaId: String,
        genres: List<String>,
        title: String,
        limit: Int,
    ): Result<List<MediaItem>> {
        if (!settingsRepository.exploreEnabled.first()) {
            return Result.failure(IllegalStateException("Explorar está desactivado"))
        }
        return exploreProvider.getRecommendations(
            mediaId = mediaId,
            genres = genres,
            title = title,
            limit = limit,
        )
    }
}
