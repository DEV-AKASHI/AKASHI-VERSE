package com.akashiverse.feature.detail.presentation.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.ui.format.formatHavenDuration
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenContentGrid
import com.akashiverse.core.ui.component.HavenContentRow
import com.akashiverse.core.ui.component.HavenGlassIconButton
import com.akashiverse.core.ui.component.HavenListRow
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.HavenSeasonSelector
import com.akashiverse.core.ui.component.HavenTopBar
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.feature.detail.presentation.common.DetailViewModel
import com.akashiverse.feature.detail.presentation.common.FranchiseSortOrder
import com.akashiverse.feature.detail.presentation.common.HavenTrailerPreview
import com.akashiverse.feature.detail.presentation.common.PersonFilmographyUi
import com.akashiverse.feature.detail.presentation.common.detailSubtitle
import com.akashiverse.feature.detail.presentation.common.displayTitle
import com.akashiverse.feature.detail.presentation.common.havenTypeLabel
import com.akashiverse.feature.detail.presentation.common.metaLine
import com.akashiverse.feature.detail.presentation.common.playbackTitle

/**
 * Detalle en móvil: póster, metadatos, CTA de reproducción, «Mi lista», selector de
 * temporadas y episodios en una sola columna.
 *
 * «Reproducir» navega directo al reproductor: allí se resuelven las fuentes. Los
 * episodios hacen lo mismo con su propio `episodeId`.
 */
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    onPlay: (mediaId: String, episodeId: String?, title: String) -> Unit,
    onOpenMedia: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail

    Box(modifier = modifier.fillMaxSize().background(HavenColors.BgPrimary)) {
        when {
            state.isLoading -> Column(modifier = Modifier.fillMaxSize()) {
                HavenTopBar(title = "Detalle", onBack = onBack)
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Loading("Cargando detalle"),
                    modifier = Modifier.weight(1f),
                )
            }

            detail == null -> Column(modifier = Modifier.fillMaxSize()) {
                HavenTopBar(title = "Detalle", onBack = onBack)
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Error(
                        message = state.error ?: "No se pudo cargar el detalle",
                        retryLabel = "Reintentar",
                    ),
                    modifier = Modifier.weight(1f),
                    onRetry = viewModel::load,
                )
            }

            else -> {
                DetailBody(
                    playbackPreferences = state.playbackPreferences,
                    detail = detail,
                    selectedSeason = state.selectedSeason,
                    isFavorite = state.isFavorite,
                    isMovieWatched = state.isMovieWatched,
                    resumePositionMs = state.resumePositionMs,
                    completedEpisodes = state.completedEpisodes,
                    recommendations = state.recommendations,
                    franchiseOrder = state.franchiseOrder,
                    primaryEpisode = state.primaryEpisode,
                    primaryPlayLabel = state.primaryPlayLabel,
                    onSelectSeason = viewModel::selectSeason,
                    onSelectFranchiseOrder = viewModel::setFranchiseOrder,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleMovieWatched = viewModel::toggleMovieWatched,
                    onToggleEpisodeWatched = viewModel::toggleEpisodeWatched,
                    onToggleSeasonWatched = viewModel::toggleSeasonWatched,
                    onOpenPerson = viewModel::openPersonFilmography,
                    onOpenMedia = onOpenMedia,
                    onPlay = onPlay,
                    modifier = Modifier.fillMaxSize(),
                )

                // Botón flotante de regreso sobre el Backdrop Hero (cristal estático, objetivo táctil 48dp)
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .size(48.dp)
                        .havenGlass(
                            shape = CircleShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Chrome,
                        ),
                ) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_back),
                        contentDescription = "Volver",
                        tint = HavenColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        state.personFilmography?.let { filmography ->
            PersonFilmographySheet(
                filmography = filmography,
                onDismiss = viewModel::closePersonFilmography,
                onOpenMedia = { targetId ->
                    viewModel.closePersonFilmography()
                    onOpenMedia(targetId)
                },
            )
        }
    }
}

@Composable
private fun DetailBody(
    playbackPreferences: com.akashiverse.core.model.PlaybackPreferences,
    detail: MediaDetail,
    selectedSeason: Int?,
    isFavorite: Boolean,
    isMovieWatched: Boolean,
    resumePositionMs: Long,
    completedEpisodes: Set<String>,
    recommendations: List<MediaItem>,
    franchiseOrder: FranchiseSortOrder,
    primaryEpisode: com.akashiverse.core.model.Episode?,
    primaryPlayLabel: String,
    onSelectSeason: (Int) -> Unit,
    onSelectFranchiseOrder: (FranchiseSortOrder) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleMovieWatched: () -> Unit,
    onToggleEpisodeWatched: (String) -> Unit,
    onToggleSeasonWatched: (Int) -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenMedia: (String) -> Unit,
    onPlay: (String, String?, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val season = detail.seasons.firstOrNull { it.number == selectedSeason } ?: detail.seasons.firstOrNull()
    val orderedRelated = remember(detail.relatedTitles, franchiseOrder) {
        when (franchiseOrder) {
            FranchiseSortOrder.RELEASE_ORDER -> detail.relatedTitles.sortedByDescending { it.year ?: 0 }
            FranchiseSortOrder.CHRONOLOGICAL -> detail.relatedTitles.sortedBy { it.year ?: Int.MAX_VALUE }
        }
    }
    val playPrimary = {
        if (primaryEpisode != null) {
            onPlay(detail.id, primaryEpisode.id, playbackTitle(detail, primaryEpisode))
        } else {
            onPlay(detail.id, null, playbackTitle(detail, null))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        item(key = "header") {
            HavenTrailerPreview(
                playbackPreferences = playbackPreferences,
                detail = detail,
                onWatchNow = playPrimary,
                watchLabel = primaryPlayLabel,
                isFavorite = isFavorite, onToggleFavorite = onToggleFavorite,
                autoPlayPreview = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (resumePositionMs >= 5_000L) item(key = "resume_notice") {
            Text(text = if (primaryEpisode != null)
                "Te quedaste en T${primaryEpisode.season} E${primaryEpisode.number} · ${formatHavenDuration(resumePositionMs)}"
                else "Te quedaste en ${formatHavenDuration(resumePositionMs)}",
                style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary,
                modifier = Modifier.padding(horizontal = spacing.gutter))
        }

        if (detail.seasons.isEmpty()) item(key = "watched") {
            HavenButton(text = if (isMovieWatched) "Visto" else "Marcar como visto",
                onClick = onToggleMovieWatched, variant = HavenButtonVariant.Ghost,
                modifier = Modifier.padding(horizontal = spacing.gutter))
        }

        if (detail.directors.isNotEmpty()) {
            item(key = "directors") {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.gutter),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = "Dirección",
                        style = MaterialTheme.typography.labelLarge,
                        color = HavenColors.TextPrimary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        items(detail.directors, key = { "dir-$it" }) { director ->
                            HavenButton(
                                text = director,
                                onClick = { onOpenPerson(director) },
                                variant = HavenButtonVariant.Secondary,
                            )
                        }
                    }
                }
            }
        }

        if (detail.cast.isNotEmpty()) {
            item(key = "cast") {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.gutter),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = "Reparto principal (toca para ver filmografía)",
                        style = MaterialTheme.typography.labelLarge,
                        color = HavenColors.TextPrimary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        items(detail.cast, key = { "cast-$it" }) { actor ->
                            HavenButton(
                                text = actor,
                                onClick = { onOpenPerson(actor) },
                                variant = HavenButtonVariant.Secondary,
                            )
                        }
                    }
                }
            }
        }


        if (detail.seasons.isNotEmpty()) {
            item(key = "seasons") {
                HavenSeasonSelector(
                    seasons = detail.seasons.map { it.number to "${it.name} (${it.episodes.size} episodios)" },
                    selectedSeason = selectedSeason,
                    onSelectSeason = onSelectSeason,
                    modifier = Modifier.padding(horizontal = spacing.gutter),
                )
            }
        }

        if (season != null) {
            val watchedCount = season.episodes.count { it.id in completedEpisodes }
            if (season.episodes.isNotEmpty()) item(key = "season-watch-action") {
                HavenButton(if (watchedCount == season.episodes.size) "Marcar temporada sin ver" else "Marcar temporada como vista",
                    onClick = { onToggleSeasonWatched(season.number) }, variant = HavenButtonVariant.Secondary,
                    modifier = Modifier.padding(horizontal = spacing.gutter).fillMaxWidth())
            }
            item(key = "episodes_summary") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Episodios (${season.episodes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = HavenColors.TextPrimary,
                    )
                    Text(
                        text = "$watchedCount/${season.episodes.size} vistos",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (watchedCount > 0) HavenColors.StatusSuccess else HavenColors.TextSecondary,
                    )
                }
            }
            itemsIndexed(season.episodes, key = { idx, ep -> "${ep.id}#$idx" }) { _, episode ->
                val watched = episode.id in completedEpisodes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter),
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
                            Box(
                                modifier = Modifier
                                    .width(96.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, HavenColors.Border.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                HavenPosterImage(
                                    url = episode.thumbnailUrl ?: detail.backdropUrl ?: detail.posterUrl,
                                    contentDescription = episode.title,
                                    modifier = Modifier.fillMaxWidth(),
                                    aspectRatio = 16f / 9f,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(HavenColors.BgPrimary.copy(alpha = 0.78f), CircleShape)
                                        .border(1.dp, HavenColors.AccentPrimary, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(DesignR.drawable.ic_haven_play),
                                        contentDescription = null,
                                        tint = HavenColors.AccentBright,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    WatchedCircleBadge(
                        watched = watched,
                        onClick = { onToggleEpisodeWatched(episode.id) },
                    )
                }
            }
        }

        if (orderedRelated.isNotEmpty()) {
            item(key = "franchise_controls") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = "Saga y Universo",
                        style = MaterialTheme.typography.titleMedium,
                        color = HavenColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    FranchiseSortOrder.entries.forEach { order ->
                        HavenButton(
                            text = order.label,
                            onClick = { onSelectFranchiseOrder(order) },
                            variant = if (franchiseOrder == order) {
                                HavenButtonVariant.Primary
                            } else {
                                HavenButtonVariant.Ghost
                            },
                        )
                    }
                }
            }
            item(key = "franchise_row") {
                HavenContentRow(
                    title = null,
                    items = orderedRelated,
                    itemKey = { "rel-${it.id}" },
                    onItemClick = { onOpenMedia(it.id) },
                ) { rel ->
                    HavenPosterContent(
                        title = rel.title,
                        posterUrl = rel.posterUrl,
                        modifier = Modifier.width(120.dp),
                        subtitle = rel.year?.toString() ?: rel.relationLabel,
                        badge = rel.relationLabel,
                    )
                }
            }
        }

        if (recommendations.isNotEmpty()) {
            item(key = "detail_recommendations") {
                HavenContentRow(
                    title = if (detail.id.startsWith("explore:")) "Similares y del mismo género" else "También te puede gustar",
                    items = recommendations,
                    itemKey = { "det-rec-${it.id}" },
                    onItemClick = { onOpenMedia(it.id) },
                ) { item ->
                    HavenPosterContent(
                        title = item.title,
                        posterUrl = item.posterUrl,
                        modifier = Modifier.width(120.dp),
                        subtitle = item.year?.toString() ?: item.overview,
                        rating = item.rating,
                    )
                }
            }
        }
    }
}

/** Check circular llamativo para marcar episodios/películas como vistos. */
@Composable
private fun WatchedCircleBadge(
    watched: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (watched) HavenColors.StatusSuccess else HavenColors.Border
    val bgColor = if (watched) HavenColors.StatusSuccess.copy(alpha = 0.22f) else HavenColors.SurfaceBase
    val textColor = if (watched) HavenColors.StatusSuccess else HavenColors.TextSecondary

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .border(width = 2.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "✓",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = textColor,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonFilmographySheet(
    filmography: PersonFilmographyUi,
    onDismiss: () -> Unit,
    onOpenMedia: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val spacing = HavenTheme.spacing

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HavenColors.SurfaceBase,
        contentColor = HavenColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = "Filmografía · ${filmography.personName}",
                style = MaterialTheme.typography.titleLarge,
                color = HavenColors.TextPrimary,
                modifier = Modifier.padding(horizontal = spacing.gutter),
            )
            when {
                filmography.isLoading -> HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Loading("Buscando títulos de ${filmography.personName}"),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.xl),
                )
                filmography.error != null -> HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Empty(
                        title = "Sin resultados",
                        message = filmography.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.xl),
                )
                filmography.items.isEmpty() -> HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Empty(
                        title = "Sin otros títulos",
                        message = "No se encontraron más títulos en el catálogo para ${filmography.personName}.",
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.xl),
                )
                else -> HavenContentGrid(
                    items = filmography.items,
                    onItemClick = { onOpenMedia(it.id) },
                    modifier = Modifier.fillMaxWidth(),
                    minCellWidth = 112.dp,
                    itemKey = { "film-${it.id}" },
                ) { item ->
                    HavenPosterContent(
                        title = item.title,
                        posterUrl = item.posterUrl,
                        subtitle = item.year?.toString(),
                        rating = item.rating,
                    )
                }
            }
        }
    }
}
