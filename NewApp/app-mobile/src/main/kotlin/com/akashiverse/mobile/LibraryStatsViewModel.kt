package com.akashiverse.mobile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.WatchProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class FollowingItemUi(
    val mediaId: String,
    val title: String,
    val posterUrl: String?,
    val episodeLabel: String,
    val progress: WatchProgress,
)

data class LibraryStatsUiState(
    val moviesWatchedCount: Int = 0,
    val episodesInProgressCount: Int = 0,
    val totalMinutesWatched: Long = 0L,
    val favoritesCount: Int = 0,
    val recent7DaysCount: Int = 0,
    val recent30DaysCount: Int = 0,
    val topGenres: List<Pair<String, Int>> = emptyList(),
    val following: List<FollowingItemUi> = emptyList(),
)

/**
 * Estadísticas personales calculadas exclusivamente desde Room (`watch_history`, `favorites`
 * y caché de catálogo), sin cifras estimadas ni inventadas.
 */
@HiltViewModel
class LibraryStatsViewModel @Inject constructor(
    libraryRepository: LibraryRepository,
    catalogRepository: CatalogRepository,
) : ViewModel() {

    val state: StateFlow<LibraryStatsUiState> = combine(
        libraryRepository.observeHistory(),
        libraryRepository.observeFavorites(),
        catalogRepository.observeHome(),
    ) { history, favorites, sections ->
        val allItems = sections.flatMap { it.items }.associateBy { it.id }
        val now = System.currentTimeMillis()
        val weekAgo = now - 7L * 24L * 60L * 60L * 1000L
        val monthAgo = now - 30L * 24L * 60L * 60L * 1000L

        val totalMinutes = history.sumOf { it.positionMs.coerceAtLeast(0L) } / 60_000L
        val moviesWatched = history.count { progress ->
            val type = allItems[progress.mediaId]?.type
            val isMovie = type == MediaType.MOVIE || progress.mediaId.contains(":movie:", ignoreCase = true)
            isMovie && progress.durationMs > 0L && progress.positionMs >= (progress.durationMs * 0.90).toLong()
        }

        val following = history.mapNotNull { progress ->
            val item = allItems[progress.mediaId]
            val isEpisodic = progress.episodeId != null ||
                item?.type == MediaType.SERIES ||
                item?.type == MediaType.ANIME ||
                progress.mediaId.contains(":series:", ignoreCase = true) ||
                progress.mediaId.contains(":anime:", ignoreCase = true)
            if (!isEpisodic) return@mapNotNull null
            val epLabel = progress.episodeId?.let { id ->
                Regex(":s(\\d+):e(\\d+)").find(id)?.let { m ->
                    "Último visto: T${m.groupValues[1]} · Cap. ${m.groupValues[2]}"
                }
            } ?: "En seguimiento"
            FollowingItemUi(
                mediaId = progress.mediaId,
                title = item?.title ?: progress.mediaId.substringAfterLast(':').replace('-', ' '),
                posterUrl = item?.posterUrl,
                episodeLabel = epLabel,
                progress = progress,
            )
        }

        val typeCounts = history.mapNotNull { progress ->
            when {
                progress.mediaId.contains(":anime:", ignoreCase = true) -> "Anime"
                progress.mediaId.contains(":series:", ignoreCase = true) -> "Series"
                progress.mediaId.contains(":movie:", ignoreCase = true) -> "Películas"
                else -> allItems[progress.mediaId]?.type?.name
            }
        }.groupingBy { it }.eachCount().toList().sortedByDescending { it.second }

        LibraryStatsUiState(
            moviesWatchedCount = moviesWatched,
            episodesInProgressCount = following.size,
            totalMinutesWatched = totalMinutes,
            favoritesCount = favorites.size,
            recent7DaysCount = history.count { it.updatedAt >= weekAgo },
            recent30DaysCount = history.count { it.updatedAt >= monthAgo },
            topGenres = typeCounts,
            following = following,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryStatsUiState(),
    )
}
