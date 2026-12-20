package com.akashiverse.core.model

/** Elemento normalizado de catálogo o búsqueda. */
data class MediaItem(
    val id: String,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val previewUrl: String? = null,
    val overview: String? = null,
    val rating: Double? = null,
    val year: Int? = null,
    val type: MediaType,
    val providerId: String? = null,
)
