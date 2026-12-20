package com.akashiverse.tv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class TvLibraryStatsUiState(
    val moviesWatchedCount: Int = 0,
    val episodesInProgressCount: Int = 0,
    val totalMinutesWatched: Long = 0L,
    val favoritesCount: Int = 0,
    val recent7DaysCount: Int = 0,
    val recent30DaysCount: Int = 0,
    val topGenres: List<Pair<String, Int>> = emptyList(),
)

@HiltViewModel
class TvLibraryStatsViewModel @Inject constructor(
    libraryRepository: LibraryRepository,
    catalogRepository: CatalogRepository,
) : ViewModel() {

    val state: StateFlow<TvLibraryStatsUiState> = combine(
        libraryRepository.observeHistory(),
        libraryRepository.observeFavorites(),
        catalogRepository.observeHome(),
    ) { history, favorites, sections ->
        val catalogMap = sections.flatMap { it.items }.associateBy { it.id }
        val sectionGenreById = buildMap {
            for (section in sections) {
                val clean = section.title.trim()
                if (clean.isEmpty()) continue
                for (item in section.items) put(item.id, clean)
            }
        }
        val now = System.currentTimeMillis()
        val weekAgo = now - 7L * 24L * 60L * 60L * 1000L
        val monthAgo = now - 30L * 24L * 60L * 60L * 1000L

        var moviesCount = 0
        var episodesCount = 0
        var totalMs = 0L
        val genreCounts = linkedMapOf<String, Int>()

        for (p in history) {
            totalMs += p.positionMs.coerceAtLeast(0L)
            val item = catalogMap[p.mediaId]
            val isCompleted = p.durationMs > 0L && p.positionMs >= (p.durationMs * 0.90).toLong()
            if (p.episodeId != null || item?.type == MediaType.SERIES || item?.type == MediaType.ANIME) {
                episodesCount += 1
            } else if (isCompleted) {
                moviesCount += 1
            }
            val genre = sectionGenreById[p.mediaId]
            if (genre != null) genreCounts[genre] = (genreCounts[genre] ?: 0) + 1
        }

        TvLibraryStatsUiState(
            moviesWatchedCount = moviesCount,
            episodesInProgressCount = episodesCount,
            totalMinutesWatched = totalMs / 60_000L,
            favoritesCount = favorites.size,
            recent7DaysCount = history.count { it.updatedAt >= weekAgo },
            recent30DaysCount = history.count { it.updatedAt >= monthAgo },
            topGenres = genreCounts.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { it.key to it.value },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TvLibraryStatsUiState(),
    )
}
