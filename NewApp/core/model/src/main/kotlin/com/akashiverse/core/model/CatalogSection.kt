package com.akashiverse.core.model

/** Sección del inicio (carrusel o fila horizontal). */
data class CatalogSection(
    val id: String,
    val title: String,
    val items: List<MediaItem> = emptyList(),
)
