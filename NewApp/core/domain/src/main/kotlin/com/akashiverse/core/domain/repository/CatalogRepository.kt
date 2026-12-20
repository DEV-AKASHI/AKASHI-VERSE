package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.StreamSource
import kotlinx.coroutines.flow.Flow

/** Catálogo VOD: secciones persistentes, búsqueda, descubrimiento por filtros, detalle y streams. */
interface CatalogRepository {
    fun observeHome(): Flow<List<CatalogSection>>
    suspend fun refreshHome(): Result<List<CatalogSection>>
    suspend fun refreshHomeIfStale(maxAgeMs: Long = DEFAULT_HOME_TTL_MS): Result<List<CatalogSection>> = refreshHome()
    suspend fun search(query: String, page: Int = 1): Result<List<MediaItem>>
    suspend fun discover(
        type: MediaType? = null,
        genre: String? = null,
        year: Int? = null,
        sort: String? = null,
        page: Int = 1,
    ): Result<List<MediaItem>> = Result.success(emptyList())
    suspend fun detail(mediaId: String): Result<MediaDetail>
    suspend fun streams(episodeIdOrMediaId: String): Result<List<StreamSource>>
    suspend fun previewUrl(title: String, type: MediaType, year: Int? = null): String? = null
    suspend fun uhd4k(query: String? = null): Result<List<MediaItem>> = Result.success(emptyList())

    companion object {
        const val DEFAULT_HOME_TTL_MS = 20 * 60 * 1000L
    }
}
