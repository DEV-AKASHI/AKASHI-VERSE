package com.akashiverse.feature.explore.presentation.common

import com.akashiverse.core.model.MediaItem

enum class ExploreSortOrder(val label: String) {
    TOP_DAY("Para ti"),
    UHD_4K("4K UHD"),
    TOP_WEEK("Top semanal"),
    MOST_VIEWED("Más vistos"),
    BEST("Lo mejor"),
    RECENT("Recientes"),
}

/** Fila destacada de recomendaciones para una de las categorías más vistas o buscadas. */
data class ExploreCategorySpotlight(
    val category: String,
    val badge: String,
    val items: List<MediaItem>,
)

sealed interface ExploreUiState {
    data object Disabled : ExploreUiState
    data class PinLocked(val error: String? = null) : ExploreUiState
    data object Loading : ExploreUiState
    data class Error(val message: String) : ExploreUiState
    data class Ready(
        val items: List<MediaItem>,
        val top10Items: List<MediaItem> = emptyList(),
        val recommendedItems: List<MediaItem> = emptyList(),
        val selectedRecCategory: String = "Latina",
        val categoryRecItems: List<MediaItem> = emptyList(),
        val isLoadingCategoryRecs: Boolean = false,
        val trendingCategories: List<Pair<String, String>> = emptyList(),
        val categorySpotlights: List<ExploreCategorySpotlight> = emptyList(),
        val topWeekItems: List<MediaItem> = emptyList(),
        val mostViewedItems: List<MediaItem> = emptyList(),
        val bestOfBestItems: List<MediaItem> = emptyList(),
        val showHubSections: Boolean = false,
        val isSearching: Boolean = false,
        val isLoadingMore: Boolean = false,
        val canLoadMore: Boolean = false,
        val isPinConfigured: Boolean = false,
        val selectedCategory: String? = null,
        val selectedActor: String? = null,
        val selectedProvider: String? = null,
        val sortOrder: ExploreSortOrder = ExploreSortOrder.TOP_DAY,
    ) : ExploreUiState
}
