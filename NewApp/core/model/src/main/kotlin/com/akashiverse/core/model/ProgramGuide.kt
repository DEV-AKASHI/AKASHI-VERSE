package com.akashiverse.core.model

data class GuideProgram(val channelId: String, val title: String, val startsAtMs: Long, val endsAtMs: Long)
data class ChannelSchedule(val current: GuideProgram?, val next: GuideProgram?)
data class ProgramGuideState(
    val url: String = "", val channels: Map<String, List<GuideProgram>> = emptyMap(),
    val refreshing: Boolean = false, val error: String? = null, val updatedAtMs: Long? = null,
) {
    val programCount: Int get() = channels.values.sumOf { it.size }
    fun schedule(channelId: String?, nowMs: Long): ChannelSchedule? {
        val programs = channels[channelId] ?: return null
        val current = programs.firstOrNull { nowMs >= it.startsAtMs && nowMs < it.endsAtMs }
        val next = programs.firstOrNull { it.startsAtMs > nowMs }
        return if (current == null && next == null) null else ChannelSchedule(current, next)
    }
}
