package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeNavigationTest {
    @Test
    fun newEpisodeCardsPlayTheirExactEpisodeAndKeepTheParentShowForDetails() {
        val cases = listOf(
            Triple(HomeSectionKey.NEW_SERIES_EPISODES, MediaType.SERIES, "peliapi:series@seriesflix:show:s2:e5"),
            Triple(HomeSectionKey.NEW_ANIME_EPISODES, MediaType.ANIME, "peliapi:anime@jkanime:show:s3:e10"),
        )
        cases.forEach { (section, type, id) ->
            val openedMedia = mutableListOf<String>()
            val playedEpisodes = mutableListOf<Triple<String, String, String>>()
            val item = MediaItem(id = id, title = "Selected show", type = type)

            item.openFromHomeSection(
                section,
                onOpenMedia = { openedMedia.add(it) },
                onPlayEpisode = { mediaId, episodeId, title -> playedEpisodes.add(Triple(mediaId, episodeId, title)) },
            )

            assertEquals(emptyList<String>(), openedMedia)
            assertEquals(listOf(Triple(id.substringBeforeLast(":s"), id, "Selected show")), playedEpisodes)
        }
    }

    @Test
    fun catalogCardsKeepOpeningTheirPreview() {
        val item = MediaItem(id = "peliapi:series@seriesflix:show", title = "Show", type = MediaType.SERIES)
        val openedMedia = mutableListOf<String>()
        val playedEpisodes = mutableListOf<String>()

        item.openFromHomeSection(
            HomeSectionKey.NEW_SERIES,
            onOpenMedia = { openedMedia.add(it) },
            onPlayEpisode = { _, episodeId, _ -> playedEpisodes.add(episodeId) },
        )

        assertEquals(listOf(item.id), openedMedia)
        assertEquals(emptyList<String>(), playedEpisodes)
    }

    @Test
    fun anEntryWithoutAnEpisodeNeverStartsAnArbitraryEpisode() {
        val item = MediaItem(id = "peliapi:anime@jkanime:show", title = "Anime", type = MediaType.ANIME)
        val openedMedia = mutableListOf<String>()
        val playedEpisodes = mutableListOf<String>()

        item.openFromHomeSection(
            HomeSectionKey.NEW_ANIME_EPISODES,
            onOpenMedia = { openedMedia.add(it) },
            onPlayEpisode = { _, episodeId, _ -> playedEpisodes.add(episodeId) },
        )

        assertEquals(listOf(item.id), openedMedia)
        assertEquals(emptyList<String>(), playedEpisodes)
    }
}
