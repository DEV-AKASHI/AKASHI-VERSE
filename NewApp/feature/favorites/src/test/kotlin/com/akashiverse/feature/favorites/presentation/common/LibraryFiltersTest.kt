package com.akashiverse.feature.favorites.presentation.common

import com.akashiverse.core.model.*
import org.junit.Assert.*
import org.junit.Test

class LibraryFiltersTest {
    @Test fun `filters use identity type rather than title words or collection names`() {
        fun favorite(id: String, kind: FavoriteKind = FavoriteKind.VOD) = Favorite(id, kind, "Anime película serie")
        assertEquals(MediaType.MOVIE, favorite("peliapi:movie:one").libraryType())
        assertEquals(MediaType.SERIES, favorite("peliapi:series:one").libraryType())
        assertEquals(MediaType.ANIME, favorite("peliapi:anime:one").libraryType())
        assertEquals(MediaType.LIVE, favorite("channel-one", FavoriteKind.CHANNEL).libraryType())
        assertNull(favorite("legacy-unknown-id").libraryType())
    }
}
