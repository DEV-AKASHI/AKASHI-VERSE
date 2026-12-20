package com.akashiverse.feature.player.presentation.common

internal const val SEEK_BURST_WINDOW_MS = 1_200L

/** Keep the last requested target while Media3's position updates catch up. */
internal data class SeekBurst(
    val targetMs: Long,
    val totalDeltaMs: Long,
    val direction: Int,
    val lastInteractionMs: Long,
) {
    fun isActive(nowMs: Long): Boolean = nowMs - lastInteractionMs in 0..SEEK_BURST_WINDOW_MS
}

internal fun accumulateSeek(
    previous: SeekBurst?,
    positionMs: Long,
    durationMs: Long,
    deltaMs: Long,
    nowMs: Long,
): SeekBurst {
    val active = previous?.takeIf { it.isActive(nowMs) }
    val base = (active?.targetMs ?: positionMs).coerceAtLeast(0L)
    val maximum = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
    val target = (base + deltaMs).coerceIn(0L, maximum)
    val appliedDelta = target - base
    val direction = deltaMs.compareTo(0L)
    val accumulated = if (active?.direction == direction) active.totalDeltaMs + appliedDelta else appliedDelta
    return SeekBurst(target, accumulated, direction, nowMs)
}
