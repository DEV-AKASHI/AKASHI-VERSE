package com.akashiverse.feature.detail.presentation.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.RelatedTitle
import com.akashiverse.core.player.HavenInlineVideoPreview
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenContentRow
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.component.HavenListRow
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.HavenSeasonSelector
import com.akashiverse.core.ui.component.HavenTopBar
import com.akashiverse.feature.detail.presentation.common.DetailUiState
import com.akashiverse.feature.detail.presentation.common.DetailViewModel
import com.akashiverse.feature.detail.presentation.common.FranchiseSortOrder
import com.akashiverse.feature.detail.presentation.common.HavenTrailerPreview
import com.akashiverse.feature.detail.presentation.common.PersonFilmographyUi
import com.akashiverse.feature.detail.presentation.common.detailSubtitle
import com.akashiverse.feature.detail.presentation.common.displayTitle
import com.akashiverse.feature.detail.presentation.common.metaLine
import com.akashiverse.feature.detail.presentation.common.playbackTitle

/**
 * Detalle en TV: columna fija con póster y acciones, y columna flexible con metadatos
 * enriquecidos, reparto/dirección interactivos, Saga/Universo, episodios, y recomendaciones.
 */
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    onPlay: (mediaId: String, episodeId: String?, title: String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenMedia: (String) -> Unit = {},
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail

    Box(modifier = modifier.fillMaxSize().background(HavenColors.BgPrimary)) {
        // Fondo atmosférico de gran formato estilo Netflix TV con auto-preview en video
        if (detail != null) {
            HavenPosterImage(
                url = detail.backdropUrl ?: detail.posterUrl,
                contentScale = if (detail.backdropUrl.isNullOrBlank() || detail.backdropUrl == detail.posterUrl) ContentScale.Fit else ContentScale.Crop,
                imageAlignment = Alignment.CenterEnd,
                contentDescription = null,
                aspectRatio = 16f / 9f,
                modifier = Modifier.fillMaxSize(),
            )
            if (!detail.trailerUrl.isNullOrBlank()) {
                HavenInlineVideoPreview(
                    preferences = if (detail.id.startsWith("explore:")) null else state.playbackPreferences.withTitleOverride(null, detail.type),
                    previewUrl = detail.trailerUrl,
                    active = state.personFilmography == null,
                    muted = true,
                    startDelayMs = 800L,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                HavenColors.BgPrimary.copy(alpha = 0.96f),
                                HavenColors.BgPrimary.copy(alpha = 0.80f),
                                HavenColors.BgPrimary.copy(alpha = 0.65f),
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                HavenColors.BgPrimary.copy(alpha = 0.65f),
                                Color.Transparent,
                                HavenColors.BgPrimary.copy(alpha = 0.96f),
                            ),
                        ),
                    ),
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            HavenTopBar(title = "Detalle", onBack = onBack)

            when {
                state.isLoading -> HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Loading("Cargando detalle"),
                    modifier = Modifier.weight(1f),
                )

                detail == null -> HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Error(
                        message = state.error ?: "No se pudo cargar el detalle",
                        retryLabel = "Reintentar",
                    ),
                    modifier = Modifier.weight(1f),
                    onRetry = viewModel::load,
                )

                else -> DetailBody(
                    state = state,
                    detail = detail,
                    onSelectSeason = viewModel::selectSeason,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleMovieWatched = viewModel::toggleMovieWatched,
                    onToggleEpisodeWatched = { ep -> viewModel.toggleEpisodeWatched(ep.id) },
                    onToggleSeasonWatched = viewModel::toggleSeasonWatched,
                    onOpenPerson = viewModel::openPersonFilmography,
                    onSelectFranchiseOrder = viewModel::setFranchiseOrder,
                    onOpenMedia = onOpenMedia,
                    onPlay = onPlay,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    val filmography = state.personFilmography
    if (filmography != null) {
        TvFilmographyDialog(
            filmography = filmography,
            onDismiss = viewModel::closePersonFilmography,
            onSelectItem = { id ->
                viewModel.closePersonFilmography()
                onOpenMedia(id)
            },
        )
    }
}

@Composable
private fun DetailBody(
    state: DetailUiState,
    detail: MediaDetail,
    onSelectSeason: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleMovieWatched: () -> Unit,
    onToggleEpisodeWatched: (Episode) -> Unit,
    onToggleSeasonWatched: (Int) -> Unit,
    onOpenPerson: (String) -> Unit,
    onSelectFranchiseOrder: (FranchiseSortOrder) -> Unit,
    onOpenMedia: (String) -> Unit,
    onPlay: (String, String?, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val season = detail.seasons.firstOrNull { it.number == state.selectedSeason } ?: detail.seasons.firstOrNull()
    val playFocus = remember { FocusRequester() }

    val orderedFranchise = remember(detail.relatedTitles, state.franchiseOrder) {
        when (state.franchiseOrder) {
            FranchiseSortOrder.RELEASE_ORDER -> detail.relatedTitles.sortedBy { it.year ?: Int.MAX_VALUE }
            FranchiseSortOrder.CHRONOLOGICAL -> detail.relatedTitles
        }
    }

    val extraMeta = remember(detail) {
        listOfNotNull(
            detail.durationMinutes?.let { "${it} min" },
            detail.certification?.takeIf { it.isNotBlank() },
            detail.studio?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }
    val playPrimary = {
        val primaryEpisode = state.primaryEpisode
        if (primaryEpisode != null) {
            onPlay(detail.id, primaryEpisode.id, playbackTitle(detail, primaryEpisode))
        } else {
            onPlay(detail.id, null, playbackTitle(detail, null))
        }
    }

    LaunchedEffect(detail.id) { runCatching { playFocus.requestFocus() } }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        Column(
            modifier = Modifier
                .width(260.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            HavenPosterImage(
                url = detail.posterUrl ?: detail.backdropUrl,
                contentDescription = detail.title,
                modifier = Modifier.fillMaxWidth(),
            )
            HavenButton(
                text = state.primaryPlayLabel,
                onClick = playPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(playFocus),
            )
            HavenButton(
                text = if (state.isFavorite) "En Mi lista" else "Mi lista",
                onClick = onToggleFavorite,
                modifier = Modifier.fillMaxWidth(),
                variant = HavenButtonVariant.Secondary,
            )
            if (detail.seasons.isEmpty()) {
                HavenButton(
                    text = if (state.isMovieWatched) "✓ Vista" else "Marcar como vista",
                    onClick = onToggleMovieWatched,
                    modifier = Modifier.fillMaxWidth(),
                    variant = if (state.isMovieWatched) HavenButtonVariant.Primary else HavenButtonVariant.Ghost,
                )
            }
            Text(
                text = detail.metaLine(),
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
            if (extraMeta.isNotBlank()) {
                Text(
                    text = extraMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.AccentBright,
                )
            }
            if (detail.genres.isNotEmpty()) {
                Text(
                    text = detail.genres.joinToString(" | "),
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.TextSecondary,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            contentPadding = PaddingValues(bottom = spacing.xl),
        ) {
            item(key = "tv-trailer-preview") {
                HavenTrailerPreview(
                        playbackPreferences = state.playbackPreferences,
                    detail = detail,
                    onWatchNow = playPrimary, showWatchAction = false,
                )
            }

            item(key = "tv-detail-header") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = HavenColors.TextPrimary,
                    )
                    val overview = detail.overview
                    if (!overview.isNullOrBlank()) {
                        Text(
                            text = overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HavenColors.TextSecondary,
                        )
                    }
                }
            }

            if (detail.directors.isNotEmpty()) {
                item(key = "tv-detail-directors") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = "Dirección",
                            style = MaterialTheme.typography.labelMedium,
                            color = HavenColors.TextSecondary,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            items(detail.directors, key = { "dir-$it" }) { person ->
                                HavenButton(
                                    text = person,
                                    onClick = { onOpenPerson(person) },
                                    variant = HavenButtonVariant.Secondary,
                                )
                            }
                        }
                    }
                }
            }

            if (detail.cast.isNotEmpty()) {
                item(key = "tv-detail-cast") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = "Reparto",
                            style = MaterialTheme.typography.labelMedium,
                            color = HavenColors.TextSecondary,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            items(detail.cast.take(10), key = { "cast-$it" }) { person ->
                                HavenButton(
                                    text = person,
                                    onClick = { onOpenPerson(person) },
                                    variant = HavenButtonVariant.Ghost,
                                )
                            }
                        }
                    }
                }
            }

            if (detail.seasons.isNotEmpty()) {
                item(key = "tv-detail-seasons") {
                    HavenSeasonSelector(
                        seasons = detail.seasons.map { it.number to "${it.name} (${it.episodes.size} episodios)" },
                        selectedSeason = state.selectedSeason,
                        onSelectSeason = onSelectSeason,
                        modifier = Modifier.padding(horizontal = spacing.xs),
                    )
                }
            }

            if (season != null && season.episodes.isNotEmpty()) {
                item(key = "season-watch-action") {
                    val allWatched = season.episodes.all { it.id in state.completedEpisodes }
                    HavenButton(if (allWatched) "Marcar temporada sin ver" else "Marcar temporada como vista",
                        onClick = { onToggleSeasonWatched(season.number) }, variant = HavenButtonVariant.Secondary)
                }
                itemsIndexed(season.episodes, key = { idx, ep -> "${ep.id}#$idx" }) { _, episode ->
                    val watched = episode.id in state.completedEpisodes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        HavenListRow(
                            title = episode.displayTitle(),
                            subtitle = if (watched) "Temporada ${episode.season} · Visto" else "Temporada ${episode.season}",
                            onClick = {
                                onPlay(detail.id, episode.id, playbackTitle(detail, episode))
                            },
                            leading = {
                                HavenPosterImage(
                                    url = episode.thumbnailUrl ?: detail.backdropUrl ?: detail.posterUrl,
                                    contentDescription = episode.title,
                                    modifier = Modifier.width(72.dp),
                                    aspectRatio = 16f / 9f,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                        HavenButton(
                            text = if (watched) "✓" else "Marcar",
                            onClick = { onToggleEpisodeWatched(episode) },
                            variant = if (watched) HavenButtonVariant.Primary else HavenButtonVariant.Secondary,
                        )
                    }
                }
            }

            if (orderedFranchise.isNotEmpty()) {
                item(key = "tv-detail-franchise") {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = spacing.md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Saga y Universo",
                                style = MaterialTheme.typography.titleMedium,
                                color = HavenColors.TextPrimary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                FranchiseSortOrder.entries.forEach { order ->
                                    HavenButton(
                                        text = order.label,
                                        onClick = { onSelectFranchiseOrder(order) },
                                        variant = if (state.franchiseOrder == order) {
                                            HavenButtonVariant.Primary
                                        } else {
                                            HavenButtonVariant.Ghost
                                        },
                                    )
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            items(orderedFranchise, key = { "rel-${it.id}" }) { rel: RelatedTitle ->
                                HavenFocusableCard(
                                    onClick = { onOpenMedia(rel.id) },
                                    modifier = Modifier.width(136.dp),
                                ) {
                                    HavenPosterContent(
                                        title = rel.title,
                                        posterUrl = rel.posterUrl,
                                        subtitle = rel.year?.toString() ?: rel.relationLabel,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.recommendations.isNotEmpty()) {
                item(key = "tv-detail-recs") {
                    HavenContentRow(
                        title = if (detail.id.startsWith("explore:")) "Similares y del mismo género" else "También te puede gustar",
                        items = state.recommendations,
                        onItemClick = { item: MediaItem -> onOpenMedia(item.id) },
                        itemKey = { it.id },
                    ) { item ->
                        HavenPosterContent(
                            title = item.title,
                            posterUrl = item.posterUrl,
                            subtitle = item.year?.toString() ?: item.overview,
                            rating = item.rating,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvFilmographyDialog(
    filmography: PersonFilmographyUi,
    onDismiss: () -> Unit,
    onSelectItem: (String) -> Unit,
) {
    val spacing = HavenTheme.spacing
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(min = 420.dp, max = 640.dp)
                .havenGlass(
                    shape = HavenGlassTokens.PanelShape,
                    tint = HavenColors.SurfaceBase,
                    style = HavenGlassStyle.Overlay,
                )
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Filmografía: ${filmography.personName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = HavenColors.TextPrimary,
                )
                HavenButton(text = "Cerrar", onClick = onDismiss, variant = HavenButtonVariant.Ghost)
            }
            when {
                filmography.isLoading -> Text(
                    text = "Buscando títulos...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.TextSecondary,
                )
                filmography.items.isEmpty() -> Text(
                    text = filmography.error ?: "No se encontraron más títulos en el catálogo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.TextSecondary,
                )
                else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    items(filmography.items, key = { it.id }) { item ->
                        HavenButton(
                            text = item.title,
                            onClick = { onSelectItem(item.id) },
                            variant = HavenButtonVariant.Secondary,
                        )
                    }
                }
            }
        }
    }
}
