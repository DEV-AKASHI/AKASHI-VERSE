package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.model.recommendationKey
import com.akashiverse.core.player.PlayerState
import org.junit.Assert.*
import org.junit.Test

class PostPlaybackTest {
    private val finished = PlayerUiState(isLoading = false, player = PlayerState(isEnded = true, hasRenderedFirstFrame = true))

    @Test fun onlyARealPlaybackEndShowsThePanel() {
        assertTrue(finished.shouldShowPostPlayback())
        assertFalse(finished.copy(player = finished.player.copy(isEnded = false)).shouldShowPostPlayback())
        assertFalse(finished.copy(player = finished.player.copy(hasRenderedFirstFrame = false)).shouldShowPostPlayback())
        assertFalse(finished.copy(player = finished.player.copy(isLive = true)).shouldShowPostPlayback())
        assertFalse(finished.copy(error = "source failed").shouldShowPostPlayback())
        assertFalse(finished.copy(isLoading = true).shouldShowPostPlayback())
        assertFalse(finished.copy(postPlaybackRecommendations = false).shouldShowPostPlayback())
    }

    @Test fun autoplayKeepsPriorityAndManualNextStillAllowsRecommendations() {
        val episode = finished.copy(nextEpisodeId = "show:s2:e3", autoPlayNextEpisode = true)
        assertFalse(episode.shouldShowPostPlayback())
        assertTrue(episode.shouldShowPostPlayback(autoplayCancelled = true))
        assertTrue(episode.copy(autoPlayNextEpisode = false).shouldShowPostPlayback())
    }

    @Test fun recommendationsExcludeTheCurrentTitleCompletedAndPrivateContent() {
        val detail = MediaDetail("movie:a", "Selected", year = 2024, type = MediaType.MOVIE)
        val candidates = listOf(
            MediaItem("movie:a", "Selected", year = 2024, type = MediaType.MOVIE),
            MediaItem("other:a", "Selected", year = 2024, type = MediaType.MOVIE),
            MediaItem("unknown:a", "Selected", type = MediaType.MOVIE),
            MediaItem("done", "Already finished", type = MediaType.MOVIE),
            MediaItem("other:done", "Already finished", type = MediaType.MOVIE),
            MediaItem("explore:private", "Private", type = MediaType.MOVIE),
            MediaItem("series:wrong", "Wrong type", type = MediaType.SERIES),
            MediaItem("new", "New", type = MediaType.MOVIE),
        )
        val result = selectPostPlaybackRecommendations(detail, candidates,
            listOf(WatchProgress("done", positionMs = 95, durationMs = 100, updatedAt = 1)), emptySet(), emptySet())
        assertEquals(listOf("new"), result.map { it.id })
    }

    @Test fun hiddenTitlesStayHiddenAcrossProvidersAndCanBeRestored() {
        val detail = MediaDetail("current", "Current", type = MediaType.MOVIE)
        val hidden = MediaItem("a:film", "A Movie", year = 2025, type = MediaType.MOVIE)
        val duplicate = hidden.copy(id = "b:film", rating = 9.0)
        assertTrue(selectPostPlaybackRecommendations(detail, listOf(duplicate), emptyList(), emptySet(), setOf(hidden.recommendationKey())).isEmpty())
        assertEquals(listOf(duplicate), selectPostPlaybackRecommendations(detail, listOf(duplicate), emptyList(), emptySet(), emptySet()))
    }

    @Test fun watchlistIsPrioritizedAndDuplicateSuggestionsCollapse() {
        val detail = MediaDetail("current", "Current", type = MediaType.MOVIE)
        val saved = MediaItem("saved", "Saved", type = MediaType.MOVIE, rating = 6.0)
        val other = MediaItem("other", "Other", type = MediaType.MOVIE, rating = 9.0)
        val result = selectPostPlaybackRecommendations(detail, listOf(other, saved, other.copy(id = "mirror")), emptyList(), setOf("saved"), emptySet())
        assertEquals(listOf("saved", "other"), result.map { it.id })
    }
}
