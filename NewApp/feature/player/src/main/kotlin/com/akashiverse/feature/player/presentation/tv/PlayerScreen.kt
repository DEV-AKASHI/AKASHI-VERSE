package com.akashiverse.feature.player.presentation.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.player.rememberHavenPlayerController
import com.akashiverse.feature.player.presentation.common.PlayerContent
import com.akashiverse.feature.player.presentation.common.PlayerViewModel

/**
 * Reproductor en TV: siempre a pantalla completa con OSD estilo Netflix y foco inicial
 * en «Reproducir». Detiene el controlador al salir de la pantalla.
 */
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMedia: (String) -> Unit = {},
    onBrowse: () -> Unit = onBack,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val controller = rememberHavenPlayerController()

    LaunchedEffect(state.player.error) {
        if (state.player.error != null) {
            viewModel.tryFallbackServerOnError()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopPlayback() }
    }

    PlayerContent(
        state = state,
        controller = controller,
        onBack = {
            viewModel.stopPlayback()
            onBack()
        },
        onTogglePlayPause = viewModel::togglePlayPause,
        onSeekTo = viewModel::seekTo,
        onSelectSource = viewModel::selectSource,
        onSelectVideoQuality = viewModel::selectVideoQuality,
        onSetMaxVideoQuality = viewModel::setMaxVideoQuality,
        onSelectAudioTrack = viewModel::selectAudioTrack,
        onSelectSubtitleTrack = viewModel::selectSubtitleTrack,
        onSetSubtitlesEnabled = viewModel::setSubtitlesEnabled,
        onSetPlaybackSpeed = viewModel::setPlaybackSpeed,
        onSetImageEnhancement = viewModel::setImageEnhancement,
        onToggleFavorite = viewModel::toggleFavorite,
        onSelectEpisode = viewModel::playEpisode,
        onAutoPlayNextEpisode = viewModel::playAutomaticNextEpisode,
        onRetry = viewModel::retry,
        onSaveTitleConfiguration = viewModel::saveConfigurationForTitle,
        onSaveGlobalConfiguration = viewModel::saveConfigurationGlobally,
        onSetSleepTimer = viewModel::setSleepTimer,
        onUpdateSubtitleStyle = viewModel::updateSubtitleStyle,
        onClearTitleConfiguration = viewModel::clearTitleConfiguration,
        onOpenSimilar = { targetId ->
            viewModel.stopPlayback()
            onOpenMedia(targetId)
        },
        onReplay = viewModel::replay,
        onBrowse = { viewModel.stopPlayback(); onBrowse() },
        onRetryRecommendations = viewModel::retryRecommendations,
        onToggleRecommendationFavorite = viewModel::toggleRecommendationFavorite,
        onHideRecommendation = viewModel::hideRecommendation,
        onUndoHiddenRecommendation = viewModel::undoHiddenRecommendation,
        onRestoreRecommendations = viewModel::restoreRecommendations,
        autoHideControls = true,
        showTouchLock = false,
        isFullscreen = true,
        onToggleFullscreen = {},
        modifier = modifier,
    )
}
