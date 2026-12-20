package com.akashiverse.feature.favorites.presentation.common

import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.FavoriteKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesViewModelTest {

    @Test
    fun `personal collections include all expected groups`() {
        assertEquals(
            listOf("Favoritos", "Pendientes", "Viendo", "Volver a ver"),
            FavoritesViewModel.PERSONAL_COLLECTIONS,
        )
    }

    @Test
    fun `favorites ui state preserves collection grouping`() {
        val fav = Favorite(
            id = "movie:matrix",
            kind = FavoriteKind.VOD,
            title = "The Matrix",
            imageUrl = null,
            group = "Pendientes",
        )
        val state = FavoritesUiState(isLoading = false, favorites = listOf(fav))
        assertEquals("Pendientes", state.favorites.first().group)
        assertTrue(state.favorites.size == 1)
    }
}
