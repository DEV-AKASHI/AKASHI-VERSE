package com.akashiverse.feature.history.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.ui.format.formatHavenDuration

/**
 * Historial compartido: «Continuar viendo» completo, ordenado por última reproducción.
 *
 * Cada tarjeta muestra póster, título resuelto, etiqueta de episodio, barra de progreso
 * lineal y tiempo restante o badge «Completado». Los botones de acción viven fuera de la
 * tarjeta enfocable para no anidar focos en Android TV.
 */
@Composable
fun HistoryContent(
    state: HistoryUiState,
    onPlay: (WatchProgress) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    var confirmClearVisible by rememberSaveable { mutableStateOf(false) }

    when {
        state.isLoading -> HavenLoadingErrorEmpty(
            state = HavenPlaceholderState.Loading(),
            modifier = modifier,
        )

        state.isEmpty -> HavenLoadingErrorEmpty(
            state = HavenPlaceholderState.Empty(
                title = "Sin historial",
                message = "Lo que reproduzcas aparecerá aquí para continuar después.",
            ),
            modifier = modifier,
        )

        else -> {
            LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    top = spacing.sm,
                    bottom = spacing.xxl,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                item(key = "header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Historial",
                            style = MaterialTheme.typography.titleMedium,
                            color = HavenColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        HavenButton(
                            text = "Vaciar",
                            onClick = { confirmClearVisible = true },
                            variant = HavenButtonVariant.Ghost,
                        )
                    }
                }

                items(state.items, key = { it.progress.mediaId }) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        HistoryItemCard(
                            item = item,
                            onClick = { onPlay(item.progress) },
                            modifier = Modifier.weight(1f),
                        )
                        HavenButton(
                            text = "Quitar",
                            onClick = { onRemove(item.progress.mediaId) },
                            variant = HavenButtonVariant.Ghost,
                        )
                    }
                }
            }

            if (confirmClearVisible) {
                ClearHistoryDialog(
                    onDismiss = { confirmClearVisible = false },
                    onConfirm = {
                        confirmClearVisible = false
                        onClear()
                    },
                )
            }
        }
    }
}

@Composable
private fun HistoryItemCard(
    item: HistoryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val cardShape = HavenGlassTokens.PanelShape
    val trackShape = RoundedCornerShape(2.dp)
    val badgeShape = HavenGlassTokens.PillShape

    HavenFocusableCard(
        onClick = onClick,
        modifier = modifier,
        shape = cardShape,
        containerColor = HavenColors.SurfaceBase,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            HavenPosterImage(
                url = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .width(56.dp)
                    .clip(MaterialTheme.shapes.small),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = HavenColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (item.episodeLabel != null) {
                    Text(
                        text = item.episodeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.AccentBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (item.progress.durationMs > 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.xxs)
                            .height(4.dp)
                            .clip(trackShape)
                            .background(HavenColors.SurfaceHigh),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.progressFraction)
                                .height(4.dp)
                                .background(HavenColors.AccentPrimary, trackShape),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val timeText = if (item.progress.durationMs > 0L) {
                        "${formatHavenDuration(item.progress.positionMs)} / ${formatHavenDuration(item.progress.durationMs)}"
                    } else {
                        formatHavenDuration(item.progress.positionMs)
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (item.isCompleted) {
                        Text(
                            text = "Completado",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = HavenColors.StatusSuccess,
                            modifier = Modifier
                                .clip(badgeShape)
                                .background(HavenColors.StatusSuccess.copy(alpha = 0.14f), badgeShape)
                                .border(1.dp, HavenColors.StatusSuccess.copy(alpha = 0.45f), badgeShape)
                                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                        )
                    } else if (item.remainingLabel != null) {
                        Text(
                            text = item.remainingLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = HavenColors.TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearHistoryDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    val spacing = HavenTheme.spacing
    val shape = MaterialTheme.shapes.medium

    LaunchedEffect(Unit) {
        runCatching { cancelFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter)
                .havenGlass(
                    shape = HavenGlassTokens.PanelShape,
                    tint = HavenColors.SurfaceBase,
                    style = HavenGlassStyle.Overlay,
                )
                .padding(spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = "¿Vaciar historial?",
                style = MaterialTheme.typography.titleMedium,
                color = HavenColors.TextPrimary,
            )
            Text(
                text = "Se eliminará todo tu progreso de reproducción guardado en este dispositivo.",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                modifier = Modifier.padding(top = spacing.sm),
            ) {
                HavenButton(
                    text = "Cancelar",
                    onClick = onDismiss,
                    variant = HavenButtonVariant.Secondary,
                    modifier = Modifier.focusRequester(cancelFocus),
                )
                HavenButton(
                    text = "Vaciar",
                    onClick = onConfirm,
                    variant = HavenButtonVariant.Primary,
                )
            }
        }
    }
}
