package com.akashiverse.core.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackProgressMonitorTest {
    @Test fun `resuming after a long pause gives the decoder time to deliver a fresh frame`() {
        val monitor = PlaybackProgressMonitor()
        monitor.isStalled(1000, 1000, true, 1000)
        monitor.isStalled(2000, 2000, false, 1000)
        assertFalse(monitor.isStalled(90000, 2000, true, 1000))
        assertFalse(monitor.isStalled(90500, 2500, true, 90500))
    }
    @Test fun `a source stuck at zero is detected without a buffering callback`() {
        val monitor = PlaybackProgressMonitor()
        assertFalse(monitor.isStalled(1000, 0, true))
        assertTrue(monitor.isStalled(21001, 0, true))
    }
    @Test fun `pausing or seeking resets the timeout`() {
        val monitor = PlaybackProgressMonitor()
        monitor.isStalled(1000, 30000, true)
        assertFalse(monitor.isStalled(50000, 30000, false))
        assertFalse(monitor.isStalled(51000, 30000, true))
        assertFalse(monitor.isStalled(52000, 0, true))
    }
    @Test fun `frozen video is detected even while audio position advances`() {
        val monitor = PlaybackProgressMonitor()
        assertFalse(monitor.isStalled(1000, 1000, true, 1000))
        assertTrue(monitor.isStalled(17000, 17000, true, 1000))
        assertFalse(monitor.isStalled(18000, 18000, true, 17999))
    }
}
