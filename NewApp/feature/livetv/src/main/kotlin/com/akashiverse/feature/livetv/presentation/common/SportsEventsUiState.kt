package com.akashiverse.feature.livetv.presentation.common

import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.SportsAgendaEvent
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.player.PlayerState

/** Estado de la pantalla de Agenda Deportiva, independiente de TV en vivo. */
data class SportsEventsUiState(
    val isLoading: Boolean = true,
    val events: List<SportsAgendaEvent> = emptyList(),
    val leagues: List<String> = emptyList(),
    val selectedLeague: String? = null,
    val searchQuery: String = "",
    val agendaDateLabel: String? = null,
    val expandedEventId: String? = null,
    val activeEventId: String? = null,
    val activeSignalId: String? = null,
    val activeSignalTitle: String? = null,
    val resolvingSignalId: String? = null,
    val player: PlayerState = PlayerState(),
    val error: String? = null,
    val playbackPreferences: PlaybackPreferences = PlaybackPreferences(
        preferredQuality = VideoQualityPreference.AUTO,
    ).forPublicLive(PlaybackNetwork.OTHER),
) {
    val hasActivePlayback: Boolean
        get() = activeEventId != null && activeSignalId != null
}
