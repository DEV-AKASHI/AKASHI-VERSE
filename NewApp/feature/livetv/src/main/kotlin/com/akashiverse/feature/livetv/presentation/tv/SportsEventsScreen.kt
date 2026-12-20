package com.akashiverse.feature.livetv.presentation.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.SportsAgendaEvent
import com.akashiverse.core.model.SportsSignalOption
import com.akashiverse.core.player.rememberHavenPlayerController
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.feature.livetv.presentation.common.LivePlayerSurface
import com.akashiverse.feature.livetv.presentation.common.LiveTvUiState
import com.akashiverse.feature.livetv.presentation.common.SportsAgendaHeader
import com.akashiverse.feature.livetv.presentation.common.SportsEmptyState
import com.akashiverse.feature.livetv.presentation.common.SportsEventsViewModel
import com.akashiverse.feature.livetv.presentation.common.SportsLeagueChips

/**
 * Agenda Deportiva en Android TV (10-foot D-Pad UI):
 * - Vista principal: agenda a ancho completo con filtros de liga y encuentros desplegables.
 * - Al elegir una señal: abre directamente en pantalla completa inmersiva (sin recuadro miniatura)
 *   ocultando el riel lateral y mostrando el estado «Conectando señal...» hasta el primer fotograma.
 */
@Composable
fun SportsEventsScreen(
    onOpenLiveChannels: () -> Unit,
    modifier: Modifier = Modifier,
    onFullscreenChange: (Boolean) -> Unit = {},
    viewModel: SportsEventsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val controller = rememberHavenPlayerController()
    val spacing = HavenTheme.spacing
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var pendingSignalTitle by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(isFullscreen) {
        onFullscreenChange(isFullscreen)
    }

    DisposableEffect(Unit) {
        onDispose {
            onFullscreenChange(false)
            viewModel.stopPlayback()
        }
    }

    val exitFullscreen = {
        viewModel.stopPlayback()
        pendingSignalTitle = null
        isFullscreen = false
    }

    BackHandler(enabled = isFullscreen) {
        exitFullscreen()
    }

    val playerUiBridge = remember(state.activeSignalId, state.activeSignalTitle, state.player, state.error, state.playbackPreferences) {
        val sigId = state.activeSignalId
        val sigTitle = state.activeSignalTitle
        LiveTvUiState(
            channels = if (sigId != null && sigTitle != null) {
                listOf(Channel(id = sigId, name = sigTitle, url = ""))
            } else {
                emptyList()
            },
            currentChannelId = sigId,
            player = state.player,
            error = state.error,
            playbackPreferences = state.playbackPreferences,
        )
    }

    if (isFullscreen) {
        if (state.hasActivePlayback) {
            LivePlayerSurface(
                state = playerUiBridge,
                controller = controller,
                isFullscreen = true,
                onToggleFullscreen = exitFullscreen,
                onRetry = viewModel::retryActiveSignal,
                modifier = modifier.fillMaxSize(),
            )
        } else {
            val backFocus = remember { FocusRequester() }
            LaunchedEffect(state.error) {
                runCatching { backFocus.requestFocus() }
            }
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(HavenColors.BgPrimary)
                    .padding(spacing.xl),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .havenGlass(
                            shape = HavenGlassTokens.HeroShape,
                            tint = HavenColors.SurfaceBase,
                            selected = state.error == null,
                            style = HavenGlassStyle.Overlay,
                        )
                        .padding(horizontal = spacing.xl, vertical = spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(
                                    if (state.error != null) HavenColors.StatusWarning else HavenColors.AccentBright,
                                    RoundedCornerShape(5.dp),
                                ),
                        )
                        Text(
                            text = if (state.error != null) "Señal no disponible" else "Conectando señal...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = HavenColors.TextPrimary,
                        )
                    }
                    val label = state.activeSignalTitle ?: pendingSignalTitle
                    if (!label.isNullOrBlank()) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = HavenColors.AccentBright,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = state.error ?: "Resolviendo el stream en directo y preparando reproducción en pantalla completa…",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.error != null) HavenColors.StatusWarning else HavenColors.TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        if (state.error != null) {
                            HavenButton(
                                text = "Reintentar",
                                onClick = viewModel::retryActiveSignal,
                                variant = HavenButtonVariant.Primary,
                            )
                        }
                        HavenButton(
                            text = "Volver a la agenda",
                            onClick = exitFullscreen,
                            variant = HavenButtonVariant.Secondary,
                            modifier = Modifier.focusRequester(backFocus),
                        )
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.gutter, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        SportsAgendaHeader(
            agendaDateLabel = state.agendaDateLabel,
            eventCount = state.events.size,
            subtitle = "Selecciona un encuentro y su señal para abrir directamente en pantalla completa",
            onRefresh = viewModel::loadAgenda,
            titleStyle = MaterialTheme.typography.titleLarge,
            refreshButtonVariant = HavenButtonVariant.Secondary,
        )

        if (state.leagues.isNotEmpty()) {
            SportsLeagueChips(
                leagues = state.leagues,
                selectedLeague = state.selectedLeague,
                onSelectLeague = viewModel::selectLeague,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = spacing.xs),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when {
            state.isLoading && state.events.isEmpty() -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Loading("Cargando agenda deportiva..."),
                modifier = Modifier.weight(1f),
            )

            state.events.isEmpty() -> SportsEmptyState(
                title = if (state.error != null) "No se pudo cargar la agenda" else "No hay eventos disponibles",
                message = state.error
                    ?: "No hay partidos programados en este horario. Puedes actualizar más tarde o abrir TV en vivo.",
                onRefresh = viewModel::loadAgenda,
                onOpenLiveChannels = onOpenLiveChannels,
                modifier = Modifier.weight(1f),
            )

            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = spacing.xs, bottom = spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                items(state.events, key = { it.id }) { event ->
                    TvSportsAgendaCard(
                        event = event,
                        expanded = state.expandedEventId == event.id,
                        activeEventId = state.activeEventId,
                        activeSignalId = state.activeSignalId,
                        resolvingSignalId = state.resolvingSignalId,
                        onToggleExpand = { viewModel.toggleEvent(event.id) },
                        onSelectSignal = { sig ->
                            pendingSignalTitle = "${event.title} · ${sig.label}"
                            isFullscreen = true
                            viewModel.selectSignal(event, sig)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSportsAgendaCard(
    event: SportsAgendaEvent,
    expanded: Boolean,
    activeEventId: String?,
    activeSignalId: String?,
    resolvingSignalId: String?,
    onToggleExpand: () -> Unit,
    onSelectSignal: (SportsSignalOption) -> Unit,
) {
    val spacing = HavenTheme.spacing
    val isEventActive = activeEventId == event.id

    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        HavenFocusableCard(
            onClick = onToggleExpand,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isEventActive || expanded) HavenColors.SurfaceHigh else HavenColors.SurfaceBase)
                    .padding(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = event.time,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = HavenColors.AccentBright,
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(HavenColors.SurfaceAlt),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!event.flagUrl.isNullOrBlank()) {
                        HavenPosterImage(
                            url = event.flagUrl,
                            contentDescription = event.league ?: event.title,
                            aspectRatio = 1f,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(text = "⚽", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = HavenColors.TextPrimary,
                        maxLines = 2,
                    )
                    if (!event.league.isNullOrBlank()) {
                        Text(
                            text = event.league.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = HavenColors.TextSecondary,
                        )
                    }
                }
                Text(
                    text = if (expanded) "▴" else "▾",
                    style = MaterialTheme.typography.titleMedium,
                    color = HavenColors.TextSecondary,
                )
            }
        }

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                if (event.options.isEmpty()) {
                    Text(
                        text = "Actualmente no hay señales disponibles para este encuentro.",
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                        modifier = Modifier.padding(vertical = spacing.xs),
                    )
                } else {
                    event.options.forEach { signal ->
                        val isPlaying = isEventActive && activeSignalId == signal.id
                        val isResolving = isEventActive && resolvingSignalId == signal.id
                        HavenButton(
                            text = when {
                                isResolving -> "Conectando ${signal.label}..."
                                isPlaying -> "▶ ${signal.label} (EN VIVO)"
                                else -> "▶ ${signal.label}"
                            },
                            onClick = { if (!isResolving) onSelectSignal(signal) },
                            variant = if (isPlaying) HavenButtonVariant.Primary else HavenButtonVariant.Secondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
