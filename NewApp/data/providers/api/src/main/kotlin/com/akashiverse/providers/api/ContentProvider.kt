package com.akashiverse.providers.api

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.ProviderInfo
import com.akashiverse.core.model.StreamSource

/**
 * Contrato común de proveedores de contenido. Ninguna implementación expone HTML, DTOs ni
 * enlaces intermedios: todo se mapea a modelos de dominio y a URLs directas de stream.
 */
interface ContentProvider {
    val info: ProviderInfo

    suspend fun getHomeCatalog(): Result<List<CatalogSection>>

    suspend fun search(query: String, page: Int = 1): Result<List<MediaItem>>

    /** Descubre/recomienda catálogo filtrado por tipo, género, año y orden sin requerir búsqueda de texto. */
    suspend fun discover(
        type: MediaType? = null,
        genre: String? = null,
        year: Int? = null,
        sort: String? = null,
        page: Int = 1,
    ): Result<List<MediaItem>> = Result.success(emptyList())

    suspend fun getDetail(mediaId: String): Result<MediaDetail>

    suspend fun getStreamSources(episodeIdOrMediaId: String): Result<List<StreamSource>>

    /** Resuelve opcionalmente una URL directa de tráiler/vista previa (.mp4/.m4v/.m3u8). */
    suspend fun resolvePreviewUrl(
        title: String,
        type: MediaType,
        year: Int? = null,
    ): String? = null
}
