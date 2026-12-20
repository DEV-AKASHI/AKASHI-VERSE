package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentReleasesTest {
    @Test
    fun `estrenos no inventan fechas ni incluyen titulos futuros o antiguos`() {
        val items = listOf(null, 1999, 2025, 2026, 2027).map {
            MediaItem(id = "movie:$it", title = "Title $it", year = it, type = MediaType.MOVIE)
        }
        assertEquals(listOf(2026, 2025), items.recentReleases(2026).map { it.year })
        assertEquals(listOf(2027, 2026), items.recentReleases(2027).map { it.year })
    }
}
