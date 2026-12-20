package com.akashiverse.feature.home.presentation.mobile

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenContentGrid
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.feature.home.presentation.common.CategoryCatalogViewModel

/**
 * Pantalla dedicada para los apartados Películas, Series y Animes en móvil.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryCatalogScreen(
    mediaType: MediaType,
    emptyMessage: String,
    onOpenMedia: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenLiveCategory: (() -> Unit)? = null,
    viewModel: CategoryCatalogViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val spacing = HavenTheme.spacing

    LaunchedEffect(mediaType) {
        viewModel.loadType(mediaType)
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = modifier.fillMaxSize(),
    ) {
        when {
            state.isLoading && state.items.isEmpty() -> {
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Loading("Cargando catálogo"),
                    modifier = Modifier.fillMaxSize(),
                )
            }

            state.error != null && state.items.isEmpty() -> {
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Error(state.error.orEmpty(), "Reintentar"),
                    modifier = Modifier.fillMaxSize(),
                    onRetry = viewModel::refresh,
                )
            }

            state.items.isEmpty() -> {
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Empty(
                        title = "Sin títulos disponibles",
                        message = emptyMessage,
                        actionLabel = "Reintentar",
                    ),
                    modifier = Modifier.fillMaxSize(),
                    onAction = viewModel::refresh,
                )
            }

            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (mediaType == MediaType.ANIME && onOpenLiveCategory != null) {
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                                .clip(shape)
                                .background(HavenColors.SurfaceAlt, shape)
                                .border(1.dp, HavenColors.AccentPrimary.copy(alpha = 0.65f), shape)
                                .clickable(onClick = onOpenLiveCategory)
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Canales de Anime en vivo (24/7)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = HavenColors.TextPrimary,
                                )
                                Text(
                                    text = "Pluto TV Anime, Crunchyroll Channel, RetroCrush y más",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HavenColors.TextSecondary,
                                )
                            }
                            Text(
                                text = "EN VIVO",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = HavenColors.BgPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(HavenColors.StatusSuccess)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    HavenContentGrid(
                        items = state.items,
                        onItemClick = { onOpenMedia(it.id) },
                        modifier = Modifier.weight(1f),
                        minCellWidth = 116.dp,
                        itemKey = { it.id },
                    ) { item ->
                        HavenPosterContent(
                            title = item.title,
                            posterUrl = item.posterUrl,
                            subtitle = item.year?.toString(),
                            rating = item.rating,
                        )
                    }
                    if (state.canLoadMore) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            HavenButton(
                                text = if (state.isLoadingMore) "Cargando..." else "Cargar más",
                                onClick = viewModel::loadMore,
                                variant = HavenButtonVariant.Secondary,
                                enabled = !state.isLoadingMore,
                            )
                        }
                    }
                }
            }
        }
    }
}
