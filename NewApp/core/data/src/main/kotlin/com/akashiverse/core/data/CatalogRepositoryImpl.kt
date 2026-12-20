package com.akashiverse.core.data

import com.akashiverse.core.data.di.ProviderBootstrap
import com.akashiverse.core.database.CatalogDao
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.StreamSource
import com.akashiverse.providers.explore.ExploreIds
import com.akashiverse.providers.explore.ExploreProvider
import com.akashiverse.providers.peliapi.PeliapiProvider
import com.akashiverse.providers.registry.ProviderRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogRepositoryImpl @Inject constructor(
    private val registry: ProviderRegistry,
    private val catalogDao: CatalogDao,
    private val exploreProvider: ExploreProvider,
    private val settingsRepository: SettingsRepository,
    private val providerBootstrap: ProviderBootstrap,
) : CatalogRepository {

    @Volatile
    private var lastHomeRefreshMs: Long = 0L

    override fun observeHome(): Flow<List<CatalogSection>> =
        catalogDao.observeAll().map(EntityMappers::sections)

    override suspend fun refreshHome(): Result<List<CatalogSection>> = try {
        providerBootstrap.awaitReady()
        val result = withAutoRecovery { registry.homeCatalog() }
        if (result.isSuccess) {
            val sections = result.getOrThrow()
            catalogDao.replaceAll(EntityMappers.catalogCache(sections))
            lastHomeRefreshMs = System.currentTimeMillis()
        }
        result
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Throwable) {
        Result.failure(error)
    }

    override suspend fun refreshHomeIfStale(maxAgeMs: Long): Result<List<CatalogSection>> {
        val elapsed = System.currentTimeMillis() - lastHomeRefreshMs
        if (lastHomeRefreshMs > 0L && elapsed < maxAgeMs) {
            val cached = EntityMappers.sections(catalogDao.observeAll().first())
            if (cached.isNotEmpty()) return Result.success(cached)
        }
        return refreshHome()
    }

    override suspend fun search(query: String, page: Int): Result<List<MediaItem>> {
        providerBootstrap.awaitReady()
        return withAutoRecovery { registry.search(query, page) }
    }

    override suspend fun discover(
        type: MediaType?,
        genre: String?,
        year: Int?,
        sort: String?,
        page: Int,
    ): Result<List<MediaItem>> {
        providerBootstrap.awaitReady()
        return withAutoRecovery { registry.discover(type, genre, year, sort, page) }
    }

    override suspend fun uhd4k(query: String?): Result<List<MediaItem>> {
        providerBootstrap.awaitReady()
        return withAutoRecovery {
            val peliapi = registry.activeProvider() as? PeliapiProvider
                ?: return@withAutoRecovery Result.success(emptyList())
            peliapi.getUhd4kItems(query)
        }
    }

    override suspend fun detail(mediaId: String): Result<MediaDetail> {
        if (ExploreIds.isExploreId(mediaId)) {
            if (!settingsRepository.exploreEnabled.first()) {
                return Result.failure(IllegalStateException("Explorar está desactivado"))
            }
            return exploreProvider.getDetail(mediaId)
        }
        val result = withAutoRecovery { registry.getDetail(mediaId) }
        if (result.isSuccess) {
            val detail = result.getOrThrow()
            detail.year?.takeIf { it in 1870..2100 }?.let { catalogDao.updateReleaseYear(detail.id, it) }
            if (detail.posterUrl.isNullOrBlank()) {
                val cachedPoster = runCatching {
                    catalogDao.observeAll().first()
                        .firstOrNull { it.mediaId == mediaId && !it.posterUrl.isNullOrBlank() }
                        ?.posterUrl
                }.getOrNull()
                if (!cachedPoster.isNullOrBlank()) {
                    return Result.success(
                        detail.copy(
                            posterUrl = cachedPoster,
                            backdropUrl = detail.backdropUrl ?: cachedPoster,
                        ),
                    )
                }
            }
        }
        return result
    }

    override suspend fun streams(episodeIdOrMediaId: String): Result<List<StreamSource>> {
        if (ExploreIds.isExploreId(episodeIdOrMediaId)) {
            if (!settingsRepository.exploreEnabled.first()) {
                return Result.failure(IllegalStateException("Explorar está desactivado"))
            }
            return exploreProvider.getStreamSources(episodeIdOrMediaId)
        }
        val result = withAutoRecovery { registry.getStreamSources(episodeIdOrMediaId) }
        if (result.isFailure) return result
        val sources = result.getOrThrow()
        if (sources.size <= 1) return result

        val prefs = settingsRepository.playbackPreferences.first()
        val mediaType = when {
            episodeIdOrMediaId.contains(":anime:", ignoreCase = true) -> MediaType.ANIME
            episodeIdOrMediaId.contains(":series:", ignoreCase = true) -> MediaType.SERIES
            episodeIdOrMediaId.contains(":movie:", ignoreCase = true) -> MediaType.MOVIE
            else -> null
        }
        val preferredLang = prefs.audioLanguageFor(mediaType)?.lowercase()
        val targetMaxHeight = prefs.preferredQuality.maxHeightPx

        val prioritized = sources.sortedWith(
            compareByDescending<StreamSource> { source ->
                languageScore(source.language ?: source.quality, preferredLang, prefs.catalogRegion.name)
            }.thenByDescending { source ->
                qualityScore(source.quality, targetMaxHeight)
            },
        )
        return Result.success(prioritized)
    }

    override suspend fun previewUrl(title: String, type: MediaType, year: Int?): String? {
        providerBootstrap.awaitReady()
        return registry.resolvePreviewUrl(title, type, year)
    }

    private fun languageScore(label: String?, preferredLang: String?, regionName: String): Int {
        val text = label?.lowercase().orEmpty()
        if (text.isBlank()) return 0
        return when (preferredLang) {
            "es" -> when {
                regionName == "SPAIN" && (text.contains("castellano") || text.contains("esp")) -> 3
                text.contains("latino") || text.contains("lat") -> 3
                text.contains("español") || text.contains("castellano") -> 2
                else -> 0
            }
            "ja" -> if (text.contains("sub") || text.contains("japon") || text.contains("vose")) 3 else 0
            "en" -> if (text.contains("ingl") || text.contains("eng") || text.contains("sub")) 3 else 0
            else -> 0
        }
    }

    private fun qualityScore(label: String?, maxHeight: Int?): Int {
        val text = label?.lowercase().orEmpty()
        val height = when {
            text.contains("2160") || text.contains("4k") -> 2160
            text.contains("1440") || text.contains("2k") -> 1440
            text.contains("1080") -> 1080
            text.contains("720") -> 720
            text.contains("480") -> 480
            text.contains("360") -> 360
            else -> return 1
        }
        return if (maxHeight == null) {
            height
        } else if (height <= maxHeight) {
            10_000 + height
        } else {
            -height
        }
    }

    private suspend fun <T> withAutoRecovery(block: suspend () -> Result<T>): Result<T> {
        val first = block()
        if (first.isSuccess) return first
        if (!providerBootstrap.tryRecoverEndpoint()) return first
        return block()
    }
}
