package com.akashiverse.feature.detail.presentation.common

import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.Season
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.ui.format.formatHavenDuration

/** Ordenamiento de títulos de una franquicia o saga. */
enum class FranchiseSortOrder(val label: String) {
    RELEASE_ORDER("Orden de estreno"),
    CHRONOLOGICAL("Orden cronológico"),
}

/** Filmografía cargada al tocar un actor o director en la ficha. */
data class PersonFilmographyUi(
    val personName: String,
    val isLoading: Boolean = true,
    val items: List<MediaItem> = emptyList(),
    val error: String? = null,
)

/** Estado inmutable del detalle. `playbackRequest` se consume una vez al navegar al player. */
data class DetailUiState(
    val playbackPreferences: com.akashiverse.core.model.PlaybackPreferences = com.akashiverse.core.model.PlaybackPreferences(),
    val isLoading: Boolean = true,
    val detail: MediaDetail? = null,
    val selectedSeason: Int? = null,
    val isFavorite: Boolean = false,
    val completedEpisodes: Set<String> = emptySet(),
    val inProgressEpisodeId: String? = null,
    val resumePositionMs: Long = 0L,
    val isMovieWatched: Boolean = false,
    val recommendations: List<MediaItem> = emptyList(),
    val franchiseOrder: FranchiseSortOrder = FranchiseSortOrder.RELEASE_ORDER,
    val personFilmography: PersonFilmographyUi? = null,
    val isResolving: Boolean = false,
    val streams: List<StreamSource> = emptyList(),
    val playbackRequest: StreamSource? = null,
    val error: String? = null,
) {
    val seasons: List<Season>
        get() = detail?.seasons.orEmpty()

    val primaryEpisode: Episode?
        get() {
            val all = allEpisodes()
            val selected = seasons.firstOrNull { it.number == selectedSeason }?.episodes.orEmpty().ifEmpty { all }
            if (selected.isEmpty()) return null
            val inProgress = inProgressEpisodeId
                ?.takeIf { it !in completedEpisodes }
                ?.let { id -> selected.firstOrNull { it.id == id } }
            if (inProgress != null) return inProgress
            if (completedEpisodes.isNotEmpty()) {
                val lastCompleted = selected.indexOfLast { it.id in completedEpisodes }
                if (lastCompleted >= 0) {
                    return selected.drop(lastCompleted + 1).firstOrNull { it.id !in completedEpisodes } ?: selected.first()
                }
                return selected.firstOrNull { it.id.startsWith("${detail?.id}:s") && it.id !in completedEpisodes }
                    ?: selected.firstOrNull { it.id !in completedEpisodes } ?: selected.first()
            }
            return selected.firstOrNull { it.id.startsWith("${detail?.id}:s") } ?: selected.first()
        }

    val primaryPlayLabel: String
        get() {
            val target = primaryEpisode
            if (target == null) {
                return if (resumePositionMs >= 5_000L) {
                    "Continuar (${formatHavenDuration(resumePositionMs)})"
                } else {
                    "Reproducir"
                }
            }
            if (inProgressEpisodeId == target.id && target.id !in completedEpisodes) {
                return "Continuar · T${target.season} E${target.number}"
            }
            if (completedEpisodes.isNotEmpty() && target != allEpisodes().firstOrNull()) {
                return "Siguiente · T${target.season} E${target.number}"
            }
            return "Ver · T${target.season} E${target.number}"
        }

    private fun allEpisodes(): List<Episode> =
        detail?.seasons?.flatMap { it.episodes }.orEmpty().ifEmpty { detail?.episodes.orEmpty() }
}
