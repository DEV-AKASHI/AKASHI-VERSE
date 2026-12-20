package com.akashiverse.core.player

/** Detect a stalled source independently of Media3's buffering flag. Times are monotonic. */
internal class PlaybackProgressMonitor {
    private var lastPositionMs = -1L
    private var lastProgressAtMs = 0L
    private var watching = false
    private var startedWatchingAtMs = 0L

    fun reset() { watching = false; lastPositionMs = -1L }

    fun isStalled(nowMs: Long, positionMs: Long, shouldAdvance: Boolean, lastVideoFrameAtMs: Long = 0L): Boolean {
        if (!shouldAdvance) { reset(); return false }
        if (!watching) startedWatchingAtMs = nowMs
        if (!watching || positionMs > lastPositionMs + 100 || positionMs < lastPositionMs - 1000) {
            lastProgressAtMs = nowMs
            lastPositionMs = positionMs
            watching = true
        }
        val positionStuck = nowMs - lastProgressAtMs >= 20_000L
        val videoStuck = lastVideoFrameAtMs > 0 && nowMs - maxOf(lastVideoFrameAtMs, startedWatchingAtMs) >= 15_000L
        return positionStuck || videoStuck
    }
}
