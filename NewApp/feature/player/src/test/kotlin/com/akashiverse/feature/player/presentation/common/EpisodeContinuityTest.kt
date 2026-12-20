package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.player.PlayerState
import org.junit.Assert.*
import org.junit.Test

class EpisodeContinuityTest {
    @Test fun `expired sleep timer prevents autoplay and post play while preserving progress`() {
        val base = state(55_000)
        val expired = base.copy(player = base.player.copy(sleepTimerExpired = true, isPlaying = false))
        assertFalse(expired.nextEpisodeNoticeVisible(false))
        assertFalse(expired.nextEpisodeCountdownRunning(false))
        assertFalse(expired.copy(player = expired.player.copy(isEnded = true)).shouldShowPostPlayback(true))
        assertEquals(base.player.positionMs, expired.player.positionMs)
    }
    private val source = StreamSource(url = "https://cdn.example/episode.mp4", format = StreamFormat.MP4)
    private fun state(remaining: Long, playing: Boolean = true) = PlayerUiState(
        isLoading = false, nextEpisodeId = "next", autoPlayNextEpisode = true,
        player = PlayerState(isPlaying = playing, hasRenderedFirstFrame = true,
            positionMs = 1_440_000L - remaining, durationMs = 1_440_000L, currentSource = source),
    )

    @Test fun `notice starts at 60 seconds and defaults countdown to 15 seconds while pausing during pause or buffering`() {
        assertEquals(15, PlayerUiState().autoNextCountdownSeconds)
        assertFalse(state(60_001).nextEpisodeNoticeVisible(false))
        assertTrue(state(60_000).nextEpisodeNoticeVisible(false))
        assertTrue(state(60_000).nextEpisodeCountdownRunning(false))
        assertFalse(state(59_000, playing = false).nextEpisodeCountdownRunning(false))
        assertFalse(state(59_000).copy(player = state(59_000).player.copy(isBuffering = true)).nextEpisodeCountdownRunning(false))
        assertFalse(state(59_000).nextEpisodeNoticeVisible(true))
        assertFalse(state(59_000).copy(autoPlayNextEpisode = false).nextEpisodeCountdownRunning(false))
        assertFalse(state(59_000).copy(isLoading = true).nextEpisodeNoticeVisible(false))
        assertFalse(state(59_000).copy(player = state(59_000).player.copy(error = "failed")).nextEpisodeNoticeVisible(false))
        assertFalse(state(59_000).copy(player = state(59_000).player.copy(isLive = true)).nextEpisodeNoticeVisible(false))
        assertFalse(state(59_000).copy(player = state(59_000).player.copy(durationMs = 60_000)).nextEpisodeNoticeVisible(false))
        assertTrue(state(0, playing = false).copy(player = state(0, false).player.copy(isEnded = true)).nextEpisodeCountdownRunning(false))
    }

    @Test fun `previous episode completes only once the requested successor actually renders and plays`() {
        val transition = PendingEpisodeCompletion("old", "next")
        assertFalse(transition.hasStarted("old", source, state(59_000).player))
        assertFalse(transition.hasStarted("next", source, state(59_000, false).player))
        assertFalse(transition.hasStarted("next", source, state(59_000).player.copy(hasRenderedFirstFrame = false)))
        assertFalse(transition.hasStarted("next", source, state(59_000).player.copy(currentSource = source.copy(url = "https://cdn.example/other.mp4"))))
        assertTrue(transition.hasStarted("next", source, state(59_000).player))
    }

    @Test fun `changing audio never advances or completes an episode`() {
        val changing = state(55_000).copy(player = state(55_000).player.copy(isSwitchingPlayback = true))
        assertFalse(changing.nextEpisodeNoticeVisible(false))
        assertFalse(changing.nextEpisodeCountdownRunning(false))
        assertFalse(PendingEpisodeCompletion("old", "next").hasStarted("next", source, changing.player))
        assertFalse(changing.copy(player = changing.player.copy(isEnded = true)).shouldShowPostPlayback(true))
    }
}
