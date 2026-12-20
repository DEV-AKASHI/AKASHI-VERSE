package com.akashiverse.feature.livetv.presentation.common

import com.akashiverse.core.model.SportsAgendaEvent
import com.akashiverse.core.model.SportsSignalOption
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SportsEventsUiStateTest {

    @Test
    fun `hasActivePlayback is true only when event and signal ids are both set`() {
        val empty = SportsEventsUiState()
        assertFalse(empty.hasActivePlayback)

        val active = SportsEventsUiState(
            activeEventId = "diary-1",
            activeSignalId = "emb-1",
            activeSignalTitle = "Copa Mundial Sub-17: España vs Fiyi · DSports | HD",
        )
        assertTrue(active.hasActivePlayback)
    }

    @Test
    fun `sports agenda event holds exclusive signal list`() {
        val event = SportsAgendaEvent(
            id = "diary-43447",
            title = "Copa Mundial Sub-17: España vs Fiyi",
            league = "Amistosos Paises",
            time = "06:30",
            options = listOf(
                SportsSignalOption(id = "emb-1", label = "DSports", embedUrl = "https://tvf90.com/1.php?stream=dsports"),
            ),
        )
        assertTrue(event.options.size == 1)
    }
}
