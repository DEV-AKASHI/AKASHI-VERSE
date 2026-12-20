package com.akashiverse.core.domain.usecase

import com.akashiverse.core.domain.repository.CatalogRepository

class SearchMediaUseCase(private val repository: CatalogRepository) {
    suspend operator fun invoke(query: String, page: Int = 1) = repository.search(query, page)
}
