package com.akashiverse.core.player

/** Saved from Player itself, including paused buffering and a deliberate seek to zero. */
internal data class PlaybackCheckpoint(
    val positionMs: Long,
    val durationMs: Long,
    val playWhenReady: Boolean,
    val speed: Float,
) {
    val startPositionMs: Long get() = positionMs.coerceAtLeast(0L)

    fun acceptsPosition(candidateMs: Long, elapsedMs: Long): Boolean {
        val advance = if (playWhenReady) (elapsedMs.coerceAtLeast(0L) * speed).toLong() else 0L
        return candidateMs >= (startPositionMs - 500L).coerceAtLeast(0L) &&
            candidateMs <= startPositionMs + advance + 500L
    }

    fun acceptsDuration(candidateMs: Long): Boolean = durationMs <= 0L || candidateMs <= 0L ||
        (kotlin.math.abs(durationMs - candidateMs) <= maxOf(30_000L, durationMs / 20) && startPositionMs < candidateMs)
}
