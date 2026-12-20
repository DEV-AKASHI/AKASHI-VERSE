package com.akashiverse.feature.favorites.presentation.common

import com.akashiverse.core.model.Favorite

/** «Mi lista»: favoritos VOD y canales en tiempo real. */
data class FavoritesUiState(
    val isLoading: Boolean = true,
    val favorites: List<Favorite> = emptyList(),
) {
    val isEmpty: Boolean
        get() = !isLoading && favorites.isEmpty()
}
