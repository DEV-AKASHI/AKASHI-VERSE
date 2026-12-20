package com.akashiverse.feature.livetv.presentation.common

import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.ChannelGroup
import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.player.PlayerState

enum class ChannelCollection(val label: String) { ALL("Todos"), FAVORITES("Favoritos"), RECENT("Recientes") }

/** Parrilla unificada: grupos, canales filtrados y canal en emisión. */
data class LiveTvUiState(
    val groups: List<ChannelGroup> = emptyList(),
    val selectedGroupId: String? = null,
    val searchQuery: String = "",
    val channels: List<Channel> = emptyList(),
    val currentChannelId: String? = null,
    val playingChannel: Channel? = null,
    val collection: ChannelCollection = ChannelCollection.ALL,
    val favoriteIds: Set<String> = emptySet(),
    val guide: com.akashiverse.core.model.ProgramGuideState = com.akashiverse.core.model.ProgramGuideState(),
    val nowMs: Long = System.currentTimeMillis(),
    val player: PlayerState = PlayerState(),
    val error: String? = null,
    val playbackPreferences: PlaybackPreferences = PlaybackPreferences(
        preferredQuality = VideoQualityPreference.AUTO,
    ).forPublicLive(PlaybackNetwork.OTHER),
) {
    val currentChannel: Channel?
        get() = playingChannel ?: channels.firstOrNull { it.id == currentChannelId }

    val isEmpty: Boolean
        get() = groups.isEmpty() && channels.isEmpty()
}
