package com.akashiverse.core.player

import org.junit.Assert.*
import org.junit.Test

class SleepTimerTest {
    @Test fun `deadline uses elapsed time and expires even after a long suspension`() {
        val deadline = SleepTimer.deadline(10_000L, 5)
        assertEquals(310_000L, deadline)
        assertEquals(1L, SleepTimer.remaining(deadline, 309_999L))
        assertEquals(0L, SleepTimer.remaining(deadline, 900_000L))
    }
    @Test fun `cancel and invalid durations cannot leave a timer running`() {
        assertNull(SleepTimer.deadline(0, null))
        assertNull(SleepTimer.deadline(0, -1))
        assertNull(SleepTimer.deadline(0, 999))
        assertEquals(0L, SleepTimer.remaining(null, 999))
    }
}
