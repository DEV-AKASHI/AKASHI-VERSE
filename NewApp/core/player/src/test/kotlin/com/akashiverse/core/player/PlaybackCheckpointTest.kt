package com.akashiverse.core.player

import org.junit.Assert.*
import org.junit.Test

class PlaybackCheckpointTest {
    @Test fun `a successful switch cannot silently restart a five minute session at zero`() {
        val paused = PlaybackCheckpoint(300_000, 900_000, false, 1f)
        assertFalse(paused.acceptsPosition(0, 10_000))
        assertFalse(paused.acceptsPosition(302_000, 10_000))
        assertTrue(paused.acceptsPosition(300_001, 10_000))
        val playing = paused.copy(playWhenReady = true, speed = 1.5f)
        assertTrue(playing.acceptsPosition(303_000, 2_000))
        assertFalse(playing.acceptsPosition(310_000, 2_000))
    }
    @Test fun `five minute paused handoff keeps position intent and speed`() {
        val checkpoint = PlaybackCheckpoint(300_000L, 1_440_000L, false, 1.5f)
        assertEquals(300_000L, checkpoint.startPositionMs)
        assertFalse(checkpoint.playWhenReady)
        assertEquals(1.5f, checkpoint.speed)
        assertTrue(checkpoint.acceptsDuration(1_450_000L))
    }
    @Test fun `zero stays zero instead of restoring old watch progress`() {
        assertEquals(0L, PlaybackCheckpoint(0L, 100_000L, true, 1f).startPositionMs)
    }
    @Test fun `incompatible cut or a version shorter than current position is rejected`() {
        assertFalse(PlaybackCheckpoint(300_000L, 1_440_000L, true, 1f).acceptsDuration(900_000L))
        assertFalse(PlaybackCheckpoint(1_430_000L, 1_440_000L, false, 1f).acceptsDuration(1_420_000L))
        assertTrue(PlaybackCheckpoint(0L, 0L, true, 1f).acceptsDuration(0L))
    }
}
