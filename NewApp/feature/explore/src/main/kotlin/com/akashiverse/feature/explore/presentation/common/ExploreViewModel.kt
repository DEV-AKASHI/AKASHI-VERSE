package com.akashiverse.feature.explore.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.ExploreRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.ExploreFeed
import com.akashiverse.core.model.MediaItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import java.text.Normalizer
import javax.inject.Inject

/**
 * Controlador de la sección opcional «Explorar».
 * Permanece bloqueada si la preferencia está desactivada o si requiere PIN.
 */
@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val exploreRepository: ExploreRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<ExploreUiState>(ExploreUiState.Loading)
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    private var pinUnlocked = false
    private var isPinConfigured = false
    private var lastQuery = ""
    private var selectedCategory: String? = null
    private var selectedActor: String? = null
    private var selectedProvider: String? = null
    private var sortOrder: ExploreSortOrder = ExploreSortOrder.TOP_DAY
    private var selectedRecCategory: String = EXPLORE_CATEGORIES.first()
    private val searchedCategoryCounts = LinkedHashMap<String, Int>()
    private var currentPage = 1
    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null
    private var hubEnrichJob: Job? = null
    private var categoryRecJob: Job? = null
    private var cachedCatalog: List<MediaItem> = emptyList()

    init {
        viewModelScope.launch {
            settingsRepository.exploreEnabled.collect { enabled ->
                if (!enabled) {
                    searchJob?.cancel()
                    loadMoreJob?.cancel()
                    hubEnrichJob?.cancel()
                    categoryRecJob?.cancel()
                    pinUnlocked = false
                    cachedCatalog = emptyList()
                    selectedProvider = null
                    currentPage = 1
                    _state.value = ExploreUiState.Disabled
                } else {
                    enterExplore()
                }
            }
        }
    }

    private suspend fun enterExplore() {
        isPinConfigured = settingsRepository.hasPin()
        if (!pinUnlocked && isPinConfigured) {
            _state.value = ExploreUiState.PinLocked()
            return
        }
        loadCatalog()
    }

    fun submitPin(pin: String) {
        viewModelScope.launch {
            if (settingsRepository.verifyPin(pin)) {
                pinUnlocked = true
                isPinConfigured = settingsRepository.hasPin()
                loadCatalog()
            } else {
                _state.value = ExploreUiState.PinLocked(error = "PIN incorrecto")
            }
        }
    }

    fun lockNow() {
        viewModelScope.launch {
            val hasPin = settingsRepository.hasPin()
            isPinConfigured = hasPin
            if (hasPin) {
                searchJob?.cancel()
                loadMoreJob?.cancel()
                pinUnlocked = false
                _state.value = ExploreUiState.PinLocked()
            }
        }
    }

    fun onQueryChange(query: String) {
        lastQuery = query
        recordCategoryInterestFromText(query)
        searchJob?.cancel()
        loadMoreJob?.cancel()
        runExploreSearch()
    }

    fun selectCategory(category: String?) {
        if (!category.isNullOrBlank()) {
            recordCategoryInterest(category)
        }
        selectedCategory = if (selectedCategory == category) null else category
        searchJob?.cancel()
        loadMoreJob?.cancel()
        runExploreSearch()
    }

    fun selectActor(actor: String?) {
        selectedActor = if (selectedActor == actor) null else actor
        searchJob?.cancel()
        loadMoreJob?.cancel()
        runExploreSearch()
    }

    fun selectProvider(providerId: String?) {
        val next = if (providerId == null || selectedProvider == providerId) null else providerId
        if (next == selectedProvider) return
        selectedProvider = next
        searchJob?.cancel()
        loadMoreJob?.cancel()
        reloadActiveView()
    }

    fun setSortOrder(order: ExploreSortOrder) {
        if (sortOrder == order) return
        sortOrder = order
        searchJob?.cancel()
        loadMoreJob?.cancel()
        hubEnrichJob?.cancel()
        reloadActiveView()
    }

    fun selectRecommendationCategory(category: String) {
        val clean = category.trim()
        if (clean.isEmpty()) return
        recordCategoryInterest(clean)
        selectedRecCategory = clean
        val current = _state.value as? ExploreUiState.Ready ?: return
        _state.value = current.copy(
            selectedRecCategory = clean,
            trendingCategories = computeTrendingCategories(),
            isLoadingCategoryRecs = true,
        )
        categoryRecJob?.cancel()
        val requestProvider = selectedProvider
        categoryRecJob = viewModelScope.launch {
            exploreRepository.search(
                query = clean,
                page = 1,
                feed = ExploreFeed.BEST,
                providerId = requestProvider,
            ).fold(
                onSuccess = { found ->
                    val latest = _state.value as? ExploreUiState.Ready ?: return@fold
                    if (latest.selectedRecCategory != clean || selectedProvider != requestProvider) return@fold
                    _state.value = latest.copy(
                        categoryRecItems = found.distinctBy { it.id }.take(14),
                        isLoadingCategoryRecs = false,
                    )
                },
                onFailure = {
                    val latest = _state.value as? ExploreUiState.Ready ?: return@fold
                    if (latest.selectedRecCategory != clean) return@fold
                    _state.value = latest.copy(isLoadingCategoryRecs = false)
                },
            )
        }
    }

    fun loadMore() {
        val current = _state.value as? ExploreUiState.Ready ?: return
        if (current.isSearching || current.isLoadingMore || !current.canLoadMore) return
        val effectiveTerms = effectiveSearchTerms()
        val requestFeed = activeFeed()
        val requestProvider = selectedProvider
        val nextPage = currentPage + 1

        loadMoreJob?.cancel()
        _state.value = current.copy(isLoadingMore = true)
        loadMoreJob = viewModelScope.launch {
            if (effectiveTerms.isEmpty()) {
                exploreRepository.getCatalog(
                    feed = requestFeed,
                    page = nextPage,
                    providerId = requestProvider,
                ).fold(
                    onSuccess = { sections ->
                        val remote = sections.flatMap { it.items }
                        val latest = _state.value as? ExploreUiState.Ready ?: return@fold
                        if (effectiveSearchTerms().isNotEmpty() || selectedProvider != requestProvider) return@fold
                        val existingIds = latest.items.mapTo(HashSet(latest.items.size)) { it.id }
                        val newItems = remote.filter { existingIds.add(it.id) }
                        if (newItems.isNotEmpty()) {
                            currentPage = nextPage
                        }
                        val combined = latest.items + newItems
                        cachedCatalog = combined
                        _state.value = latest.copy(
                            items = applySort(combined),
                            isLoadingMore = false,
                            canLoadMore = newItems.isNotEmpty() && remote.isNotEmpty(),
                            isPinConfigured = isPinConfigured,
                            selectedProvider = selectedProvider,
                        )
                    },
                    onFailure = {
                        val latest = _state.value as? ExploreUiState.Ready ?: return@fold
                        _state.value = latest.copy(isLoadingMore = false)
                    },
                )
            } else {
                exploreRepository.search(
                    query = effectiveTerms,
                    page = nextPage,
                    feed = requestFeed,
                    providerId = requestProvider,
                ).fold(
                    onSuccess = { remote ->
                        val latest = _state.value as? ExploreUiState.Ready ?: return@fold
                        if (effectiveSearchTerms() != effectiveTerms || selectedProvider != requestProvider) return@fold
                        val existingIds = latest.items.mapTo(HashSet(latest.items.size)) { it.id }
                        val newItems = remote.filter { existingIds.add(it.id) }
                        if (newItems.isNotEmpty()) {
                            currentPage = nextPage
                        }
                        val combined = latest.items + newItems
                        _state.value = latest.copy(
                            items = applySort(combined),
                            isLoadingMore = false,
                            canLoadMore = newItems.isNotEmpty() && remote.isNotEmpty(),
                            isPinConfigured = isPinConfigured,
                            selectedProvider = selectedProvider,
                        )
                    },
                    onFailure = {
                        val latest = _state.value as? ExploreUiState.Ready ?: return@fold
                        if (effectiveSearchTerms() != effectiveTerms) return@fold
                        _state.value = latest.copy(isLoadingMore = false)
                    },
                )
            }
        }
    }

    private fun activeFeed(): ExploreFeed = when (sortOrder) {
        ExploreSortOrder.TOP_DAY -> ExploreFeed.TOP_DAY
        ExploreSortOrder.UHD_4K -> ExploreFeed.UHD_4K
        ExploreSortOrder.TOP_WEEK -> ExploreFeed.TOP_WEEK
        ExploreSortOrder.MOST_VIEWED -> ExploreFeed.MOST_VIEWED
        ExploreSortOrder.BEST -> ExploreFeed.BEST
        ExploreSortOrder.RECENT -> ExploreFeed.RECENT
    }

    private fun reloadActiveView() {
        if (effectiveSearchTerms().isNotEmpty()) {
            runExploreSearch()
        } else {
            searchJob = viewModelScope.launch { loadCatalog() }
        }
    }

    private fun effectiveSearchTerms(): String = listOfNotNull(
        lastQuery.trim().takeIf { it.isNotEmpty() },
        selectedCategory,
        selectedActor,
    ).joinToString(" ").trim()

    private fun runExploreSearch() {
        val effectiveTerms = effectiveSearchTerms()
        val localMatches = filterLocalCatalog()
        currentPage = 1

        if (effectiveTerms.isEmpty()) {
            if (cachedCatalog.isNotEmpty() && selectedProvider == null && sortOrder == ExploreSortOrder.TOP_DAY) {
                _state.value = ExploreUiState.Ready(
                    items = applySort(cachedCatalog),
                    canLoadMore = true,
                    isLoadingMore = false,
                    isPinConfigured = isPinConfigured,
                    selectedCategory = selectedCategory,
                    selectedActor = selectedActor,
                    selectedProvider = selectedProvider,
                    sortOrder = sortOrder,
                )
            } else {
                searchJob = viewModelScope.launch { loadCatalog() }
            }
            return
        }
        val requestFeed = activeFeed()
        val requestProvider = selectedProvider
        searchJob = viewModelScope.launch {
            _state.value = ExploreUiState.Ready(
                items = applySort(localMatches),
                isSearching = true,
                isLoadingMore = false,
                canLoadMore = false,
                isPinConfigured = isPinConfigured,
                selectedCategory = selectedCategory,
                selectedActor = selectedActor,
                selectedProvider = selectedProvider,
                sortOrder = sortOrder,
            )
            delay(SEARCH_DEBOUNCE_MS)
            exploreRepository.search(
                query = effectiveTerms,
                page = 1,
                feed = requestFeed,
                providerId = requestProvider,
            ).fold(
                onSuccess = { remote ->
                    val merged = linkedMapOf<String, MediaItem>()
                    for (item in remote) merged.putIfAbsent(item.id, item)
                    for (item in localMatches) {
                        if (requestProvider == null || item.providerId == requestProvider) {
                            merged.putIfAbsent(item.id, item)
                        }
                    }
                    currentPage = 1
                    _state.value = ExploreUiState.Ready(
                        items = applySort(merged.values.toList()),
                        isSearching = false,
                        isLoadingMore = false,
                        canLoadMore = remote.isNotEmpty(),
                        isPinConfigured = isPinConfigured,
                        selectedCategory = selectedCategory,
                        selectedActor = selectedActor,
                        selectedProvider = selectedProvider,
                        sortOrder = sortOrder,
                    )
                },
                onFailure = { err ->
                    val filteredLocal = if (requestProvider == null) {
                        localMatches
                    } else {
                        localMatches.filter { it.providerId == requestProvider }
                    }
                    if (filteredLocal.isNotEmpty()) {
                        _state.value = ExploreUiState.Ready(
                            items = applySort(filteredLocal),
                            isSearching = false,
                            isLoadingMore = false,
                            canLoadMore = false,
                            isPinConfigured = isPinConfigured,
                            selectedCategory = selectedCategory,
                            selectedActor = selectedActor,
                            selectedProvider = selectedProvider,
                            sortOrder = sortOrder,
                        )
                    } else {
                        _state.value = ExploreUiState.Error(err.message ?: "Error al buscar en Explorar")
                    }
                },
            )
        }
    }

    private fun filterLocalCatalog(): List<MediaItem> {
        val base = if (selectedProvider == null) {
            cachedCatalog
        } else {
            cachedCatalog.filter { it.providerId == selectedProvider }
        }
        val tokens = listOfNotNull(
            lastQuery.trim().takeIf { it.isNotEmpty() },
            selectedCategory,
            selectedActor,
        ).flatMap { it.split(" ") }
            .map(::normalizeExploreText)
            .filter { it.isNotEmpty() }

        if (tokens.isEmpty()) return base
        return base.filter { item ->
            val haystack = normalizeExploreText("${item.title} ${item.overview.orEmpty()}")
            tokens.all { token -> haystack.contains(token) }
        }
    }

    private fun applySort(items: List<MediaItem>): List<MediaItem> = when (sortOrder) {
        ExploreSortOrder.TOP_DAY,
        ExploreSortOrder.UHD_4K,
        ExploreSortOrder.TOP_WEEK,
        ExploreSortOrder.MOST_VIEWED,
        ExploreSortOrder.RECENT,
        -> items
        ExploreSortOrder.BEST -> items.sortedWith(
            compareByDescending<MediaItem> { it.rating ?: 0.0 }.thenByDescending { it.year ?: 0 },
        )
    }

    private fun normalizeExploreText(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    fun retry() {
        searchJob?.cancel()
        loadMoreJob?.cancel()
        viewModelScope.launch {
            if (effectiveSearchTerms().isNotEmpty()) {
                runExploreSearch()
            } else {
                loadCatalog()
            }
        }
    }

    private suspend fun loadCatalog() {
        hubEnrichJob?.cancel()
        categoryRecJob?.cancel()
        _state.value = ExploreUiState.Loading
        isPinConfigured = settingsRepository.hasPin()
        val requestProvider = selectedProvider
        val requestOrder = sortOrder
        exploreRepository.getCatalog(
            feed = activeFeed(),
            page = 1,
            providerId = requestProvider,
        ).fold(
            onSuccess = { sections ->
                val items = sections.flatMap { it.items }.distinctBy { it.id }
                if (requestProvider == null && requestOrder == ExploreSortOrder.TOP_DAY) {
                    cachedCatalog = items
                }
                currentPage = 1
                val sorted = applySort(items)
                val isHub = requestOrder == ExploreSortOrder.TOP_DAY && effectiveSearchTerms().isEmpty()
                val top10 = sorted.take(10)
                val top10Ids = top10.mapTo(HashSet()) { it.id }
                val initialRecommended = sorted.filter { it.id !in top10Ids }.take(12).ifEmpty { top10 }
                _state.value = ExploreUiState.Ready(
                    items = sorted,
                    top10Items = if (isHub) top10 else emptyList(),
                    recommendedItems = if (isHub) initialRecommended else emptyList(),
                    selectedRecCategory = selectedRecCategory,
                    trendingCategories = if (isHub) computeTrendingCategories() else emptyList(),
                    isLoadingCategoryRecs = isHub,
                    showHubSections = isHub,
                    isPinConfigured = isPinConfigured,
                    canLoadMore = items.isNotEmpty(),
                    isLoadingMore = false,
                    selectedProvider = requestProvider,
                    sortOrder = requestOrder,
                )
                if (isHub) {
                    enrichHubSections(requestProvider, top10Ids)
                }
            },
            onFailure = { err ->
                _state.value = ExploreUiState.Error(err.message ?: "No se pudo cargar Explorar")
            },
        )
    }

    private fun recordCategoryInterest(category: String) {
        val matched = EXPLORE_CATEGORIES.firstOrNull { it.equals(category.trim(), ignoreCase = true) }
            ?: category.trim()
        if (matched.isNotEmpty()) {
            searchedCategoryCounts[matched] = (searchedCategoryCounts[matched] ?: 0) + 1
        }
    }

    private fun recordCategoryInterestFromText(query: String) {
        val clean = normalizeExploreText(query).trim()
        if (clean.length < 2) return
        EXPLORE_CATEGORIES.forEach { cat ->
            val normCat = normalizeExploreText(cat)
            if (clean == normCat || clean.contains(normCat)) {
                searchedCategoryCounts[cat] = (searchedCategoryCounts[cat] ?: 0) + 1
            }
        }
    }

    private fun computeTrendingCategories(): List<Pair<String, String>> {
        val userTop = searchedCategoryCounts.entries
            .sortedByDescending { it.value }
            .map { it.key to "Más buscada por ti" }
        val userNames = userTop.map { it.first.lowercase() }.toSet()
        val defaults = DEFAULT_TRENDING_CATEGORIES.filter { it.first.lowercase() !in userNames }
        return (userTop + defaults).take(10)
    }

    private fun enrichHubSections(
        requestProvider: String?,
        top10Ids: Set<String>,
    ) {
        val targetCategory = selectedRecCategory
        val trending = computeTrendingCategories()
        val spotlightSpecs = trending.take(3)
        hubEnrichJob?.cancel()
        hubEnrichJob = viewModelScope.launch {
            supervisorScope {
                val bestDef = async {
                    exploreRepository.getCatalog(ExploreFeed.BEST, 1, requestProvider)
                        .getOrNull()?.flatMap { it.items }.orEmpty().distinctBy { it.id }
                }
                val weekDef = async {
                    exploreRepository.getCatalog(ExploreFeed.TOP_WEEK, 1, requestProvider)
                        .getOrNull()?.flatMap { it.items }.orEmpty().distinctBy { it.id }
                }
                val viewedDef = async {
                    exploreRepository.getCatalog(ExploreFeed.MOST_VIEWED, 1, requestProvider)
                        .getOrNull()?.flatMap { it.items }.orEmpty().distinctBy { it.id }
                }
                val catRecDef = async {
                    exploreRepository.search(targetCategory, 1, ExploreFeed.MOST_VIEWED, requestProvider)
                        .getOrNull().orEmpty().distinctBy { it.id }
                }
                val spotlightDefs = spotlightSpecs.map { (cat, badge) ->
                    async {
                        val found = exploreRepository.search(cat, 1, ExploreFeed.MOST_VIEWED, requestProvider)
                            .getOrNull().orEmpty().distinctBy { it.id }.take(12)
                        ExploreCategorySpotlight(category = cat, badge = badge, items = found)
                    }
                }

                val bestItems = bestDef.await()
                val weekItems = weekDef.await()
                val viewedItems = viewedDef.await()
                val catItems = catRecDef.await()
                val spotlights = spotlightDefs.map { it.await() }.filter { it.items.isNotEmpty() }

                val latest = _state.value as? ExploreUiState.Ready ?: return@supervisorScope
                if (!latest.showHubSections || selectedProvider != requestProvider) return@supervisorScope

                val freshRecommended = (bestItems + viewedItems)
                    .distinctBy { it.id }
                    .filter { it.id !in top10Ids }
                    .sortedByDescending { it.rating ?: 0.0 }
                    .take(14)

                _state.value = latest.copy(
                    recommendedItems = freshRecommended.ifEmpty { latest.recommendedItems },
                    bestOfBestItems = bestItems.take(14),
                    topWeekItems = weekItems.take(14),
                    mostViewedItems = viewedItems.take(14),
                    trendingCategories = trending,
                    categorySpotlights = spotlights,
                    categoryRecItems = if (latest.selectedRecCategory == targetCategory) {
                        catItems.take(14)
                    } else {
                        latest.categoryRecItems
                    },
                    isLoadingCategoryRecs = if (latest.selectedRecCategory == targetCategory) {
                        false
                    } else {
                        latest.isLoadingCategoryRecs
                    },
                )
            }
        }
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 320L
        val EXPLORE_PROVIDERS = listOf(
            "explore_ph" to "Pornhub",
            "explore_xv" to "XVideos",
            "explore_ep" to "Eporner",
            "explore_je" to "JAV Español",
            "explore_xn" to "XNXX",
        )
        val DEFAULT_TRENDING_CATEGORIES = listOf(
            "Latina" to "Más vista",
            "4K" to "Ultra HD",
            "Amateur" to "Más buscada",
            "MILF" to "Tendencia",
            "POV" to "Top diario",
            "Mexicana" to "Popular",
            "Tríos" to "Top vistas",
            "Hentai" to "Popular",
            "Colombiana" to "Tendencia",
            "Cosplay" to "Destacada",
        )
        val EXPLORE_CATEGORIES = listOf(
            "Latina",
            "Amateur",
            "MILF",
            "Hentai",
            "Maduras",
            "Tríos",
            "Anal",
            "Lesbian",
            "Teen",
            "POV",
            "Mexicana",
            "Colombiana",
            "Asiáticas",
            "Caseras",
            "Masajes",
            "4K",
            "JAV",
            "Cosplay",
        )
        val EXPLORE_ACTORS = listOf(
            "Mia Khalifa",
            "Lana Rhoades",
            "Abella Danger",
            "Riley Reid",
            "Eva Elfie",
            "Angela White",
            "Sweetie Fox",
            "Mia Malkova",
            "Johnny Sins",
            "Jordi ENP",
        )
    }
}
