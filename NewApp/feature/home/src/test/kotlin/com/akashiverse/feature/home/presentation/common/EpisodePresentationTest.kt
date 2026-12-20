package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodePresentationTest {
    @Test
    fun bothEpisodeSectionsExistEvenIfOneProviderHasNotReturnedData() {
        val anime = MediaItem(id = "anime@jkanime:show:s1:e8", title = "Anime", type = MediaType.ANIME)
        val state = HomeUiState(sections = listOf(CatalogSection(
            id = "peliapi:episodes:anime", title = "Nuevos capítulos · Anime", items = listOf(anime),
        )))
        assertEquals(listOf("Nuevos capítulos de series", "Nuevos capítulos de anime"), state.episodeSections.map { it.title })
        assertEquals(emptyList<MediaItem>(), state.episodeSections[0].items)
        assertEquals(listOf(anime), state.episodeSections[1].items)
    }

    @Test
    fun seeMoreNeverCombinesSeriesEpisodesWithAnimeEpisodes() {
        val series = MediaItem(id = "series@seriesflix:show:s2:e4", title = "Series", type = MediaType.SERIES)
        val anime = MediaItem(id = "anime@jkanime:anime:s3:e10", title = "Anime", type = MediaType.ANIME)
        val catalog = MediaItem(id = "series@seriesflix:catalog-only", title = "Catalog", type = MediaType.SERIES)
        val state = HomeUiState(sections = listOf(CatalogSection(
            id = "peliapi:episodes:all", title = "Feed", items = listOf(anime, series, anime, catalog),
        )))

        assertEquals(listOf(series), state.episodesFor(HomeSectionKey.NEW_SERIES_EPISODES))
        assertEquals(listOf(anime), state.episodesFor(HomeSectionKey.NEW_ANIME_EPISODES))
    }

    @Test
    fun emptyFeedKeepsBothNamedSectionsAvailableForRetry() {
        val sections = HomeUiState().episodeSections
        assertEquals(2, sections.size)
        assertEquals(listOf("home:episodes:series", "home:episodes:anime"), sections.map { it.id })
        assertEquals(listOf(0, 0), sections.map { it.items.size })
    }

    @Test
    fun episodeCardOpensItsOwnShowAndDisplaysTheActualSeasonAndEpisode() {
        val item = MediaItem(id = "peliapi:anime@jkanime:ranma-3rd-season:s3:e10", title = "Ranma", type = MediaType.ANIME)
        assertEquals("T3 · Ep. 10", item.episodeReleaseLabel)
        assertEquals("peliapi:anime@jkanime:ranma-3rd-season", item.releaseMediaId)
    }

    @Test
    fun ordinaryTitlesNeverAcquireAnEpisodeBadge() {
        val item = MediaItem(id = "series@pelisplus:show", title = "Show", type = MediaType.SERIES)
        assertNull(item.episodeReleaseLabel)
        assertEquals(item.id, item.releaseMediaId)
    }
}
