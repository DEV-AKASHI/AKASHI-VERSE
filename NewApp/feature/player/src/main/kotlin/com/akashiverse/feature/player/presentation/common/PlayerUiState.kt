package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.SubtitleBackgroundStyle
import com.akashiverse.core.model.TitlePlaybackOverride
import com.akashiverse.core.model.SubtitleTextColor
import com.akashiverse.core.model.SubtitlePosition
import com.akashiverse.core.player.PlayerState

/** Estado del reproductor VOD: fuentes resueltas, fuente activa, ficha y estado de Media3. */
data class PlayerUiState(
    val isLoading: Boolean = true,
    val title: String? = null,
    val detail: MediaDetail? = null,
    val similarItems: List<MediaItem> = emptyList(),
    val recommendationsLoading: Boolean = false,
    val recommendationsFailed: Boolean = false,
    val recommendationFavoriteIds: Set<String> = emptySet(),
    val hiddenRecommendationCount: Int = 0,
    val canUndoHiddenRecommendation: Boolean = false,
    val isFavorite: Boolean = false,
    val sources: List<StreamSource> = emptyList(),
    val selectedIndex: Int = 0,
    val activeEpisodeId: String? = null,
    val player: PlayerState = PlayerState(),
    val subtitleFontScale: Float = 1.0f,
    val subtitleBackground: SubtitleBackgroundStyle = SubtitleBackgroundStyle.SEMI_TRANSPARENT,
    val seekIncrementSeconds: Int = 10,
    val resumeBannerMs: Long = 0L,
    val skipIntroButtonEnabled: Boolean = true,
    val autoPlayNextEpisode: Boolean = true,
    val postPlaybackRecommendations: Boolean = true,
    val autoNextCountdownSeconds: Int = 15,
    val isEpisodic: Boolean = false,
    val nextEpisodeId: String? = null,
    val nextEpisodeLabel: String? = null,
    val error: String? = null,
    /** Configuración guardada para este título (película/serie/anime), si existe. */
    val titleOverride: TitlePlaybackOverride? = null,
    /** Hubo un cambio manual en esta sesión que todavía se puede fijar al título. */
    val canSaveConfiguration: Boolean = false,
    /** «esta película», «toda la serie», «todo el anime»… */
    val configurationScope: String = "este contenido",
    /** Confirmación transitoria tras guardar. */
    val configurationSaved: Boolean = false,
    val enhancedSettings: Boolean = true,
    val settingsOrigin: String = "Preferencias de tu perfil",
    val preferredAudioLabel: String? = null,
    val connectionNotice: String? = null,
    val networkPolicyLabel: String? = null,
    val controlsTimeoutSeconds: Int = 5,
    val doubleTapSeekEnabled: Boolean = true,
    val subtitleTextColor: SubtitleTextColor = SubtitleTextColor.WHITE,
    val subtitlePosition: SubtitlePosition = SubtitlePosition.BOTTOM,
    val subtitleOffsetMs: Int = 0,
) {
    /** A visible failure must never be hidden by an obsolete loading flag. */
    val preparationMessage: String?
        get() = when {
            error != null || player.error != null -> null
            player.isSwitchingPlayback -> player.playbackChangeMessage ?: "Aplicando cambio…"
            isLoading && sources.isEmpty() -> "Buscando una fuente disponible…"
            isLoading -> "Preparando el enlace de reproducción…"
            player.isReconfiguring -> "Aplicando configuración…"
            player.isStalled || (player.isBuffering && player.hasRenderedFirstFrame) -> "Recuperando la reproducción…"
            player.isBuffering -> "Conectando con el video…"
            else -> null
        }

    val subtitleStyle: TitlePlaybackOverride get() = TitlePlaybackOverride(subtitleFontScale = subtitleFontScale,
        subtitleBackground = subtitleBackground, subtitleTextColor = subtitleTextColor,
        subtitlePosition = subtitlePosition, subtitleOffsetMs = subtitleOffsetMs)
    val selectedSource: StreamSource?
        get() = sources.getOrNull(selectedIndex)

    val saveConfigurationLabel: String
        get() = "Dejar esta configuración para $configurationScope"
}
