package com.akashiverse.feature.home.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.usecase.DiscoverMediaUseCase
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoryCatalogUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val items: List<MediaItem> = emptyList(),
    val currentPage: Int = 1,
    val canLoadMore: Boolean = true,
    val error: String? = null,
)

/**
 * ViewModel para los apartados dedicados de Películas, Series y Animes.
 * Carga los estrenos y el catálogo paginado directamente desde `haven-api`.
 */
@HiltViewModel
class CategoryCatalogViewModel @Inject constructor(
    private val discoverMedia: DiscoverMediaUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(CategoryCatalogUiState())
    val state: StateFlow<CategoryCatalogUiState> = _state.asStateFlow()

    private var activeType: MediaType? = null

    fun loadType(type: MediaType) {
        if (activeType == type && _state.value.items.isNotEmpty()) return
        activeType = type
        refresh()
    }

    fun refresh() {
        val type = activeType ?: return
        _state.update {
            it.copy(
                isLoading = it.items.isEmpty(),
                isRefreshing = it.items.isNotEmpty(),
                error = null,
            )
        }
        viewModelScope.launch {
            discoverMedia(type = type, sort = "recent", page = 1).fold(
                onSuccess = { loaded ->
                    _state.value = CategoryCatalogUiState(
                        isLoading = false,
                        isRefreshing = false,
                        items = loaded,
                        currentPage = 1,
                        canLoadMore = loaded.size >= 15,
                    )
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = err.message ?: "No se pudo cargar el catálogo",
                        )
                    }
                },
            )
        }
    }

    fun loadMore() {
        val type = activeType ?: return
        val current = _state.value
        if (current.isLoadingMore || !current.canLoadMore) return
        val nextPage = current.currentPage + 1
        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            discoverMedia(type = type, sort = "recent", page = nextPage).fold(
                onSuccess = { more ->
                    val merged = (current.items + more).distinctBy { it.id }
                    _state.update {
                        it.copy(
                            isLoadingMore = false,
                            items = merged,
                            currentPage = nextPage,
                            canLoadMore = more.size >= 15,
                        )
                    }
                },
                onFailure = {
                    _state.update { it.copy(isLoadingMore = false) }
                },
            )
        }
    }
}
