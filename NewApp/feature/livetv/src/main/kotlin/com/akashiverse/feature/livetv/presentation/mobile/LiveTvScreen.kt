package com.akashiverse.feature.livetv.presentation.mobile

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.player.rememberHavenPlayerController
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenTextField
import com.akashiverse.feature.livetv.presentation.common.ChannelGroupChips
import com.akashiverse.feature.livetv.presentation.common.ChannelRow
import com.akashiverse.feature.livetv.presentation.common.LivePlayerSurface
import com.akashiverse.feature.livetv.presentation.common.LiveTvViewModel

/**
 * TV en vivo en móvil:
 * - Modo vertical: player 16:9 arriba con botón de pantalla completa, zapping y parrilla filtrada por categoría debajo.
 * - Modo pantalla completa: horizontal inmersivo borde a borde con overlay táctil y zapping directo sin salir del stream.
 */
@Composable
fun LiveTvScreen(
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier,
    initialGroup: String? = null,
    onFullscreenChange: (Boolean) -> Unit = {},
    viewModel: LiveTvViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val controller = rememberHavenPlayerController()
    val spacing = HavenTheme.spacing
    val error = state.error
    var isFullscreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isFullscreen) {
        onFullscreenChange(isFullscreen)
    }

    DisposableEffect(Unit) {
        onDispose { onFullscreenChange(false) }
    }

    LaunchedEffect(initialGroup) {
        if (initialGroup != null) {
            viewModel.selectGroup(initialGroup)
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
            if (activity?.isChangingConfigurations != true) {
                viewModel.stopPlayback()
            }
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                activity.window?.let { win ->
                    WindowCompat.getInsetsController(win, view).show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
    }

    Column(modifier = modifier.fillMaxSize()) {
        LivePlayerSurface(
            state = state,
            controller = controller,
            isFullscreen = isFullscreen,
            onToggleFullscreen = if (state.currentChannelId != null || isFullscreen) {
                { isFullscreen = !isFullscreen }
            } else null,
            onPreviousChannel = viewModel::previousChannel,
            onNextChannel = viewModel::nextChannel,
            onRetry = viewModel::retry,
            modifier = if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            },
        )

        if (!isFullscreen) {
            if (state.currentChannelId != null || error != null) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    if (state.currentChannelId != null) {
                        item(key = "prev") {
                            HavenButton(
                                text = "Anterior",
                                onClick = viewModel::previousChannel,
                                variant = HavenButtonVariant.Secondary,
                            )
                        }
                        item(key = "next") {
                            HavenButton(
                                text = "Siguiente",
                                onClick = viewModel::nextChannel,
                                variant = HavenButtonVariant.Secondary,
                            )
                        }
                        item(key = "fullscreen") {
                            HavenButton(
                                text = "Pantalla completa",
                                onClick = { isFullscreen = true },
                                variant = HavenButtonVariant.Secondary,
                            )
                        }
                    }
                    if (error != null) {
                        item(key = "retry") {
                            HavenButton(
                                text = "Reconectar",
                                onClick = viewModel::retry,
                                variant = HavenButtonVariant.Ghost,
                            )
                        }
                        item(key = "hide_dead") {
                            HavenButton(
                                text = "Ocultar caído",
                                onClick = viewModel::hideCurrentAndNext,
                                variant = HavenButtonVariant.Ghost,
                            )
                        }
                    }
                }
            }

            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.StatusWarning,
                    modifier = Modifier.padding(horizontal = spacing.gutter),
                )
            }

            HavenTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = "Buscar canal o categoría",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.xs),
            )

            ChannelGroupChips(
                groups = state.groups,
                selectedGroupId = state.selectedGroupId,
                onSelectGroup = viewModel::selectGroup,
            )

            com.akashiverse.feature.livetv.presentation.common.ChannelCollections(
                selected = state.collection, onSelect = viewModel::selectCollection)
            if (state.channels.isEmpty()) {
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Empty(
                        title = if (state.collection == com.akashiverse.feature.livetv.presentation.common.ChannelCollection.ALL) "Sin canales" else "Aún no hay canales aquí",
                        message = if (state.collection == com.akashiverse.feature.livetv.presentation.common.ChannelCollection.ALL) "Agrega una lista M3U en Ajustes para ver la parrilla." else "Vuelve a Todos para elegir un canal o marcar tus favoritos.",
                        actionLabel = if (state.collection == com.akashiverse.feature.livetv.presentation.common.ChannelCollection.ALL) "Ir a Ajustes" else "Ver todos",
                    ),
                    modifier = Modifier.weight(1f),
                    onAction = { if (state.collection == com.akashiverse.feature.livetv.presentation.common.ChannelCollection.ALL) onOpenSources() else viewModel.selectCollection(com.akashiverse.feature.livetv.presentation.common.ChannelCollection.ALL) },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = spacing.gutter,
                        end = spacing.gutter,
                        top = spacing.sm,
                        bottom = spacing.xxl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    items(state.channels, key = { it.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            isCurrent = channel.id == state.currentChannelId,
                            schedule = state.guide.schedule(channel.tvgId, state.nowMs), nowMs = state.nowMs,
                            isFavorite = channel.id in state.favoriteIds, onToggleFavorite = { viewModel.toggleFavorite(channel) },
                            onClick = { viewModel.playChannel(channel) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
