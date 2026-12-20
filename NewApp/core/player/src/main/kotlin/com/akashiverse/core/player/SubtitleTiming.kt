package com.akashiverse.core.player

/** Positive offsets delay captions; negative offsets advance them. All values use media time. */
internal object SubtitleTiming {
    const val MAX_OFFSET_MS = 10_000

    fun clamp(offsetMs: Int): Int = offsetMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)

    fun rendererPositionUs(positionUs: Long, offsetMs: Int): Long {
        if (positionUs < 0L) return positionUs // Preserve Media3 TIME_UNSET / TIME_END_OF_SOURCE.
        val offsetUs = clamp(offsetMs).toLong() * 1_000L
        return if (offsetUs >= 0L) (positionUs - offsetUs).coerceAtLeast(0L)
        else positionUs.coerceAtMost(Long.MAX_VALUE + offsetUs) - offsetUs
    }
}
