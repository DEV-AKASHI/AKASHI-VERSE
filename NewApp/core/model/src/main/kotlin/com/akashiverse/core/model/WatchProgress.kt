package com.akashiverse.core.model

/** Progreso de reproducción para «Continuar viendo». */
data class WatchProgress(
    val mediaId: String,
    val episodeId: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
    /** Captured by a playback session so a delayed save cannot cross into another profile. */
    val profileId: String? = null,
)
