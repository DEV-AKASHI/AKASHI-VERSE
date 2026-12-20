package com.akashiverse.core.data

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogArtworkCacheTest {
    @Test
    fun `guardar catalogo conserva el fondo panoramico y los metadatos de estreno`() {
        val item = MediaItem(id = "movie:demo", title = "Demo", type = MediaType.MOVIE,
            posterUrl = "https://image.tmdb.org/t/p/original/poster.jpg",
            backdropUrl = "https://image.tmdb.org/t/p/original/backdrop.jpg",
            overview = "Synopsis", year = 2026, rating = 8.5, providerId = "peliapi")
        val sections = listOf(CatalogSection(id = "movies", title = "Películas", items = listOf(item)))
        assertEquals(sections, EntityMappers.sections(EntityMappers.catalogCache(sections)))
    }
}
