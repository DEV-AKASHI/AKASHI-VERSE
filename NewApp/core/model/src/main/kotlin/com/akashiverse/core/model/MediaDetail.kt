package com.akashiverse.core.model

/** Relación verificable con otro título (precuela, secuela, spin-off o colección). */
data class RelatedTitle(
    val id: String,
    val title: String,
    val posterUrl: String? = null,
    val year: Int? = null,
    val relationLabel: String? = null,
    val type: MediaType = MediaType.MOVIE,
)

/** Detalle extendido de una obra, con géneros, temporadas, reparto y relaciones verificables. */
data class MediaDetail(
    val id: String,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    /** Tráiler directo reproducible por Media3 cuando el proveedor lo expone. */
    val trailerUrl: String? = null,
    val overview: String? = null,
    val rating: Double? = null,
    val year: Int? = null,
    val durationMinutes: Int? = null,
    val certification: String? = null,
    val studio: String? = null,
    val type: MediaType,
    val genres: List<String> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val cast: List<String> = emptyList(),
    val directors: List<String> = emptyList(),
    val relatedTitles: List<RelatedTitle> = emptyList(),
    val providerId: String? = null,
) {
    /** Episodios de todas las temporadas, en orden. */
    val episodes: List<Episode>
        get() = seasons.flatMap { it.episodes }
}
