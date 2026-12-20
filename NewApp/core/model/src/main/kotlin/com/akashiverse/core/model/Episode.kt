package com.akashiverse.core.model

/** Episodio de una temporada. El id permite resolver sus fuentes de vídeo. */
data class Episode(
    val id: String,
    val number: Int,
    val season: Int,
    val title: String,
    val thumbnailUrl: String? = null,
    val durationMinutes: Int? = null,
    val overview: String? = null,
)
