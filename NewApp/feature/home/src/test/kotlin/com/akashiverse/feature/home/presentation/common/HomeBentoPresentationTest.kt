package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeBentoPresentationTest {
    @Test
    fun tilesKeepSeriesAndAnimeReleasesSeparateAndCountOnlyDistinctReceivedEpisodes() {
        val series = MediaItem("series:show:s2:e4", "Series", type = MediaType.SERIES)
        val anime = MediaItem("anime:show:s1:e8", "Anime", type = MediaType.ANIME)
        val catalogOnly = MediaItem("series:catalog", "Catalog", type = MediaType.SERIES)
        val state = HomeUiState(sections = listOf(CatalogSection(
            id = "provider:episodes:all", title = "Feed", items = listOf(series, anime, series, catalogOnly),
        )))

        val tiles = homeBentoTiles(state)

        assertEquals(listOf(HomeSectionKey.NEW_SERIES_EPISODES, HomeSectionKey.NEW_ANIME_EPISODES), tiles.map { it.section })
        assertEquals(listOf(series, anime), tiles.map { it.sample })
        assertEquals(listOf(1, 1), tiles.map { it.count })
    }

    @Test
    fun missingReleasesUseFunctionalCatalogDestinationsWithoutInventingEpisodeCounts() {
        val unknownDateMovie = MediaItem("movie:undated", "Undated", type = MediaType.MOVIE)
        val anime = MediaItem("anime:catalog", "Anime", type = MediaType.ANIME)
        val state = HomeUiState(sections = listOf(CatalogSection(
            id = "catalog", title = "Catalog", items = listOf(unknownDateMovie, anime),
        )))

        val tiles = homeBentoTiles(state)

        assertEquals(HomeSectionKey.RECENT_MOVIES, tiles[0].section)
        assertNull(tiles[0].sample)
        assertNull(tiles[0].count)
        assertEquals(HomeSectionKey.NEW_ANIME, tiles[1].section)
        assertEquals(anime, tiles[1].sample)
        assertNull(tiles[1].count)
    }

    @Test
    fun oneMissingFeedDoesNotHideTheOtherReleaseDestination() {
        val anime = MediaItem("anime:show:s3:e10", "Anime", type = MediaType.ANIME)
        val state = HomeUiState(sections = listOf(CatalogSection(
            id = "provider:episodes:anime", title = "Feed", items = listOf(anime),
        )))

        val tiles = homeBentoTiles(state)

        assertEquals(HomeSectionKey.RECENT_MOVIES, tiles[0].section)
        assertEquals(HomeSectionKey.NEW_ANIME_EPISODES, tiles[1].section)
        assertEquals(anime.id, tiles[1].sample?.id)
    }
}
