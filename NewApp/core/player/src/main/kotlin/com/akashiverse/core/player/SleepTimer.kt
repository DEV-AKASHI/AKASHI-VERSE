package com.akashiverse.core.player

internal object SleepTimer {
    val minutes = setOf(5, 15, 30, 45, 60, 90)
    fun deadline(nowMs: Long, durationMinutes: Int?): Long? =
        durationMinutes?.takeIf { it in minutes }?.let { nowMs + it * 60_000L }
    fun remaining(deadlineMs: Long?, nowMs: Long): Long = deadlineMs?.let { (it - nowMs).coerceAtLeast(0L) } ?: 0L
}
