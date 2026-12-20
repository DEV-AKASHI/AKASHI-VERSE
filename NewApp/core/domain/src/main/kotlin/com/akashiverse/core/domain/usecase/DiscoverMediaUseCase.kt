package com.akashiverse.core.domain.usecase

import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.model.MediaType

/** Descubre y recomienda títulos del catálogo según filtros activos (tipo, género, año, orden). */
class DiscoverMediaUseCase(private val repository: CatalogRepository) {
    suspend operator fun invoke(
        type: MediaType? = null,
        genre: String? = null,
        year: Int? = null,
        sort: String? = null,
        page: Int = 1,
    ) = repository.discover(type = type, genre = genre, year = year, sort = sort, page = page)
}
