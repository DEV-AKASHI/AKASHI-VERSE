package com.akashiverse.core.domain.usecase

import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.model.CatalogSection
import kotlinx.coroutines.flow.Flow

/** Expone el inicio cacheado y permite refrescarlo cuando haya red. */
class GetHomeCatalogUseCase(private val repository: CatalogRepository) {
    operator fun invoke(): Flow<List<CatalogSection>> = repository.observeHome()
    suspend fun refresh() = repository.refreshHome()
    suspend fun refreshIfStale() = repository.refreshHomeIfStale(maxAgeMs = 5 * 60 * 1000L)
}
