package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerResumeTest {

    @Test
    fun `ignora avance menor a 5 segundos o casi terminado`() {
        val early = WatchProgress("m1", null, positionMs = 3_000L, durationMs = 120_000L, updatedAt = 1L)
        assertEquals(0L, PlayerViewModel.computeResumePositionMs(early, null))

        val finished = WatchProgress("m1", null, positionMs = 115_000L, durationMs = 120_000L, updatedAt = 1L)
        assertEquals(0L, PlayerViewModel.computeResumePositionMs(finished, null))
    }

    @Test
    fun `reanuda cuando el progreso es valido y coincide el episodio`() {
        val saved = WatchProgress("s1", "s1:s1:e3", positionMs = 45_000L, durationMs = 1_200_000L, updatedAt = 1L)
        assertEquals(45_000L, PlayerViewModel.computeResumePositionMs(saved, "s1:s1:e3"))
        assertEquals(0L, PlayerViewModel.computeResumePositionMs(saved, "s1:s1:e4"))
    }

    @Test
    fun `marca episodio como visto al alcanzar el 90 por ciento`() {
        assertEquals(false, PlayerViewModel.isEpisodeCompleted(80_000L, 100_000L))
        assertEquals(true, PlayerViewModel.isEpisodeCompleted(90_000L, 100_000L))
        assertEquals(false, PlayerViewModel.isEpisodeCompleted(10_000L, 0L))
    }

    @Test
    fun `formatea nombres de servidor con marca Haven Server`() {
        assertEquals("Haven Server 1 · 1080p", havenServerLabel(0, "1080p"))
        assertEquals("Haven Server 2", havenServerLabel(1, "voe"))
        assertEquals("Haven Server 3", havenServerLabel(2, null))
    }
}
