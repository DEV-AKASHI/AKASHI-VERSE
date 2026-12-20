package com.akashiverse.core.domain.usecase

import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.model.Favorite

class ToggleFavoriteUseCase(private val repository: LibraryRepository) {
    suspend operator fun invoke(favorite: Favorite) = repository.toggleFavorite(favorite)
}
