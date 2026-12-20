package com.akashiverse.feature.livetv.presentation.mobile

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.SportsAgendaEvent
import com.akashiverse.core.model.SportsSignalOption
import com.akashiverse.core.player.rememberHavenPlayerController
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.HavenTextField
import com.akashiverse.feature.livetv.presentation.common.LivePlayerSurface
import com.akashiverse.feature.livetv.presentation.common.LiveTvUiState
import com.akashiverse.feature.livetv.presentation.common.SportsAgendaHeader
import com.akashiverse.feature.livetv.presentation.common.SportsEmptyState
import com.akashiverse.feature.livetv.presentation.common.SportsEventsViewModel
import com.akashiverse.feature.livetv.presentation.common.SportsLeagueChips

/**
 * Pantalla dedicada exclusivamente a la Agenda de Eventos Deportivos.
 * Nivel 1: Lista cronológica de eventos del día (hora, bandera/ícono, torneo y equipos).
 * Nivel 2: Al pulsar un evento se despliegan exclusivamente las señales de ese encuentro.
 * Nivel 3: Al pulsar una señal se resuelve y reproduce ese stream en Media3 sin perder relación.
 */
@Composable
fun SportsEventsScreen(
    onOpenLiveChannels: () -> Unit,
    onFullscreenChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SportsEventsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val controller = rememberHavenPlayerController()
    val spacing = HavenTheme.spacing
    var isFullscreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isFullscreen) {
        onFullscreenChange(isFullscreen)
    }

    val context = LocalContext.current
    val view = LocalView.current
    val activity = context.findSportsActivity()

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
            onFullscreenChange(false)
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

    Column(modifier = modifier.fillMaxSize()) {
        if (state.hasActivePlayback) {
            LivePlayerSurface(
                state = playerUiBridge,
                controller = controller,
                isFullscreen = isFullscreen,
                onToggleFullscreen = { isFullscreen = !isFullscreen },
                onRetry = viewModel::retryActiveSignal,
                modifier = if (isFullscreen) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                },
            )
        }

        if (!isFullscreen) {
            if (state.hasActivePlayback) {
                Row(
                    modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HavenButton(
                        text = "Pantalla completa",
                        onClick = { isFullscreen = true },
                        variant = HavenButtonVariant.Secondary,
                    )
                    if (state.error != null) {
                        HavenButton(
                            text = "Reintentar señal",
                            onClick = viewModel::retryActiveSignal,
                            variant = HavenButtonVariant.Ghost,
                        )
                    }
                    HavenButton(
                        text = "Cerrar",
                        onClick = viewModel::stopPlayback,
                        variant = HavenButtonVariant.Ghost,
                    )
                }
            }

            if (state.error != null) {
                Text(
                    text = state.error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.StatusWarning,
                    modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.xs),
                )
            }

            SportsAgendaHeader(
                agendaDateLabel = state.agendaDateLabel,
                eventCount = state.events.size,
                subtitle = "Toca un encuentro para ver sus señales disponibles",
                onRefresh = viewModel::loadAgenda,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
            )

            HavenTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = "Buscar partido, equipo o competición",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.xs),
            )

            if (state.leagues.isNotEmpty()) {
                SportsLeagueChips(
                    leagues = state.leagues,
                    selectedLeague = state.selectedLeague,
                    onSelectLeague = viewModel::selectLeague,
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
                        ?: "No hay encuentros en la agenda para este horario o búsqueda. Puedes actualizar más tarde o abrir TV en vivo.",
                    onRefresh = viewModel::loadAgenda,
                    onOpenLiveChannels = onOpenLiveChannels,
                    modifier = Modifier.weight(1f),
                )

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = spacing.gutter,
                        end = spacing.gutter,
                        top = spacing.sm,
                        bottom = spacing.xxl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    items(state.events, key = { it.id }) { event ->
                        SportsAgendaEventCard(
                            event = event,
                            expanded = state.expandedEventId == event.id,
                            activeEventId = state.activeEventId,
                            activeSignalId = state.activeSignalId,
                            resolvingSignalId = state.resolvingSignalId,
                            onToggleExpand = { viewModel.toggleEvent(event.id) },
                            onSelectSignal = { signal -> viewModel.selectSignal(event, signal) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SportsAgendaEventCard(
    event: SportsAgendaEvent,
    expanded: Boolean,
    activeEventId: String?,
    activeSignalId: String?,
    resolvingSignalId: String?,
    onToggleExpand: () -> Unit,
    onSelectSignal: (SportsSignalOption) -> Unit,
) {
    val spacing = HavenTheme.spacing
    val shape = MaterialTheme.shapes.medium
    val isEventActive = activeEventId == event.id

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isEventActive || expanded) HavenColors.SurfaceHigh else HavenColors.SurfaceBase, shape)
            .border(
                width = 1.dp,
                color = if (isEventActive) HavenColors.AccentBright else HavenColors.Border.copy(alpha = 0.55f),
                shape = shape,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = spacing.md, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = event.time,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = HavenColors.TextPrimary,
            )

            Box(
                modifier = Modifier
                    .size(26.dp)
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
                    Text(
                        text = "⚽",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HavenColors.SurfaceAlt.copy(alpha = 0.8f))
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                if (event.options.isEmpty()) {
                    Text(
                        text = "Actualmente no hay señales disponibles para este encuentro.",
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                } else {
                    event.options.forEach { signal ->
                        val isPlaying = isEventActive && activeSignalId == signal.id
                        val isResolving = isEventActive && resolvingSignalId == signal.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (isPlaying) HavenColors.AccentPrimary.copy(alpha = 0.35f) else HavenColors.SurfaceBase,
                                    MaterialTheme.shapes.small,
                                )
                                .clickable(enabled = !isResolving) { onSelectSignal(signal) }
                                .padding(horizontal = spacing.md, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            if (isResolving) {
                                Box(Modifier.size(8.dp).background(HavenColors.AccentBright, RoundedCornerShape(4.dp)))
                            } else {
                                Text(
                                    text = "▶",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPlaying) HavenColors.AccentBright else HavenColors.StatusSuccess,
                                )
                            }
                            Text(
                                text = signal.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = HavenColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            if (isPlaying && !isResolving) {
                                Text(
                                    text = "EN VIVO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HavenColors.AccentBright,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findSportsActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSportsActivity()
    else -> null
}
