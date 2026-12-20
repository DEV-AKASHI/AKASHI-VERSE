package com.akashiverse.core.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleTimingTest {
    @Test
    fun `positive delay and negative advance move both cue boundaries in media time`() {
        // A cue at [5s, 7s) must play at [7s, 9s) with +2s, and [3s, 5s) with -2s.
        for ((offset, startsAt, endsAt) in listOf(Triple(2_000, 7_000_000L, 9_000_000L),
            Triple(-2_000, 3_000_000L, 5_000_000L))) {
            assertEquals(5_000_000L, SubtitleTiming.rendererPositionUs(startsAt, offset))
            assertEquals(7_000_000L, SubtitleTiming.rendererPositionUs(endsAt, offset))
        }
    }

    @Test
    fun `bounds sentinel values and overflow stay valid`() {
        assertEquals(0L, SubtitleTiming.rendererPositionUs(1_000L, Int.MAX_VALUE))
        assertEquals(10_001_000L, SubtitleTiming.rendererPositionUs(1_000L, Int.MIN_VALUE))
        assertEquals(Long.MAX_VALUE, SubtitleTiming.rendererPositionUs(Long.MAX_VALUE, -10_000))
        assertEquals(-9223372036854775807L, SubtitleTiming.rendererPositionUs(-9223372036854775807L, 500))
    }

    @Test
    fun `renderer epoch seek and paused clock do not accumulate offset`() {
        val epoch = 1_000_000_000_000L
        assertEquals(epoch - 2_000_000L, SubtitleTiming.rendererPositionUs(epoch, 2_000))
        repeat(3) { assertEquals(epoch + 8_000_000L, SubtitleTiming.rendererPositionUs(epoch + 10_000_000L, 2_000)) }
        assertEquals(epoch + 1_000_000L, SubtitleTiming.rendererPositionUs(epoch + 3_000_000L, 2_000))
    }
}
