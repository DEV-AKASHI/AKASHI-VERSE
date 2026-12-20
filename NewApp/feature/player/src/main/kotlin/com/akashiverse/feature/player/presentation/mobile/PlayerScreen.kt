package com.akashiverse.feature.player.presentation.mobile

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.player.rememberHavenPlayerController
import com.akashiverse.feature.player.presentation.common.PlayerContent
import com.akashiverse.feature.player.presentation.common.PlayerViewModel

/**
 * Reproductor en móvil:
 * - En vertical muestra el vídeo 16:9 arriba sin estirar y la ficha debajo.
 * - En pantalla completa gira a horizontal inmersivo de borde a borde sin reiniciar la reproducción.
 * - Al salir detiene de inmediato el controlador para evitar audio en segundo plano.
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
    var isFullscreen by rememberSaveable { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(state.player.error) {
        if (state.player.error != null) {
            viewModel.tryFallbackServerOnError()
        }
    }

    val context = LocalContext.current
    val view = LocalView.current
    val activity = context.findActivity()

    DisposableEffect(isFullscreen, activity, view) {
        val window = activity?.window
        if (activity != null && window != null) {
            val insets = WindowCompat.getInsetsController(window, view)
            if (isFullscreen) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = window.attributes
                    lp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    window.attributes = lp
                }
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insets.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                insets.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                activity.window?.let { win ->
                    WindowCompat.getInsetsController(win, view).show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    DisposableEffect(activity, state.player.isPlaying) {
        if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                activity.setPictureInPictureParams(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .setAutoEnterEnabled(state.player.isPlaying)
                        .build(),
                )
            }
        }
        onDispose {
            if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    activity.setPictureInPictureParams(
                        PictureInPictureParams.Builder()
                            .setAutoEnterEnabled(false)
                            .build(),
                    )
                }
            }
        }
    }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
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
        isFullscreen = isFullscreen,
        onToggleFullscreen = { isFullscreen = !isFullscreen },
        modifier = modifier,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
