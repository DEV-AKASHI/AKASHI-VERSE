package com.akashiverse.feature.history.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.WatchProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel internal constructor(
    private val libraryRepository: LibraryRepository,
    private val catalogRepository: CatalogRepository?,
    @Suppress("UNUSED_PARAMETER") private val constructorMarker: Unit,
) : ViewModel() {

    @Inject
    constructor(
        libraryRepository: LibraryRepository,
        catalogRepository: CatalogRepository,
    ) : this(libraryRepository, catalogRepository, Unit)

    constructor(libraryRepository: LibraryRepository) : this(libraryRepository, null, Unit)

    private val resolvedMeta = MutableStateFlow<Map<String, MediaItem>>(emptyMap())
    private val resolvedEpisodes = MutableStateFlow<Map<String, Episode>>(emptyMap())
    private val resolvingIds = ConcurrentHashMap.newKeySet<String>()

    private val homeCatalogFlow = catalogRepository?.observeHome() ?: flowOf(emptyList())

    val state: StateFlow<HistoryUiState> = combine(
        libraryRepository.observeHistory(),
        homeCatalogFlow,
        resolvedMeta,
        resolvedEpisodes,
    ) { history, sections, extraMeta, episodesById ->
        val catalog = sections.flatMap { it.items }.associateBy(MediaItem::id) + extraMeta
        val items = history.map { progress ->
            val mediaItem = catalog[progress.mediaId]
            if (mediaItem == null) {
                ensureMediaMetadata(progress.mediaId)
            }
            toHistoryItem(
                progress = progress,
                mediaItem = mediaItem,
                resolvedEpisode = progress.episodeId?.let(episodesById::get),
            )
        }
        HistoryUiState(isLoading = false, items = items)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = HistoryUiState(),
    )

    fun remove(mediaId: String) {
        viewModelScope.launch { libraryRepository.removeProgress(mediaId) }
    }

    fun clear() {
        viewModelScope.launch { libraryRepository.clearHistory() }
    }

    private fun ensureMediaMetadata(mediaId: String) {
        val repo = catalogRepository ?: return
        if (!resolvingIds.add(mediaId)) return
        viewModelScope.launch {
            repo.detail(mediaId).onSuccess { detail ->
                val item = MediaItem(
                    id = detail.id,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    backdropUrl = detail.backdropUrl,
                    year = detail.year,
                    rating = detail.rating,
                    type = detail.type,
                    providerId = detail.providerId,
                )
                resolvedMeta.update { it + (mediaId to item) }
                if (detail.episodes.isNotEmpty()) {
                    resolvedEpisodes.update { current ->
                        current + detail.episodes.associateBy(Episode::id)
                    }
                }
            }
        }
    }

    private fun toHistoryItem(
        progress: WatchProgress,
        mediaItem: MediaItem?,
        resolvedEpisode: Episode?,
    ): HistoryItem {
        val progressFraction = if (progress.durationMs > 0L) {
            (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val isCompleted = progressFraction >= COMPLETED_THRESHOLD
        val remainingLabel = formatRemainingLabel(
            positionMs = progress.positionMs,
            durationMs = progress.durationMs,
            isCompleted = isCompleted,
        )

        return HistoryItem(
            progress = progress,
            title = mediaItem?.title?.takeIf { it.isNotBlank() } ?: readableTitleFromId(progress.mediaId),
            posterUrl = mediaItem?.posterUrl ?: mediaItem?.backdropUrl,
            episodeLabel = formatEpisodeLabel(progress.episodeId, resolvedEpisode),
            progressFraction = progressFraction,
            remainingLabel = remainingLabel,
            isCompleted = isCompleted,
        )
    }

    private fun formatRemainingLabel(
        positionMs: Long,
        durationMs: Long,
        isCompleted: Boolean,
    ): String? {
        if (isCompleted) return "Completado"
        if (durationMs <= 0L || durationMs <= positionMs) return null

        val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
        val totalMinutes = remainingMs / MILLIS_PER_MINUTE
        return when {
            totalMinutes < 1L -> "Menos de 1 min"
            totalMinutes >= MINUTES_PER_HOUR -> {
                val hours = totalMinutes / MINUTES_PER_HOUR
                val mins = totalMinutes % MINUTES_PER_HOUR
                if (mins > 0L) "Quedan ${hours}h ${mins}m" else "Quedan ${hours}h"
            }
            else -> "Quedan $totalMinutes min"
        }
    }

    private fun formatEpisodeLabel(episodeId: String?, resolvedEpisode: Episode?): String? {
        if (resolvedEpisode != null) {
            return when {
                resolvedEpisode.season > 0 && resolvedEpisode.number > 0 ->
                    "Temporada ${resolvedEpisode.season} · Episodio ${resolvedEpisode.number}"
                resolvedEpisode.number > 0 ->
                    "Episodio ${resolvedEpisode.number}"
                else -> resolvedEpisode.title.takeIf { it.isNotBlank() }
            }
        }
        val raw = episodeId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        SEASON_EPISODE_REGEX.find(raw)?.let { match ->
            val season = match.groupValues[1].toIntOrNull()
            val episode = match.groupValues[2].toIntOrNull()
            if (season != null && episode != null) {
                return "Temporada $season · Episodio $episode"
            }
        }
        EPISODE_ONLY_REGEX.find(raw)?.let { match ->
            val episode = match.groupValues[1].toIntOrNull()
            if (episode != null) {
                return "Episodio $episode"
            }
        }
        return readableTitleFromId(raw)
    }

    private fun readableTitleFromId(rawId: String): String {
        val slug = rawId.substringAfterLast(':').substringAfterLast('/')
        if (slug.isBlank()) return rawId
        return slug
            .replace('-', ' ')
            .replace('_', ' ')
            .trim()
            .split(Regex("\\s+"))
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
            }
            .ifBlank { rawId }
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        const val COMPLETED_THRESHOLD = 0.95f
        const val MILLIS_PER_MINUTE = 60_000L
        const val MINUTES_PER_HOUR = 60L
        val SEASON_EPISODE_REGEX = Regex("(?:^|[:_-])s(\\d+)[:_-]?e(\\d+)(?:$|[:_-])", RegexOption.IGNORE_CASE)
        val EPISODE_ONLY_REGEX = Regex("(?:^|[:_-])e(?:p(?:isode)?)?[:_-]?(\\d+)(?:$|[:_-])", RegexOption.IGNORE_CASE)
    }
}
