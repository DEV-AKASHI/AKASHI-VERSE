package com.akashiverse.core.domain.usecase

import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.model.StreamSource

/** Resuelve un id de obra/episodio a fuentes directas para Media3. */
class ResolveStreamUseCase(private val repository: CatalogRepository) {
    suspend operator fun invoke(id: String): Result<List<StreamSource>> = repository.streams(id)
}
