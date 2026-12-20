package com.akashiverse.feature.detail.presentation.common

import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.Season
import org.junit.Assert.assertEquals
import org.junit.Test

class SeasonPlaybackSelectionTest {
    @Test fun `abrir la segunda parte comienza en su episodio local y no en la primera parte`() {
        val firstPart = Episode("anime:demo-2:s2:e1", 1, 2, "Parte uno")
        val secondPart = Episode("anime:demo-2-part-2:s2:e1", 13, 2, "Parte dos")
        val detail = MediaDetail(id = "anime:demo-2-part-2", title = "Demo 2nd Season Part 2", type = MediaType.ANIME,
            seasons = listOf(Season(2, "Temporada 2", listOf(firstPart, secondPart))))
        assertEquals(secondPart.id, DetailUiState(detail = detail, selectedSeason = 2).primaryEpisode?.id)
        val following = Episode("anime:demo-2-part-2:s2:e2", 14, 2, "Continuación")
        val continued = detail.copy(seasons = listOf(Season(2, "Temporada 2", listOf(firstPart, secondPart, following))))
        assertEquals(following.id, DetailUiState(detail = continued, selectedSeason = 2,
            completedEpisodes = setOf(secondPart.id)).primaryEpisode?.id)
    }
    @Test fun `la accion principal reproduce la temporada seleccionada y no el primer episodio global`() {
        val first = Episode(id = "anime:first:s1:e1", number = 1, season = 1, title = "Inicio")
        val second = Episode(id = "anime:second:s2:e1", number = 1, season = 2, title = "Nuevo inicio")
        val detail = MediaDetail(id = "anime:second", title = "Demo 2nd Season", type = MediaType.ANIME,
            seasons = listOf(Season(1, "Temporada 1", listOf(first)), Season(2, "Temporada 2", listOf(second))))
        val state = DetailUiState(detail = detail, selectedSeason = 2, inProgressEpisodeId = first.id)
        assertEquals(second.id, state.primaryEpisode?.id)
    }
}
