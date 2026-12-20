package com.akashiverse.feature.livetv.presentation.tv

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.player.rememberHavenPlayerController
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenTvKeyboard
import com.akashiverse.feature.livetv.presentation.common.ChannelGroupChips
import com.akashiverse.feature.livetv.presentation.common.ChannelRow
import com.akashiverse.feature.livetv.presentation.common.LivePlayerSurface
import com.akashiverse.feature.livetv.presentation.common.LiveTvViewModel

/**
 * TV en vivo en Android TV: player a la izquierda y parrilla a la derecha, para que el
 * zapping no tape la imagen. Al cargar la lista, el foco va al primer canal.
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
    val firstChannelFocus = remember { FocusRequester() }
    val firstChannelId = state.channels.firstOrNull()?.id
    val error = state.error
    var initialGroupApplied by rememberSaveable(initialGroup) { mutableStateOf(false) }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isFullscreen) {
        onFullscreenChange(isFullscreen)
    }

    DisposableEffect(Unit) {
        onDispose {
            onFullscreenChange(false)
            viewModel.stopPlayback()
        }
    }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
    }

    if (isFullscreen && state.currentChannelId != null) {
        LivePlayerSurface(
            state = state,
            controller = controller,
            isFullscreen = true,
            onToggleFullscreen = { isFullscreen = false },
            onPreviousChannel = viewModel::previousChannel,
            onNextChannel = viewModel::nextChannel,
            onRetry = viewModel::retry,
            modifier = modifier.fillMaxSize(),
        )
        return
    }

    LaunchedEffect(initialGroup, state.groups) {
        val target = initialGroup?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (initialGroupApplied) return@LaunchedEffect
        val matched = state.groups.firstOrNull {
            it.id.equals(target, ignoreCase = true) || it.name.equals(target, ignoreCase = true)
        }
        viewModel.selectGroup(matched?.id ?: target)
        if (state.groups.isNotEmpty()) {
            initialGroupApplied = true
        }
    }

    LaunchedEffect(firstChannelId) {
        if (firstChannelId != null) runCatching { firstChannelFocus.requestFocus() }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.gutter, vertical = spacing.md),
        horizontalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        Column(
            modifier = Modifier.weight(0.58f),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = "TV en vivo",
                style = MaterialTheme.typography.headlineSmall,
                color = HavenColors.TextPrimary,
            )
            LivePlayerSurface(
                state = state,
                controller = controller,
                isFullscreen = false,
                onToggleFullscreen = if (state.currentChannelId != null) { { isFullscreen = true } } else null,
                onPreviousChannel = viewModel::previousChannel,
                onNextChannel = viewModel::nextChannel,
                onRetry = viewModel::retry,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                if (state.currentChannelId != null) {
                    HavenButton(
                        text = "Pantalla completa",
                        onClick = { isFullscreen = true },
                        variant = HavenButtonVariant.Primary,
                    )
                }
                HavenButton(
                    text = "Canal anterior",
                    onClick = viewModel::previousChannel,
                    variant = HavenButtonVariant.Secondary,
                )
                HavenButton(
                    text = "Canal siguiente",
                    onClick = viewModel::nextChannel,
                    variant = HavenButtonVariant.Secondary,
                )
                if (error != null) {
                    HavenButton(
                        text = "Reconectar",
                        onClick = viewModel::retry,
                        variant = HavenButtonVariant.Ghost,
                    )
                }
            }
            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.StatusWarning,
                )
            }
        }

        Column(modifier = Modifier.weight(0.42f)) {
            var showFilterKeyboard by rememberSaveable { mutableStateOf(false) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (state.searchQuery.isBlank()) {
                        "Canales (${state.channels.size})"
                    } else {
                        "Filtro: «${state.searchQuery}» (${state.channels.size})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = HavenColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                HavenButton(
                    text = if (showFilterKeyboard) "Ocultar teclado" else "Buscar canal",
                    onClick = { showFilterKeyboard = !showFilterKeyboard },
                    variant = if (showFilterKeyboard) HavenButtonVariant.Primary else HavenButtonVariant.Secondary,
                )
            }
            if (showFilterKeyboard) {
                HavenTvKeyboard(
                    value = state.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    placeholder = "Nombre del canal…",
                    requestInitialFocus = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = spacing.xs),
                )
            }
            ChannelGroupChips(
                groups = state.groups,
                selectedGroupId = state.selectedGroupId,
                onSelectGroup = viewModel::selectGroup,
                modifier = Modifier.padding(vertical = spacing.sm),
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
                    contentPadding = PaddingValues(bottom = spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    items(state.channels, key = { it.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            isCurrent = channel.id == state.currentChannelId,
                            schedule = state.guide.schedule(channel.tvgId, state.nowMs), nowMs = state.nowMs,
                            isFavorite = channel.id in state.favoriteIds, onToggleFavorite = { viewModel.toggleFavorite(channel) },
                            onClick = { viewModel.playChannel(channel) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (channel.id == firstChannelId) {
                                        Modifier.focusRequester(firstChannelFocus)
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}
