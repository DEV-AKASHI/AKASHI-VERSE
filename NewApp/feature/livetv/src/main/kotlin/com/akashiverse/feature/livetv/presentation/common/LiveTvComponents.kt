package com.akashiverse.feature.livetv.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.ChannelGroup
import com.akashiverse.core.model.SubtitleTextColor
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.core.player.HavenPlayerSurface
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.havenGlass
import kotlinx.coroutines.delay


/** Pestañas de categoría de la parrilla. «Todos» siempre va primero. Estilo pill con mejor jerarquía visual. */
@Composable
internal fun ChannelGroupChips(
    groups: List<ChannelGroup>,
    selectedGroupId: String?,
    onSelectGroup: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing

    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        item(key = "all") {
            val isSelected = selectedGroupId == null
            HavenPillChip(
                label = "Todos",
                selected = isSelected,
                onClick = { onSelectGroup(null) },
            )
        }
        items(groups, key = { it.id }) { group ->
            val isSelected = group.id == selectedGroupId
            HavenPillChip(
                label = group.name,
                selected = isSelected,
                onClick = { onSelectGroup(group.id) },
            )
        }
    }
}

/** Pills de filtro de ligas deportivas consistentes con [ChannelGroupChips] y enfocables por D-Pad. */
@Composable
internal fun SportsLeagueChips(
    leagues: List<String>,
    selectedLeague: String?,
    onSelectLeague: (String?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = HavenTheme.spacing.gutter,
        vertical = HavenTheme.spacing.xs,
    ),
) {
    val spacing = HavenTheme.spacing

    LazyRow(
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        item(key = "league-all") {
            HavenPillChip(
                label = "Todas",
                selected = selectedLeague == null,
                onClick = { onSelectLeague(null) },
            )
        }
        items(leagues, key = { "league-$it" }) { league ->
            HavenPillChip(
                label = league,
                selected = selectedLeague.equals(league, ignoreCase = true),
                onClick = { onSelectLeague(league) },
            )
        }
    }
}

/** Pill compacta con contraste claro y foco visible de D-Pad (borde neón + escala en draw phase). */
@Composable
internal fun HavenPillChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    com.akashiverse.core.ui.component.HavenFilterChip(text = label, selected = selected, onClick = onClick, modifier = modifier)
}

/** Encabezado atmosférico en capas para Agenda Deportiva (móvil y TV). */
@Composable
internal fun SportsAgendaHeader(
    agendaDateLabel: String?,
    eventCount: Int,
    subtitle: String,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
    refreshButtonVariant: HavenButtonVariant = HavenButtonVariant.Ghost,
) {
    val spacing = HavenTheme.spacing

    Box(
        modifier = modifier
            .fillMaxWidth()
            .havenGlass(
                shape = HavenGlassTokens.PanelShape,
                tint = HavenColors.SurfaceBase,
                selected = eventCount > 0,
                style = HavenGlassStyle.Panel,
            )
            .padding(horizontal = spacing.md, vertical = spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = if (agendaDateLabel != null) {
                        "Agenda - $agendaDateLabel"
                    } else {
                        "Agenda Deportiva"
                    },
                    style = titleStyle,
                    fontWeight = FontWeight.Bold,
                    color = HavenColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    if (eventCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(HavenColors.StatusSuccess),
                        )
                        Text(
                            text = "EN DIRECTO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = HavenColors.StatusSuccess,
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = HavenColors.TextSecondary,
                        )
                    }
                    Text(
                        text = "$eventCount eventos",
                        style = MaterialTheme.typography.labelSmall,
                        color = HavenColors.TextSecondary,
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HavenButton(
                text = "Actualizar",
                onClick = onRefresh,
                variant = refreshButtonVariant,
            )
        }
    }
}

/** Estado vacío de Agenda Deportiva con acciones explícitas para actualizar o ir a TV en vivo. */
@Composable
internal fun SportsEmptyState(
    title: String,
    message: String,
    onRefresh: () -> Unit,
    onOpenLiveChannels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter, vertical = spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(2.dp)
                .background(HavenColors.AccentPrimary),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = HavenColors.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .padding(top = spacing.lg),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = HavenColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .padding(top = spacing.sm),
        )
        Row(
            modifier = Modifier.padding(top = spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HavenButton(
                text = "Actualizar",
                onClick = onRefresh,
                variant = HavenButtonVariant.Primary,
            )
            HavenButton(
                text = "Ver Canales TV",
                onClick = onOpenLiveChannels,
                variant = HavenButtonVariant.Secondary,
            )
        }
    }
}

/** Fila de canal: logo, nombre, categoría y estado activo con indicador de señal y estilo mejorado. */
@Composable
internal fun ChannelRow(
    channel: Channel, isCurrent: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    schedule: com.akashiverse.core.model.ChannelSchedule? = null,
    nowMs: Long = System.currentTimeMillis(), isFavorite: Boolean = false, onToggleFavorite: (() -> Unit)? = null,
) {
    val spacing = HavenTheme.spacing
    var isFocused by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().havenGlass(shape = HavenGlassTokens.ControlShape,
        selected = isCurrent, focused = isFocused, style = HavenGlassStyle.Panel),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).onFocusChanged { isFocused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = spacing.md, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
            ChannelLogoBadge(channel.name, channel.logoUrl, isCurrent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        channel.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = HavenColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (channel.isHybridEmbed) {
                        Text(
                            text = "Híbrido",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = HavenColors.AccentBright,
                            modifier = Modifier
                                .background(
                                    HavenColors.AccentPrimary.copy(alpha = 0.18f),
                                    RoundedCornerShape(6.dp),
                                )
                                .border(
                                    1.dp,
                                    HavenColors.AccentPrimary.copy(alpha = 0.45f),
                                    RoundedCornerShape(6.dp),
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
                val current = schedule?.current
                if (current != null) {
                    Text("Ahora · ${current.title}", style = MaterialTheme.typography.bodyMedium,
                        color = HavenColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val progress = ((nowMs - current.startsAtMs).toDouble() / (current.endsAtMs - current.startsAtMs)).toFloat().coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(3.dp).background(HavenColors.SurfaceHigh)) {
                        Box(Modifier.fillMaxWidth(progress).height(3.dp).background(HavenColors.AccentPrimary))
                    }
                } else channel.group?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                schedule?.next?.let { next ->
                    val time = java.time.Instant.ofEpochMilli(next.startsAtMs).atZone(java.time.ZoneId.systemDefault())
                        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                    Text("Después · $time · ${next.title}", style = MaterialTheme.typography.bodyMedium,
                        color = HavenColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (isCurrent) Text("En reproducción", style = MaterialTheme.typography.labelMedium,
                    color = HavenColors.StatusSuccess)
            }
        }
        if (onToggleFavorite != null) com.akashiverse.core.ui.component.HavenGlassIconButton(
            onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(if (isFavorite) DesignR.drawable.ic_haven_heart_filled else DesignR.drawable.ic_haven_heart_outline),
                contentDescription = if (isFavorite) "Quitar ${channel.name} de favoritos" else "Agregar ${channel.name} a favoritos",
                tint = if (isFavorite) HavenColors.AccentBright else HavenColors.TextSecondary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun ChannelLogoBadge(
    name: String,
    logoUrl: String?,
    isCurrent: Boolean,
) {
    var loadFailed by remember(logoUrl) { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val validUrl = logoUrl?.trim()
        ?.takeIf { it.isNotEmpty() && !it.contains("imgur.com", ignoreCase = true) }
    val borderColor = if (isCurrent) HavenColors.AccentPrimary else HavenGlassTokens.EdgeShadow

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(HavenColors.SurfaceHigh.copy(alpha = 0.55f))
            .border(1.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = channelMonogram(name),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (isCurrent) HavenColors.AccentPrimary else HavenColors.TextPrimary,
        )
        if (validUrl != null && !loadFailed) {
            HavenPosterImage(
                url = validUrl,
                contentDescription = name,
                aspectRatio = 1f,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun channelMonogram(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase()
        words.size == 1 -> words[0].take(2).uppercase()
        else -> "TV"
    }
}

/**
 * Surface de reproducción en vivo.
 * - En modo normal (16:9): muestra el player con el nombre del canal y botón para expandir a pantalla completa.
 * - En pantalla completa: reproduce en formato inmersivo; al tocar la pantalla muestra/oculta los controles
 *   superiores (volver, nombre del canal, badge EN VIVO, salir) y los botones inferiores de zapping.
 */
@Composable
internal fun LivePlayerSurface(
    state: LiveTvUiState,
    controller: HavenPlayerController,
    isFullscreen: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    onPreviousChannel: (() -> Unit)? = null,
    onNextChannel: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val channel = state.currentChannel
    val isHybrid = channel?.isHybridEmbed == true
    var showControls by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    val fullscreenFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isFullscreen, state.currentChannelId) {
        if (isFullscreen) {
            showControls = true
            interactionNonce++
        }
    }

    LaunchedEffect(isFullscreen, showControls) {
        if (isFullscreen && !showControls) {
            runCatching { fullscreenFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(
        isFullscreen,
        showControls,
        interactionNonce,
        isHybrid,
        state.player.isPlaying,
        state.player.hasRenderedFirstFrame,
        state.currentChannelId,
        state.error,
        state.playbackPreferences.controlsTimeoutSeconds,
    ) {
        val readyToAutoHide = isHybrid || (state.player.isPlaying && state.player.hasRenderedFirstFrame)
        if (
            isFullscreen &&
            showControls &&
            readyToAutoHide &&
            state.error == null
        ) {
            delay(state.playbackPreferences.controlsTimeoutSeconds.coerceAtLeast(2) * 1_000L)
            showControls = false
        }
    }

    Box(
        modifier = modifier
            .background(HavenColors.BgPrimary)
            .then(
                if (isFullscreen && state.currentChannelId != null) {
                    Modifier
                        .focusRequester(fullscreenFocusRequester)
                        .focusable()
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val isNavOrOk = event.key in setOf(
                                Key.DirectionCenter,
                                Key.Enter,
                                Key.DirectionUp,
                                Key.DirectionDown,
                                Key.DirectionLeft,
                                Key.DirectionRight,
                            )
                            if (!isNavOrOk) return@onPreviewKeyEvent false
                            interactionNonce++
                            if (!showControls) {
                                showControls = true
                                true
                            } else {
                                false
                            }
                        }
                } else {
                    Modifier
                },
            )
            .then(
                if (isFullscreen && state.currentChannelId != null && !isHybrid) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        showControls = !showControls
                        if (showControls) {
                            interactionNonce++
                        }
                    }
                } else Modifier
            ),
    ) {
        if (state.currentChannelId != null && isHybrid) {
            HavenHybridChannelWebView(
                embedUrl = channel.url,
                channelName = channel.name,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (state.currentChannelId != null) {
            HavenPlayerSurface(
                controller = controller,
                modifier = Modifier.fillMaxSize(),
                subtitleFontScale = state.playbackPreferences.subtitleFontScale,
                subtitleBackground = state.playbackPreferences.subtitleBackground,
                subtitleColor = when (state.playbackPreferences.subtitleTextColor) {
                    SubtitleTextColor.WHITE -> HavenColors.TextPrimary
                    SubtitleTextColor.YELLOW -> HavenColors.SubtitleYellow
                    SubtitleTextColor.CYAN -> HavenColors.AccentBright
                }.toArgb(),
                subtitlePosition = state.playbackPreferences.subtitlePosition,
            )
            if (!state.player.hasRenderedFirstFrame && state.error == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(HavenColors.BgPrimary.copy(alpha = 0.55f))
                        .padding(spacing.md),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .havenGlass(
                                shape = HavenGlassTokens.PanelShape,
                                tint = HavenColors.SurfaceBase,
                                selected = true,
                                style = HavenGlassStyle.Overlay,
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(8.dp).background(HavenColors.AccentBright, RoundedCornerShape(4.dp)))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Conectando señal...",
                                style = MaterialTheme.typography.labelLarge,
                                color = HavenColors.TextPrimary,
                            )
                            if (!channel?.name.isNullOrBlank()) {
                                Text(
                                    text = channel!!.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HavenColors.AccentBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            val errorMessage = state.error
            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(HavenColors.BgPrimary.copy(alpha = 0.72f))
                        .padding(
                            start = spacing.md,
                            end = spacing.md,
                            top = spacing.sm,
                            bottom = if (!isFullscreen && channel != null) 44.dp else spacing.md,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .havenGlass(
                                shape = HavenGlassTokens.PanelShape,
                                tint = HavenColors.SurfaceBase,
                                style = HavenGlassStyle.Overlay,
                            )
                            .padding(horizontal = spacing.lg, vertical = spacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        if (isFullscreen && !channel?.name.isNullOrBlank()) {
                            Text(
                                text = channel!!.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = HavenColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = HavenColors.StatusWarning,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (onRetry != null || onNextChannel != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (onRetry != null) {
                                    HavenButton(
                                        text = "Reintentar",
                                        onClick = {
                                            interactionNonce++
                                            onRetry()
                                        },
                                        variant = HavenButtonVariant.Primary,
                                    )
                                }
                                if (onNextChannel != null) {
                                    HavenButton(
                                        text = "Siguiente",
                                        onClick = {
                                            interactionNonce++
                                            onNextChannel()
                                        },
                                        variant = HavenButtonVariant.Secondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Elige un canal para empezar",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.TextSecondary,
                )
            }
        }

        // Overlay modo normal (16:9)
        if (!isFullscreen && channel != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(HavenColors.BgPrimary.copy(alpha = 0.86f))
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = HavenColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val isConnecting = !isHybrid && !state.player.hasRenderedFirstFrame && state.error == null
                Text(
                    text = when {
                        state.error != null -> "SIN SEÑAL"
                        isHybrid -> "HÍBRIDO"
                        isConnecting -> "CONECTANDO"
                        else -> "EN VIVO"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        state.error != null -> HavenColors.StatusWarning
                        isHybrid -> HavenColors.AccentBright
                        isConnecting -> HavenColors.AccentBright
                        else -> HavenColors.StatusSuccess
                    },
                )
                if (onToggleFullscreen != null) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(DesignR.drawable.ic_haven_fullscreen),
                            contentDescription = "Pantalla completa",
                            tint = HavenColors.TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Overlay modo pantalla completa (inmersivo)
        if (isFullscreen && showControls && channel != null) {
            // Barra superior flotante
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(HavenColors.BgPrimary.copy(alpha = 0.85f))
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (onToggleFullscreen != null) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(DesignR.drawable.ic_haven_back),
                            contentDescription = "Salir de pantalla completa",
                            tint = HavenColors.TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = HavenColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = channel.group ?: "TV en vivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                        maxLines = 1,
                    )
                }
                Text(
                    text = when {
                        state.error != null -> "SIN SEÑAL"
                        isHybrid -> "HÍBRIDO"
                        !state.player.hasRenderedFirstFrame -> "CONECTANDO"
                        else -> "EN VIVO"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = HavenColors.BgPrimary,
                    modifier = Modifier
                        .background(
                            color = when {
                                state.error != null -> HavenColors.StatusWarning
                                isHybrid -> HavenColors.AccentBright
                                !state.player.hasRenderedFirstFrame -> HavenColors.AccentBright
                                else -> HavenColors.StatusSuccess
                            },
                            shape = RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                if (onToggleFullscreen != null) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(DesignR.drawable.ic_haven_fullscreen_exit),
                            contentDescription = "Salir de pantalla completa",
                            tint = HavenColors.TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Controles de zapping en pantalla completa (abajo) cuando no hay overlay de error
            if (state.error == null && (onPreviousChannel != null || onNextChannel != null)) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onPreviousChannel != null) {
                        HavenButton(
                            text = "◄ Anterior",
                            onClick = {
                                interactionNonce++
                                onPreviousChannel()
                            },
                            variant = HavenButtonVariant.Secondary,
                        )
                    }
                    if (onNextChannel != null) {
                        HavenButton(
                            text = "Siguiente ►",
                            onClick = {
                                interactionNonce++
                                onNextChannel()
                            },
                            variant = HavenButtonVariant.Secondary,
                        )
                    }
                }
            }
        }
    }
}
