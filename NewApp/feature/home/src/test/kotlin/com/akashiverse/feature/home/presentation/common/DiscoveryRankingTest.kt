package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import org.junit.Assert.*
import org.junit.Test

class DiscoveryRankingTest {
    @Test fun seasonCardsDoNotConsumeTheEntireRecommendationRow() {
        val base = MediaItem("one", "Example", type = MediaType.ANIME, year = 2018)
        val items = listOf(base, base.copy(id = "two", title = "Example 2nd Season", year = 2021),
            MediaItem("movie", "Example 2", type = MediaType.MOVIE))
        assertEquals(listOf("one", "movie"), diverseDiscovery(items, emptyMap(), 10).map { it.id })
    }
    @Test fun preferenceRanksTheFirstItemWithoutRemovingOtherTypes() {
        val items = (1..5).map { MediaItem("a$it", "Anime $it", type = MediaType.ANIME) } +
            MediaItem("movie", "Movie", type = MediaType.MOVIE) + MediaItem("series", "Series", type = MediaType.SERIES)
        val result = diverseDiscovery(items, mapOf(MediaType.ANIME to 10), 4)
        assertEquals(MediaType.ANIME, result.first().type)
        assertTrue(result.any { it.type == MediaType.MOVIE })
        assertTrue(result.any { it.type == MediaType.SERIES })
    }
    @Test fun movieRemakesAndSequelsRemainDistinctAndPrivateTitlesStayOut() {
        val movie = MediaItem("a", "Dune", type = MediaType.MOVIE, year = 1984)
        val items = listOf(movie, movie.copy(id = "b", year = 2021), movie.copy(id = "c", title = "Dune 2"),
            movie.copy(id = "explore:secret", title = "Private"))
        assertEquals(listOf("a", "b", "c"), diverseDiscovery(items, emptyMap(), 10).map { it.id })
        assertTrue(diverseDiscovery(items, emptyMap(), 0).isEmpty())
    }
}
