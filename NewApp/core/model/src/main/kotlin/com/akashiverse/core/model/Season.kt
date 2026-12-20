package com.akashiverse.core.model

/** Temporada con sus episodios ordenados. */
data class Season(
    val number: Int,
    val name: String,
    val episodes: List<Episode> = emptyList(),
)
