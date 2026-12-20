package com.akashiverse.feature.search.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.usecase.DiscoverMediaUseCase
import com.akashiverse.core.domain.usecase.SearchMediaUseCase
import com.akashiverse.core.domain.usecase.ToggleFavoriteUseCase
import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.FavoriteKind
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Búsqueda reactiva + recomendaciones por filtros (tipo, género, año y orden) contra el backend.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchMedia: SearchMediaUseCase,
    private val discoverMedia: DiscoverMediaUseCase?,
    private val libraryRepository: LibraryRepository? = null,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase? = null,
    private val catalogRepository: CatalogRepository? = null,
) : ViewModel() {

    constructor(searchMedia: SearchMediaUseCase) : this(searchMedia, null, null, null, null)

    constructor(
        searchMedia: SearchMediaUseCase,
        discoverMedia: DiscoverMediaUseCase?,
    ) : this(searchMedia, discoverMedia, null, null, null)

    private data class FilterCriteria(
        val type: MediaType? = null,
        val year: Int? = null,
        val tag: String? = null,
        val language: SearchLanguage = SearchLanguage.ALL,
        val sort: SearchSortOrder = SearchSortOrder.RECENT,
        val only4k: Boolean = false,
    ) {
        val hasAnyFilter: Boolean get() = only4k || type != null || year != null || tag != null || language != SearchLanguage.ALL
    }

    private val query = MutableStateFlow("")
    private val attempt = MutableStateFlow(0)
    private val pageLimit = MutableStateFlow(1)
    private val extraItems = MutableStateFlow<List<MediaItem>>(emptyList())
    private val loadingMore = MutableStateFlow(false)
    private val hasMorePages = MutableStateFlow(false)
    private val selectedType = MutableStateFlow<MediaType?>(null)
    private val selectedYear = MutableStateFlow<Int?>(null)
    private val selectedTag = MutableStateFlow<String?>(null)
    private val selectedLanguage = MutableStateFlow(SearchLanguage.ALL)
    private val selectedSort = MutableStateFlow(SearchSortOrder.RECENT)
    private val selectedOnly4k = MutableStateFlow(false)
    private val _recentQueries = MutableStateFlow<List<String>>(emptyList())
    private val _discoveryItems = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _knownItems = MutableStateFlow<List<MediaItem>>(emptyList())

    val recentQueries: StateFlow<List<String>> = _recentQueries.asStateFlow()
    val discoveryItems: StateFlow<List<MediaItem>> = _discoveryItems.asStateFlow()
    val activeTypeFilter: StateFlow<MediaType?> = selectedType.asStateFlow()
    val activeOnly4k: StateFlow<Boolean> = selectedOnly4k.asStateFlow()
    /** Coincidencias instantáneas por cada letra escrita antes incluso de terminar la consulta remota. */
    val predictiveSuggestions: StateFlow<List<MediaItem>> = combine(
        query,
        _knownItems,
        selectedType,
    ) { rawText, pool, typeFilter ->
        val clean = normalizeText(rawText)
        if (clean.isEmpty()) emptyList() else rankPredictiveMatches(pool, clean, typeFilter).take(MAX_PREDICTIVE_SUGGESTIONS)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = emptyList(),
    )
    val favoriteIds: StateFlow<Set<String>> = (
        libraryRepository?.observeFavorites()?.map<List<Favorite>, Set<String>> { list ->
            list.mapTo(HashSet()) { it.id }
        } ?: flowOf<Set<String>>(emptySet())
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
            initialValue = emptySet(),
        )

    init {
        loadDiscoveryItems()
    }

    private fun loadDiscoveryItems() {
        val useCase = discoverMedia ?: return
        viewModelScope.launch {
            useCase(type = null, genre = null, year = null, sort = "rating", page = 1).onSuccess { items ->
                val unique = items.distinctBy { it.id }
                _discoveryItems.value = unique.take(12)
                rememberKnownItems(unique)
            }
        }
    }

    private fun rememberKnownItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        _knownItems.update { current ->
            val merged = LinkedHashMap<String, MediaItem>(current.size + items.size)
            items.forEach { merged[it.id] = it }
            current.forEach { merged.putIfAbsent(it.id, it) }
            merged.values.take(MAX_KNOWN_ITEMS)
        }
    }

    private fun rankPredictiveMatches(
        pool: List<MediaItem>,
        normalizedQuery: String,
        typeFilter: MediaType?,
    ): List<MediaItem> = pool
        .asSequence()
        .filter { typeFilter == null || it.type == typeFilter }
        .mapNotNull { item ->
            val normTitle = normalizeText(item.title)
            val score = when {
                normTitle == normalizedQuery -> 3
                normTitle.startsWith(normalizedQuery) -> 2
                normTitle.contains(normalizedQuery) -> 1
                else -> 0
            }
            if (score > 0) score to item else null
        }
        .sortedWith(compareByDescending<Pair<Int, MediaItem>> { it.first }.thenByDescending { it.second.year ?: 0 })
        .map { it.second }
        .toList()

    fun toggleFavorite(item: MediaItem) {
        val useCase = toggleFavoriteUseCase ?: return
        viewModelScope.launch {
            useCase(
                Favorite(
                    id = item.id,
                    kind = FavoriteKind.VOD,
                    title = item.title,
                    imageUrl = item.posterUrl,
                ),
            )
        }
    }

    private val filterCriteria: Flow<FilterCriteria> = combine(
        combine(selectedType, selectedYear, selectedTag, selectedLanguage, selectedSort) { type, year, tag, language, sort ->
            FilterCriteria(type = type, year = year, tag = tag, language = language, sort = sort)
        },
        selectedOnly4k,
    ) { base, only4k ->
        base.copy(only4k = only4k)
    }

    private val debouncedQuery: Flow<String> = query
        .map(String::trim)
        .debounce(DEBOUNCE_MS)
        .distinctUntilChanged()

    private val rawResults: Flow<SearchUiState> = combine(
        debouncedQuery,
        attempt,
        filterCriteria,
    ) { text, retry, criteria ->
        Triple(text, retry, criteria)
    }.flatMapLatest { (text, _, criteria) ->
        when {
            criteria.only4k -> searchUhd4k(text)
            text.isNotEmpty() -> searchByText(text)
            criteria.hasAnyFilter && discoverMedia != null -> discoverByFilters(criteria)
            else -> flowOf(SearchUiState.Idle)
        }
    }

    private fun searchUhd4k(text: String): Flow<SearchUiState> = flow {
        emit(SearchUiState.Loading)
        hasMorePages.value = false
        val repo = catalogRepository
        if (repo == null) {
            emit(SearchUiState.Empty)
            return@flow
        }
        val result = repo.uhd4k(text.takeIf { it.isNotBlank() })
        result.fold(
            onSuccess = { items ->
                rememberKnownItems(items)
                if (items.isEmpty()) emit(SearchUiState.Empty)
                else emit(SearchUiState.Success(items = items, only4k = true))
            },
            onFailure = { error ->
                emit(SearchUiState.Error(error.message ?: "No se pudo consultar el catálogo 4K UHD"))
            },
        )
    }

    val state: StateFlow<SearchUiState> = combine(
        rawResults,
        filterCriteria,
        extraItems,
        loadingMore,
        hasMorePages,
    ) { raw, criteria, extra, isMore, canMore ->
        if (raw !is SearchUiState.Success) {
            raw
        } else {
            val combinedItems = (raw.items + extra).distinctBy { it.id }
            val years = combinedItems.mapNotNull { it.year }.distinct().sortedDescending()
            val text = query.value.trim()
            val baseFiltered = if (text.isEmpty() && criteria.hasAnyFilter) {
                // En modo recomendación directa desde el servidor, el backend ya filtró por género/tipo/año
                combinedItems.filter { item ->
                    (criteria.type == null || item.type == criteria.type) &&
                        (criteria.year == null || item.year == null || item.year == criteria.year) &&
                        (criteria.language == SearchLanguage.ALL || item.matchesLanguage(criteria.language))
                }
            } else {
                combinedItems.filter { item ->
                    (criteria.type == null || item.type == criteria.type) &&
                        (criteria.year == null || item.year == criteria.year) &&
                        (criteria.tag == null || item.matchesTag(criteria.tag)) &&
                        (criteria.language == SearchLanguage.ALL || item.matchesLanguage(criteria.language))
                }
            }
            val sorted = when (criteria.sort) {
                SearchSortOrder.RELEVANT -> baseFiltered
                SearchSortOrder.RECENT -> baseFiltered.sortedByDescending { it.year ?: 0 }
                SearchSortOrder.TOP_RATED -> baseFiltered.sortedByDescending { it.rating ?: 0.0 }
                SearchSortOrder.TITLE_ASC -> baseFiltered.sortedBy { it.title.lowercase() }
            }
            SearchUiState.Success(
                items = sorted,
                selectedType = criteria.type,
                selectedYear = criteria.year,
                selectedTag = criteria.tag,
                selectedLanguage = criteria.language,
                selectedSort = criteria.sort,
                only4k = criteria.only4k,
                availableYears = years,
                availableTags = GENRE_TAGS,
                canLoadMore = canMore,
                isLoadingMore = isMore,
                isUpdating = raw.isUpdating,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = SearchUiState.Idle,
    )

    fun onQueryChange(text: String) {
        query.value = text
    }

    fun recordQuery(query: String) {
        val clean = query.trim()
        if (clean.length < MIN_RECENT_QUERY_LENGTH) return
        _recentQueries.update { current ->
            buildList(MAX_RECENT_QUERIES) {
                add(clean)
                current.forEach { existing ->
                    if (!existing.equals(clean, ignoreCase = true) && size < MAX_RECENT_QUERIES) {
                        add(existing)
                    }
                }
            }
        }
    }

    fun removeRecentQuery(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        _recentQueries.update { current ->
            current.filterNot { it.equals(clean, ignoreCase = true) }
        }
    }

    fun clearRecentQueries() {
        _recentQueries.value = emptyList()
    }

    fun clearQuery() {
        query.value = ""
        clearFilters()
    }

    fun selectType(type: MediaType?) {
        selectedType.value = if (selectedType.value == type) null else type
    }

    fun selectYear(year: Int?) {
        selectedYear.value = if (selectedYear.value == year) null else year
    }

    fun selectTag(tag: String?) {
        selectedTag.value = if (selectedTag.value == tag) null else tag
    }

    fun selectSort(sort: SearchSortOrder) {
        selectedSort.value = sort
    }

    fun toggleOnly4k() {
        pageLimit.value = 1
        extraItems.value = emptyList()
        selectedOnly4k.value = !selectedOnly4k.value
    }

    fun applyFilters(
        type: MediaType?,
        year: Int?,
        tag: String?,
        sort: SearchSortOrder = selectedSort.value,
        language: SearchLanguage = selectedLanguage.value,
    ) {
        pageLimit.value = 1
        extraItems.value = emptyList()
        selectedType.value = type
        selectedYear.value = year
        selectedTag.value = tag
        selectedLanguage.value = language
        selectedSort.value = sort
    }

    fun clearFilters() {
        pageLimit.value = 1
        extraItems.value = emptyList()
        selectedType.value = null
        selectedYear.value = null
        selectedTag.value = null
        selectedLanguage.value = SearchLanguage.ALL
        selectedSort.value = SearchSortOrder.RECENT
        selectedOnly4k.value = false
    }

    fun loadMore() {
        if (loadingMore.value || !hasMorePages.value) return
        val nextPage = pageLimit.value + 1
        loadingMore.value = true
        val text = query.value.trim()
        val criteria = FilterCriteria(
            type = selectedType.value,
            year = selectedYear.value,
            tag = selectedTag.value,
            language = selectedLanguage.value,
            sort = selectedSort.value,
        )
        viewModelScope.launch {
            val result = if (text.isNotEmpty()) {
                searchMedia(text, nextPage)
            } else if (discoverMedia != null) {
                discoverMedia(
                    type = criteria.type,
                    genre = criteria.tag,
                    year = criteria.year,
                    sort = criteria.sort.apiValue,
                    page = nextPage,
                )
            } else {
                Result.success(emptyList())
            }
            result.onSuccess { newItems ->
                if (newItems.isNotEmpty()) {
                    pageLimit.value = nextPage
                    extraItems.update { it + newItems }
                }
                hasMorePages.value = newItems.size >= PAGE_SIZE_THRESHOLD
            }
            loadingMore.value = false
        }
    }

    fun retry() {
        attempt.update { it + 1 }
    }

    private fun searchByText(text: String): Flow<SearchUiState> = flow {
        recordQuery(text)
        pageLimit.value = 1
        extraItems.value = emptyList()
        val normQuery = normalizeText(text)
        val instantMatches = if (normQuery.isNotEmpty()) {
            rankPredictiveMatches(_knownItems.value, normQuery, selectedType.value)
        } else {
            emptyList()
        }
        if (instantMatches.isNotEmpty()) {
            emit(SearchUiState.Success(instantMatches, isUpdating = true))
        } else {
            emit(SearchUiState.Loading)
        }
        emit(
            searchMedia(text).fold(
                onSuccess = { items ->
                    rememberKnownItems(items)
                    hasMorePages.value = items.size >= PAGE_SIZE_THRESHOLD
                    if (items.isEmpty()) SearchUiState.Empty else SearchUiState.Success(items, isUpdating = false)
                },
                onFailure = { error ->
                    hasMorePages.value = false
                    SearchUiState.Error(error.message ?: SEARCH_ERROR)
                },
            ),
        )
    }

    private fun discoverByFilters(criteria: FilterCriteria): Flow<SearchUiState> = flow {
        pageLimit.value = 1
        extraItems.value = emptyList()
        emit(SearchUiState.Loading)
        val useCase = discoverMedia ?: run {
            emit(SearchUiState.Idle)
            return@flow
        }
        emit(
            useCase(
                type = criteria.type,
                genre = criteria.tag,
                year = criteria.year,
                sort = criteria.sort.apiValue,
                page = 1,
            ).fold(
                onSuccess = { items ->
                    hasMorePages.value = items.size >= PAGE_SIZE_THRESHOLD
                    if (items.isEmpty()) SearchUiState.Empty else SearchUiState.Success(items)
                },
                onFailure = { error ->
                    hasMorePages.value = false
                    SearchUiState.Error(error.message ?: SEARCH_ERROR)
                },
            ),
        )
    }

    private fun normalizeText(raw: String): String =
        java.text.Normalizer.normalize(raw.trim().lowercase(), java.text.Normalizer.Form.NFD)
            .replace(DIACRITICS_REGEX, "")

    private fun MediaItem.matchesTag(tag: String): Boolean {
        val normTag = normalizeText(tag)
        return normalizeText(title).contains(normTag) ||
            normalizeText(overview.orEmpty()).contains(normTag)
    }

    private fun MediaItem.matchesLanguage(language: SearchLanguage): Boolean =
        language == SearchLanguage.ALL ||
            language.keywords.any { kw ->
                val normKw = normalizeText(kw)
                normalizeText(title).contains(normKw) ||
                    normalizeText(overview.orEmpty()).contains(normKw)
            } ||
            (language == SearchLanguage.SUB && type == MediaType.ANIME)

    companion object {
        const val DEBOUNCE_MS = 250L
        const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        const val PAGE_SIZE_THRESHOLD = 12
        const val MAX_RECENT_QUERIES = 6
        const val MIN_RECENT_QUERY_LENGTH = 2
        const val MAX_PREDICTIVE_SUGGESTIONS = 6
        const val MAX_KNOWN_ITEMS = 200
        const val SEARCH_ERROR = "No se pudo completar la búsqueda"
        val RECENT_YEARS = (2026 downTo 1995).toList()
        private val DIACRITICS_REGEX = Regex("[\\u0300-\\u036f]")
        val GENRE_TAGS = listOf(
            "Acción",
            "Animación",
            "Anime",
            "Aventura",
            "Ciencia Ficción",
            "Comedia",
            "Crimen",
            "Documental",
            "Doramas",
            "Drama",
            "Fantasía",
            "Guerra",
            "Historia",
            "Misterio",
            "Romance",
            "Suspense",
            "Terror",
            "Western",
        )
    }
}
