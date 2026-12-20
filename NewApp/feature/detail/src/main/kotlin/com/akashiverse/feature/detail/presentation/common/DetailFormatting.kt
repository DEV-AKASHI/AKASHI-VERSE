package com.akashiverse.feature.detail.presentation.common

import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaType

/**
 * Textos derivados del detalle, compartidos por móvil y TV.
 *
 * Se generan en la capa de presentación porque son copy de producto, no datos del
 * proveedor: el catálogo nunca debe traer etiquetas en español.
 */

internal fun MediaType.havenTypeLabel(): String = when (this) {
    MediaType.MOVIE -> "Película"
    MediaType.SERIES -> "Serie"
    MediaType.ANIME -> "Anime"
    MediaType.LIVE -> "En vivo"
}

/** Año, puntuación y tipo, omitiendo lo que el proveedor no trajo. */
internal fun MediaDetail.metaLine(): String = listOfNotNull(
    year?.toString(),
    rating?.let { "$it/10" },
    type.havenTypeLabel(),
).joinToString(" | ")

internal fun Episode.displayTitle(): String = "T${season} E${number} | $title"

/** Texto del reproductor: título de la obra y, si aplica, del episodio. */
internal fun playbackTitle(detail: MediaDetail, episode: Episode?): String =
    if (episode == null) detail.title else "${detail.title} - ${episode.title}"

internal fun Episode.detailSubtitle(watched: Boolean): String = listOfNotNull(
    "Temporada $season", durationMinutes?.let { "$it min" }, if (watched) "Visto" else null,
    overview?.takeIf { it.isNotBlank() }?.take(150),
).joinToString(" · ")
