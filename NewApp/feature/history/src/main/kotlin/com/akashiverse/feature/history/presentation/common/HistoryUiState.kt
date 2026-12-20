package com.akashiverse.feature.history.presentation.common

import com.akashiverse.core.model.WatchProgress

/** Elemento enriquecido del historial con metadatos resueltos y progreso formateado. */
data class HistoryItem(
    val progress: WatchProgress,
    val title: String,
    val posterUrl: String?,
    val episodeLabel: String?,
    val progressFraction: Float,
    val remainingLabel: String?,
    val isCompleted: Boolean,
)

/** «Continuar viendo» completo: historial ordenado por última reproducción. */
data class HistoryUiState(
    val isLoading: Boolean = true,
    val items: List<HistoryItem> = emptyList(),
) {
    val isEmpty: Boolean
        get() = !isLoading && items.isEmpty()
}
