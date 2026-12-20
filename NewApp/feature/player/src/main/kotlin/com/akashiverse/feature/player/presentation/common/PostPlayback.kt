package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.model.recommendationKey

internal fun PlayerUiState.shouldShowPostPlayback(autoplayCancelled: Boolean = false): Boolean =
    postPlaybackRecommendations && player.isEnded && player.hasRenderedFirstFrame && !player.isLive && !isLoading &&
        error == null && player.error == null && !player.isSwitchingPlayback && !player.sleepTimerExpired &&
        (nextEpisodeId == null || !autoPlayNextEpisode || autoplayCancelled)

internal fun selectPostPlaybackRecommendations(
    detail: MediaDetail,
    candidates: List<MediaItem>,
    history: List<WatchProgress>,
    favoriteIds: Set<String>,
    hiddenKeys: Set<String>,
    limit: Int = 12,
): List<MediaItem> {
    val completed = history.filter { it.durationMs > 0 && it.positionMs >= it.durationMs * 0.9 }.map { it.mediaId }.toSet()
    val current = MediaItem(id = detail.id, title = detail.title, year = detail.year, type = detail.type).recommendationKey()
    val completedKeys = candidates.filter { it.id in completed }.map { it.recommendationKey() }.toSet()
    val related = detail.relatedTitles.map { it.id }.toSet()
    return candidates.asSequence()
        .filter { it.type == detail.type && it.type != MediaType.LIVE }
        .filter { it.id.startsWith("explore:") == detail.id.startsWith("explore:") }
        .filter { item -> item.id != detail.id && item.id !in completed && item.recommendationKey() !in completedKeys &&
            !(item.recommendationKey().substringBeforeLast(':') == current.substringBeforeLast(':') &&
                (item.year == null || detail.year == null || item.year == detail.year)) }
        .filter { it.id !in hiddenKeys && it.recommendationKey() !in hiddenKeys }
        .sortedWith(compareByDescending<MediaItem> { it.id in related }
            .thenByDescending { it.id in favoriteIds }.thenByDescending { it.rating ?: 0.0 })
        .distinctBy { it.recommendationKey() }
        .take(limit.coerceAtLeast(0)).toList()
}
