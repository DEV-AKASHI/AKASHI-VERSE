package com.akashiverse.feature.home.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.recommendationKey
import com.akashiverse.core.domain.usecase.GetHomeCatalogUseCase
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Inicio: catálogo cacheado + «Continuar viendo». El refresco es explícito y no bloquea la
 * lectura de la caché, de modo que la TV pinta algo desde el primer frame.
 */
@HiltViewModel
class HomeViewModel private constructor(
    private val getHomeCatalog: GetHomeCatalogUseCase,
    private val libraryRepository: LibraryRepository,
    private val catalogRepository: CatalogRepository?,
    private val settingsRepository: SettingsRepository?,
    computeDispatcher: CoroutineDispatcher?,
) : ViewModel() {

    @Inject
    constructor(
        getHomeCatalog: GetHomeCatalogUseCase,
        libraryRepository: LibraryRepository,
        catalogRepository: CatalogRepository?,
        settingsRepository: SettingsRepository? = null,
    ) : this(getHomeCatalog, libraryRepository, catalogRepository, settingsRepository, Dispatchers.Default)

    constructor(
        getHomeCatalog: GetHomeCatalogUseCase,
        libraryRepository: LibraryRepository,
    ) : this(getHomeCatalog, libraryRepository, null, null, null)

    internal constructor(
        getHomeCatalog: GetHomeCatalogUseCase,
        libraryRepository: LibraryRepository,
        catalogRepository: CatalogRepository?,
        settingsRepository: SettingsRepository?,
        computeDispatcher: CoroutineDispatcher?,
        @Suppress("UNUSED_PARAMETER") forTest: Boolean,
    ) : this(getHomeCatalog, libraryRepository, catalogRepository, settingsRepository, computeDispatcher)

    private val refreshState = MutableStateFlow(RefreshState())
    private val filterState = MutableStateFlow(HomeFilterState())
    private val resolvedContinueMeta = MutableStateFlow<Map<String, MediaItem>>(emptyMap())
    private val verifiedRelated = MutableStateFlow<Map<String, List<MediaItem>>>(emptyMap())
    private val resolvingIds = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val previewUrlCache = ConcurrentHashMap<String, String>()

    suspend fun resolvePreview(item: MediaItem): String? {
        item.previewUrl?.takeIf { it.isNotBlank() }?.let { return it }
        previewUrlCache[item.id]?.let { cached -> return cached.takeIf { it.isNotEmpty() } }
        val resolved = runCatching {
            catalogRepository?.previewUrl(item.title, item.type, item.year)
        }.getOrNull()
        previewUrlCache[item.id] = resolved.orEmpty()
        return resolved
    }

    val state: StateFlow<HomeUiState> = combine(
        getHomeCatalog(),
        libraryRepository.observeHistory(),
        libraryRepository.observeFavorites(),
        refreshState,
        filterState,
        resolvedContinueMeta,
        settingsRepository?.hiddenRecommendations ?: flowOf(emptySet<String>()),
        settingsRepository?.publicPlaybackPreferences ?: flowOf(com.akashiverse.core.model.PlaybackPreferences()),
        verifiedRelated,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val sections = values[0] as List<com.akashiverse.core.model.CatalogSection>
        @Suppress("UNCHECKED_CAST")
        val history = values[1] as List<com.akashiverse.core.model.WatchProgress>
        @Suppress("UNCHECKED_CAST")
        val favorites = values[2] as List<com.akashiverse.core.model.Favorite>
        val refreshUi = values[3] as RefreshState
        val activeFilter = values[4] as HomeFilterState
        @Suppress("UNCHECKED_CAST")
        val extraMeta = values[5] as Map<String, MediaItem>
        @Suppress("UNCHECKED_CAST")
        val hiddenRecommendations = values[6] as Set<String>

        val catalogSections = sections.filterNot { it.isEpisodeUpdates }
        val allItems = catalogSections.flatMap { it.items }
        val catalog = extraMeta + allItems.associateBy(MediaItem::id)
        val lastFinished = history.filter { !it.mediaId.startsWith("explore:") && it.durationMs > 0 && it.positionMs >= it.durationMs * 0.9 }
            .maxByOrNull { it.updatedAt }
        if (lastFinished != null) ensureContinueMetadata(lastFinished.mediaId)
        @Suppress("UNCHECKED_CAST")
        val related = (values[8] as Map<String, List<MediaItem>>)[lastFinished?.mediaId].orEmpty()
        val currentAndRecent = allItems
            .distinctBy { it.recommendationKey() }
            .sortedWith(
                compareByDescending<MediaItem> { it.year ?: 0 }
                    .thenByDescending { it.rating ?: 0.0 },
            )
        val freshestHeroItems = selectFreshHeroItems(
            allItems = allItems,
            rotationStep = refreshUi.heroRotationStep,
        )

        val watchedOrFavIds = history.map { it.mediaId }.toSet() + favorites.map { it.id }.toSet()
        val watchedOrFavKeys = watchedOrFavIds.mapNotNull { catalog[it]?.recommendationKey() }.toSet()
        val preferredTypeCounts = (
            history.mapNotNull { catalog[it.mediaId]?.type } +
                favorites.mapNotNull { catalog[it.id]?.type }
            ).groupingBy { it }.eachCount()

        val watchedFamilies = watchedOrFavIds.mapNotNull { catalog[it]?.discoveryFamilyKey() }.toSet()
        val recommendedCandidates = (related + currentAndRecent).filter {
            it.id !in watchedOrFavIds && it.recommendationKey() !in watchedOrFavKeys && it.discoveryFamilyKey() !in watchedFamilies &&
                it.id !in hiddenRecommendations && it.recommendationKey() !in hiddenRecommendations
        }
        val recommendedItems = diverseDiscovery(recommendedCandidates, preferredTypeCounts, RECOMMENDED_LIMIT)

        val topTenItems = currentAndRecent
            .sortedWith(
                compareByDescending<MediaItem> { it.rating ?: 0.0 }
                    .thenByDescending { it.year ?: 0 },
            )
            .take(10)
            .mapIndexed { index, item -> (index + 1) to item }

        val topTenIds = topTenItems.mapTo(HashSet()) { it.second.id }
        val topTenFamilies = topTenItems.mapTo(HashSet()) { it.second.discoveryFamilyKey() }
        val heroIds = freshestHeroItems.mapTo(HashSet()) { it.id }

        // Top del momento: mezcla éxitos actuales con títulos anteriores/clásicos que siguen siendo muy vistos.
        val currentYearThreshold = java.time.Year.now().value - 1
        val classicPopular = allItems
            .filter { it.year?.let { year -> year < currentYearThreshold } == true }
            .sortedWith(
                compareByDescending<MediaItem> { it.rating ?: 0.0 }
                    .thenByDescending { it.year ?: 0 },
            )
        val currentPopularExtra = currentAndRecent
            .filter { it.id !in topTenIds }
            .sortedWith(
                compareByDescending<MediaItem> { it.rating ?: 0.0 }
                    .thenByDescending { it.year ?: 0 },
            )
        val blendedTopOfMoment = buildList {
            val maxPairs = maxOf(classicPopular.size, currentPopularExtra.size)
            for (index in 0 until maxPairs) {
                if (index < classicPopular.size) add(classicPopular[index])
                if (index < currentPopularExtra.size) add(currentPopularExtra[index])
            }
            if (isEmpty()) {
                addAll(
                    allItems
                        .filter { it.id !in topTenIds }
                        .sortedByDescending { it.rating ?: 0.0 },
                )
            }
        }
            .distinctBy { it.discoveryFamilyKey() }
            .filter { candidate -> candidate.discoveryFamilyKey() !in topTenFamilies }
            .take(RECOMMENDED_LIMIT)

        val excludedMostViewedFamilies = HashSet<String>(
            topTenFamilies.size + blendedTopOfMoment.size + recommendedItems.size,
        ).apply {
            addAll(topTenFamilies)
            blendedTopOfMoment.forEach { add(it.discoveryFamilyKey()) }
            recommendedItems.forEach { add(it.discoveryFamilyKey()) }
        }
        val mostViewedItems = currentAndRecent
            .filter { candidate ->
                candidate.id !in heroIds && candidate.discoveryFamilyKey() !in excludedMostViewedFamilies
            }
            .sortedWith(
                compareByDescending<MediaItem> { it.rating ?: 0.0 }
                    .thenByDescending { it.year ?: 0 },
            )
            .take(RECOMMENDED_LIMIT)

        val genres = catalogSections
            .map { it.title.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        val filtered = if (activeFilter.isActive) {
            val base = catalogSections
                .filter { section ->
                    activeFilter.genre == null ||
                        section.title.equals(activeFilter.genre, ignoreCase = true)
                }
                .flatMap { it.items }
                .distinctBy { it.id }
                .filter { item ->
                    activeFilter.type == null || item.type == activeFilter.type
                }
            when (activeFilter.sortOrder) {
                HomeSortOrder.DEFAULT -> base
                HomeSortOrder.RECENT -> base.sortedByDescending { it.year ?: 0 }
                HomeSortOrder.TOP_RATED -> base.sortedByDescending { it.rating ?: 0.0 }
                HomeSortOrder.TITLE_ASC -> base.sortedBy { it.title.lowercase() }
            }
        } else {
            emptyList()
        }

        HomeUiState(
            playbackPreferences = values[7] as com.akashiverse.core.model.PlaybackPreferences,
            isLoading = refreshUi.isRefreshing && sections.isEmpty(),
            isRefreshing = refreshUi.isRefreshing && sections.isNotEmpty(),
            heroItems = if (freshestHeroItems.isNotEmpty()) freshestHeroItems else catalogSections.firstOrNull()?.items.orEmpty().take(HERO_LIMIT),
            sections = sections,
            continueWatching = history
                .filter { progress ->
                    progress.positionMs >= RESUME_MIN_MS &&
                        (progress.durationMs <= 0L || progress.positionMs < (progress.durationMs * RESUME_MAX_RATIO).toLong())
                }
                .map { progress ->
                    val item = catalog[progress.mediaId]
                    if (item == null) {
                        ensureContinueMetadata(progress.mediaId)
                    }
                    ContinueWatchingItem(
                        mediaId = progress.mediaId,
                        title = item?.title ?: readableTitleFromId(progress.mediaId),
                        posterUrl = item?.posterUrl ?: item?.backdropUrl,
                        progress = progress,
                    )
                }.take(CONTINUE_LIMIT),
            recommendedItems = recommendedItems,
            recommendationContextTitle = lastFinished?.takeIf { recommendedItems.any { item -> related.any { it.id == item.id } } }?.let { catalog[it.mediaId]?.title },
            topTenItems = topTenItems,
            topOfMomentItems = blendedTopOfMoment,
            mostViewedItems = mostViewedItems,
            filter = activeFilter,
            availableGenres = genres,
            filteredItems = filtered,
            error = refreshUi.error,
        )
    }.let { flow -> if (computeDispatcher != null) flow.flowOn(computeDispatcher) else flow }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = HomeUiState(),
    )

    init {
        refreshInternal(rotateHero = false)
    }

    /** Refresca el catálogo solo si la caché superó su tiempo de vida (TTL). */
    fun refreshIfStale() {
        if (refreshState.value.isRefreshing) return
        val nextStep = refreshState.value.heroRotationStep + 1
        refreshState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            try {
                val result = getHomeCatalog.refreshIfStale()
                refreshState.value = RefreshState(
                    isRefreshing = false,
                    error = result.exceptionOrNull()?.message,
                    heroRotationStep = if (result.isSuccess) nextStep else refreshState.value.heroRotationStep,
                )
            } finally {
                refreshState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    /** Refresca el catálogo; si falla la red se conserva lo cacheado y se expone el error. */
    fun refresh() = refreshInternal(rotateHero = true)

    private fun refreshInternal(rotateHero: Boolean) {
        if (refreshState.value.isRefreshing) return
        val nextStep = if (rotateHero) refreshState.value.heroRotationStep + 1 else refreshState.value.heroRotationStep
        refreshState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            val result = getHomeCatalog.refresh()
            refreshState.value = RefreshState(
                isRefreshing = false,
                error = result.exceptionOrNull()?.let { it.message ?: REFRESH_ERROR },
                heroRotationStep = if (result.isSuccess) nextStep else refreshState.value.heroRotationStep,
            )
        }
    }

    fun updateFilter(filter: HomeFilterState) {
        filterState.value = filter
    }

    fun clearFilters() {
        filterState.value = HomeFilterState()
    }

    fun dismissError() {
        refreshState.update { it.copy(error = null) }
    }

    fun removeContinueWatching(mediaId: String) {
        viewModelScope.launch {
            libraryRepository.removeProgress(mediaId)
        }
    }

    private fun ensureContinueMetadata(mediaId: String) {
        val repo = catalogRepository ?: return
        if (!resolvingIds.add(mediaId)) return
        viewModelScope.launch {
            repo.detail(mediaId).onSuccess { detail ->
                val item = MediaItem(
                    id = detail.id,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    backdropUrl = detail.backdropUrl,
                    year = detail.year,
                    rating = detail.rating,
                    type = detail.type,
                )
                resolvedContinueMeta.update { it + (mediaId to item) }
                verifiedRelated.update { cache -> cache + (mediaId to detail.relatedTitles.map {
                    MediaItem(it.id, it.title, posterUrl = it.posterUrl, year = it.year, type = it.type)
                }) }
            }
        }
    }

    private fun readableTitleFromId(rawId: String): String {
        val slug = rawId.substringAfterLast(':').substringAfterLast('/')
        if (slug.isBlank()) return rawId
        return slug
            .replace('-', ' ')
            .replace('_', ' ')
            .trim()
            .split(WHITESPACE_REGEX)
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
            }
            .ifBlank { rawId }
    }

    private fun selectFreshHeroItems(
        allItems: List<MediaItem>,
        rotationStep: Int,
        currentYear: Int = java.time.Year.now().value,
    ): List<MediaItem> {
        val deduped = allItems.distinctBy {
            it.title.trim().lowercase().replace(NON_ASCII_ALNUM_REGEX, "")
        }
        if (deduped.isEmpty()) return emptyList()

        // Tier 1: estrenos recientes del año actual y anterior (excluye clásicos antiguos como 1952)
        val recentByType = listOf(MediaType.MOVIE, MediaType.SERIES, MediaType.ANIME).map { type ->
            deduped
                .filter { it.type == type && it.year != null && it.year in (currentYear - 1)..currentYear }
                .sortedWith(
                    compareByDescending<MediaItem> { !it.backdropUrl.isNullOrBlank() || !it.posterUrl.isNullOrBlank() }
                        .thenByDescending { it.year ?: 0 }
                        .thenByDescending { it.rating ?: 0.0 },
                )
        }
        val interleavedRecent = buildList {
            val maxPerType = recentByType.maxOfOrNull { it.size } ?: 0
            for (i in 0 until maxPerType) {
                for (bucket in recentByType) {
                    if (i < bucket.size) add(bucket[i])
                }
            }
        }
        val recentIds = interleavedRecent.mapTo(HashSet()) { it.id }

        // Tier 2: novedades recientes del feed sin año explícito (nunca años viejos < currentYear - 1)
        val undatedFresh = deduped.filter { it.year == null && it.id !in recentIds }

        val freshPool = (interleavedRecent + undatedFresh).take(HERO_POOL_LIMIT)
        if (freshPool.isEmpty()) {
            // Último recurso solo si el catálogo entero únicamente contiene títulos antiguos
            return deduped
                .sortedWith(compareByDescending<MediaItem> { it.year ?: 0 }.thenByDescending { it.rating ?: 0.0 })
                .take(HERO_LIMIT)
        }

        if (freshPool.size <= HERO_LIMIT) return freshPool

        val offset = if (rotationStep > 0) {
            (rotationStep * HERO_LIMIT) % freshPool.size
        } else if (interleavedRecent.size > HERO_LIMIT) {
            // Rotación suave diaria sobre los estrenos recientes sin desplazar el orden en tests sin año
            java.time.LocalDate.now().dayOfYear % freshPool.size
        } else {
            0
        }

        return List(HERO_LIMIT) { idx -> freshPool[(offset + idx) % freshPool.size] }
    }

    private data class RefreshState(
        val isRefreshing: Boolean = false,
        val error: String? = null,
        val heroRotationStep: Int = 0,
    )

    private companion object {
        const val HERO_POOL_LIMIT = 15
        const val HERO_LIMIT = 5
        const val CONTINUE_LIMIT = 20
        const val RECOMMENDED_LIMIT = 15
        const val RESUME_MIN_MS = 5_000L
        const val RESUME_MAX_RATIO = 0.95
        const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        const val REFRESH_ERROR = "No se pudo actualizar el catálogo"
        val WHITESPACE_REGEX = Regex("\\s+")
        val NON_ASCII_ALNUM_REGEX = Regex("[^a-z0-9]")
    }
}
