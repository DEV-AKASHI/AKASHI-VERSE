package com.akashiverse.feature.favorites.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.Favorite
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val settingsRepository: SettingsRepository? = null,
) : ViewModel() {

    val state: StateFlow<FavoritesUiState> = combine(libraryRepository.observeFavorites(),
        settingsRepository?.exploreEnabled ?: flowOf(false)) { favorites, exploreEnabled ->
            FavoritesUiState(isLoading = false, favorites = favorites.filter { exploreEnabled || !it.id.startsWith("explore:") })
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
            initialValue = FavoritesUiState(),
        )

    fun remove(id: String) {
        viewModelScope.launch { libraryRepository.removeFavorite(id) }
    }

    fun toggle(favorite: Favorite) {
        viewModelScope.launch { libraryRepository.toggleFavorite(favorite) }
    }

    fun assignCollection(favorite: Favorite, collection: String) {
        viewModelScope.launch {
            libraryRepository.updateFavorite(favorite.copy(group = collection))
        }
    }

    companion object {
        const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        val PERSONAL_COLLECTIONS = listOf("Favoritos", "Pendientes", "Viendo", "Volver a ver")
    }
}
