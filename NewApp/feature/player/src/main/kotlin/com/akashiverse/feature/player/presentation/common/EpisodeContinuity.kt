package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.player.PlayerState

internal const val ENDING_NOTICE_MS = 60_000L

internal fun PlayerUiState.nextEpisodeNoticeVisible(cancelled: Boolean): Boolean =
    !cancelled && nextEpisodeId != null && !isLoading && error == null && player.error == null &&
        !player.isLive && !player.isSwitchingPlayback && !player.sleepTimerExpired && player.hasRenderedFirstFrame &&
        (player.isEnded || (player.durationMs > ENDING_NOTICE_MS &&
            player.positionMs > 0 && (player.durationMs - player.positionMs).coerceAtLeast(0) <= ENDING_NOTICE_MS))

internal fun PlayerUiState.nextEpisodeCountdownRunning(cancelled: Boolean): Boolean =
    nextEpisodeNoticeVisible(cancelled) && autoPlayNextEpisode && !player.isBuffering &&
        (player.isPlaying || player.isEnded)

internal data class PendingEpisodeCompletion(val previousEpisodeId: String, val nextEpisodeId: String) {
    fun hasStarted(activeEpisodeId: String?, selectedSource: StreamSource?, player: PlayerState): Boolean =
        activeEpisodeId == nextEpisodeId && !player.isSwitchingPlayback && player.isPlaying && player.hasRenderedFirstFrame &&
            player.error == null && selectedSource != null && player.currentSource?.url == selectedSource.url
}
