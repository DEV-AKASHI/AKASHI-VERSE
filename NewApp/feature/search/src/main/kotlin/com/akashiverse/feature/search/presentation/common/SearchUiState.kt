package com.akashiverse.feature.search.presentation.common

import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType

/** Ordenamiento de resultados y recomendaciones en el Buscador. */
enum class SearchSortOrder(val label: String, val apiValue: String?) {
    RELEVANT("Relevancia", null),
    RECENT("Más recientes", "recent"),
    TOP_RATED("Mejor calificados", "rating"),
    TITLE_ASC("A - Z", null),
}

/** Filtro de idioma de audio/subtítulos para búsqueda y descubrimiento. */
enum class SearchLanguage(val label: String, val keywords: List<String>) {
    ALL("Todos", emptyList()),
    LATINO("Latino", listOf("latino", "lat", "español latino")),
    SUB("Subtitulado / Japonés", listOf("sub", "subtitulado", "japonés", "japones", "vose")),
    CASTELLANO("Castellano", listOf("castellano", "españa")),
}

/** Estados excluyentes de la búsqueda con filtros por tipo, año, género/tag, idioma y orden. */
sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data object Empty : SearchUiState
    data class Success(
        val items: List<MediaItem>,
        val selectedType: MediaType? = null,
        val selectedYear: Int? = null,
        val selectedTag: String? = null,
        val selectedLanguage: SearchLanguage = SearchLanguage.ALL,
        val selectedSort: SearchSortOrder = SearchSortOrder.RECENT,
        val only4k: Boolean = false,
        val availableYears: List<Int> = emptyList(),
        val availableTags: List<String> = emptyList(),
        val canLoadMore: Boolean = false,
        val isLoadingMore: Boolean = false,
        val isUpdating: Boolean = false,
    ) : SearchUiState
    data class Error(val message: String) : SearchUiState
}
