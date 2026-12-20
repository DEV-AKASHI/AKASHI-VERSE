package com.akashiverse.feature.player.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenContentRow
import com.akashiverse.core.ui.component.HavenImageDefaults
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.havenBackdrop

/** A quiet, explicit choice after playback; another title never starts by itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostPlaybackPanel(
    title: String,
    items: List<MediaItem>,
    loading: Boolean,
    failed: Boolean,
    favoriteIds: Set<String>,
    hiddenCount: Int,
    canUndo: Boolean,
    onOpenMedia: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onHide: (String) -> Unit,
    onUndo: () -> Unit,
    onRestore: () -> Unit,
    onRetry: () -> Unit,
    onReplay: () -> Unit,
    onBrowse: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    nextEpisodeLabel: String? = null,
    onNextEpisode: (() -> Unit)? = null,
) {
    val spacing = HavenTheme.spacing
    val featured = items.firstOrNull()
    val firstAction = remember { FocusRequester() }
    BoxWithConstraints(modifier.fillMaxSize().havenBackdrop().safeDrawingPadding()) {
        val wide = maxWidth >= 600.dp
        val tv = spacing.gutter >= 40.dp
        LaunchedEffect(featured?.id, onNextEpisode != null) {
            withFrameNanos { }
            if (tv) runCatching { firstAction.requestFocus() }
        }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.xl),
        ) {
            Column(Modifier.padding(horizontal = spacing.gutter), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    Text("¿Qué vemos ahora?", modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium, color = HavenColors.TextPrimary)
                    HavenButton("Cerrar", onClose, variant = HavenButtonVariant.Ghost)
                }
                Text("Porque viste «$title»", style = MaterialTheme.typography.bodyLarge,
                    color = HavenColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (onNextEpisode != null) {
                    HavenButton(nextEpisodeLabel ?: "Siguiente episodio", onNextEpisode,
                        modifier = Modifier.focusRequester(firstAction))
                }
            }
            if (featured != null) {
                if (wide) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                        FeaturedSuggestion(featured, featured.id in favoriteIds, onOpenMedia, onToggleFavorite, onHide,
                            Modifier.weight(0.48f).padding(start = spacing.gutter),
                            if (onNextEpisode == null) Modifier.focusRequester(firstAction) else Modifier)
                        MoreSuggestions(items.drop(1), Modifier.weight(0.52f), if (tv) 144.dp else 124.dp, onOpenMedia)
                    }
                } else {
                    FeaturedSuggestion(featured, featured.id in favoriteIds, onOpenMedia, onToggleFavorite, onHide,
                        Modifier.padding(horizontal = spacing.gutter),
                        if (onNextEpisode == null) Modifier.focusRequester(firstAction) else Modifier)
                    MoreSuggestions(items.drop(1), Modifier.fillMaxWidth(), 124.dp, onOpenMedia)
                }
            } else {
                Column(Modifier.padding(horizontal = spacing.gutter), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                    Text(when { loading -> "Buscando algo para ti…"; failed -> "No pudimos cargar las recomendaciones";
                        else -> "Por ahora no hay más sugerencias para este contenido" },
                        style = MaterialTheme.typography.titleMedium, color = HavenColors.TextPrimary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    if (!loading) HavenButton("Buscar sugerencias de nuevo", onRetry, variant = HavenButtonVariant.Secondary)
                }
            }
            Column(Modifier.padding(horizontal = spacing.gutter), verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                if (canUndo) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Text("Sugerencia ocultada", style = MaterialTheme.typography.bodyMedium,
                            color = HavenColors.TextSecondary, modifier = Modifier.align(Alignment.CenterVertically)
                                .semantics { liveRegion = LiveRegionMode.Polite })
                        HavenButton("Deshacer", onUndo, variant = HavenButtonVariant.Secondary)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    HavenButton("Volver a ver", onReplay, variant = HavenButtonVariant.Secondary,
                        modifier = if (featured == null && onNextEpisode == null) Modifier.focusRequester(firstAction) else Modifier)
                    HavenButton("Volver a explorar", onBrowse, variant = HavenButtonVariant.Ghost)
                    if (hiddenCount > 0) HavenButton("Recuperar sugerencias ocultas", onRestore, variant = HavenButtonVariant.Ghost)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturedSuggestion(
    item: MediaItem,
    saved: Boolean,
    onOpen: (String) -> Unit,
    onFavorite: (String) -> Unit,
    onHide: (String) -> Unit,
    modifier: Modifier,
    actionModifier: Modifier,
) {
    val spacing = HavenTheme.spacing
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing.md)) {
        if (!item.backdropUrl.isNullOrBlank()) {
            HavenPosterImage(url = item.backdropUrl, contentDescription = null,
                aspectRatio = HavenImageDefaults.BackdropAspectRatio,
                modifier = Modifier.fillMaxWidth().clip(HavenGlassTokens.PanelShape))
            SuggestionDescription(item, Modifier, 2)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.lg)) {
                HavenPosterImage(url = item.posterUrl, contentDescription = null,
                    aspectRatio = HavenImageDefaults.PosterAspectRatio,
                    modifier = Modifier.width(112.dp).clip(HavenGlassTokens.ControlShape), contentScale = ContentScale.Fit)
                SuggestionDescription(item, Modifier.weight(1f), 4)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            HavenButton("Ver detalles", { onOpen(item.id) }, modifier = actionModifier)
            HavenButton(if (saved) "Quitar de Mi lista" else "Guardar en Mi lista", { onFavorite(item.id) }, variant = HavenButtonVariant.Secondary)
            HavenButton("No me interesa", { onHide(item.id) }, variant = HavenButtonVariant.Ghost)
        }
    }
}

@Composable
private fun SuggestionDescription(item: MediaItem, modifier: Modifier, titleLines: Int) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm)) {
        Text(item.title, style = MaterialTheme.typography.headlineSmall, color = HavenColors.TextPrimary,
            maxLines = titleLines, overflow = TextOverflow.Ellipsis)
        val metadata = listOfNotNull(item.year?.toString(), item.rating?.takeIf { it in 0.0..10.0 }?.let {
            String.format(java.util.Locale.getDefault(), "%.1f / 10", it)
        }).joinToString(" · ")
        if (metadata.isNotEmpty()) Text(metadata, style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
        item.overview?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MoreSuggestions(items: List<MediaItem>, modifier: Modifier, posterWidth: androidx.compose.ui.unit.Dp, onOpen: (String) -> Unit) {
    if (items.isNotEmpty()) HavenContentRow(title = "También para ti", items = items, modifier = modifier,
        itemKey = { it.id }, onItemClick = { onOpen(it.id) }) { item ->
        HavenPosterContent(title = item.title, posterUrl = item.posterUrl, rating = item.rating,
            subtitle = item.year?.toString(), modifier = Modifier.width(posterWidth))
    }
}
