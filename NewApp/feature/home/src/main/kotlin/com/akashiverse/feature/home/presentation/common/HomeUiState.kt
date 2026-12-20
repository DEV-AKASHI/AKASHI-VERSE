package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.WatchProgress

/** Ordenamiento disponible en la sección dedicada de Filtros. */
enum class HomeSortOrder(val label: String) {
    DEFAULT("Destacados"),
    RECENT("Más recientes"),
    TOP_RATED("Mejor calificados"),
    TITLE_ASC("A - Z"),
}

/** Estado de filtros seleccionados por el usuario en Inicio. */
data class HomeFilterState(
    val type: MediaType? = null,
    val genre: String? = null,
    val sortOrder: HomeSortOrder = HomeSortOrder.DEFAULT,
) {
    val activeCount: Int
        get() = (if (type != null) 1 else 0) +
            (if (genre != null) 1 else 0) +
            (if (sortOrder != HomeSortOrder.DEFAULT) 1 else 0)

    val isActive: Boolean get() = activeCount > 0
}

/** Ítem de «Continuar viendo» con lo mínimo para pintar la fila en móvil y TV. */
data class ContinueWatchingItem(
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val progress: WatchProgress,
)

/** Clave de sección para navegar a la vista dedicada desde "Ver más ›". */
enum class HomeSectionKey(val title: String) {
    NEW_EPISODES("Nuevos capítulos"),
    NEW_SERIES_EPISODES("Nuevos capítulos de series"),
    NEW_ANIME_EPISODES("Nuevos capítulos de anime"),
    RECENT_MOVIES("Películas recientes"),
    NEW_SERIES("Series del catálogo"),
    NEW_ANIME("Anime del catálogo"),
    TOP_10("Mejor valorados · Top 10"),
    TOP_OF_MOMENT("Más títulos destacados"),
    MOST_VIEWED("Para descubrir"),
    RECOMMENDED("Recomendado para ti"),
    UHD_4K("4K UHD"),
}

/** Estado inmutable del inicio. El `hero` nunca supera cinco ítems. */
data class HomeUiState(
    val playbackPreferences: com.akashiverse.core.model.PlaybackPreferences = com.akashiverse.core.model.PlaybackPreferences(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val heroItems: List<MediaItem> = emptyList(),
    val sections: List<CatalogSection> = emptyList(),
    val continueWatching: List<ContinueWatchingItem> = emptyList(),
    val recommendedItems: List<MediaItem> = emptyList(),
    val recommendationContextTitle: String? = null,
    val topTenItems: List<Pair<Int, MediaItem>> = emptyList(),
    val topOfMomentItems: List<MediaItem> = emptyList(),
    val mostViewedItems: List<MediaItem> = emptyList(),
    val filter: HomeFilterState = HomeFilterState(),
    val availableGenres: List<String> = emptyList(),
    val filteredItems: List<MediaItem> = emptyList(),
    val error: String? = null,
) {
    val episodeSections: List<CatalogSection>
        get() {
            val updates = sections.filter { it.isEpisodeUpdates }.flatMap { it.items }
            return listOf(HomeSectionKey.NEW_SERIES_EPISODES, HomeSectionKey.NEW_ANIME_EPISODES).map { key ->
                val type = if (key == HomeSectionKey.NEW_SERIES_EPISODES) MediaType.SERIES else MediaType.ANIME
                CatalogSection(
                    id = "home:episodes:${type.name.lowercase()}",
                    title = key.title,
                    items = updates.filter { it.type == type && it.episodeReleaseLabel != null }.distinctBy { it.id },
                )
            }
        }

    fun episodesFor(key: HomeSectionKey): List<MediaItem> = when (key) {
        HomeSectionKey.NEW_SERIES_EPISODES -> episodeSections[0].items
        HomeSectionKey.NEW_ANIME_EPISODES -> episodeSections[1].items
        HomeSectionKey.NEW_EPISODES -> episodeSections.flatMap { it.items }
        else -> emptyList()
    }

    val uhd4kItems: List<MediaItem>
        get() = sections.filter { it.id.endsWith(":uhd4k") }.flatMap { it.items }.distinctBy { it.id }

    val catalogSections: List<CatalogSection>
        get() = sections.filterNot { it.isEpisodeUpdates || it.id.endsWith(":uhd4k") }

    val isEmpty: Boolean
        get() = !isLoading && sections.isEmpty() && continueWatching.isEmpty()
}

internal val HomeSectionKey.isEpisodeSection: Boolean
    get() = this == HomeSectionKey.NEW_EPISODES || this == HomeSectionKey.NEW_SERIES_EPISODES || this == HomeSectionKey.NEW_ANIME_EPISODES

internal val CatalogSection.isEpisodeUpdates: Boolean
    get() = id.contains(":episodes:")

private val episodeSuffix = Regex(":s([0-9]+):e([0-9]+)$")

internal val MediaItem.episodeReleaseLabel: String?
    get() = episodeSuffix.find(id)?.let { "T${it.groupValues[1]} · Ep. ${it.groupValues[2]}" }

internal val MediaItem.releaseMediaId: String
    get() = id.replace(episodeSuffix, "")

/** Only known release years qualify; an unknown date is never advertised as a premiere. */
internal fun List<MediaItem>.recentReleases(currentYear: Int = java.time.Year.now().value): List<MediaItem> =
    filter { it.year != null && it.year in (currentYear - 1)..currentYear }
        .distinctBy { it.id }
        .sortedByDescending { it.year }

