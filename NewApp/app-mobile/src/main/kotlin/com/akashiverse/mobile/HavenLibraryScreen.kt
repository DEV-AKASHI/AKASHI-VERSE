package com.akashiverse.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.ui.component.HavenListRow
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.feature.favorites.presentation.mobile.FavoritesScreen
import com.akashiverse.feature.history.presentation.mobile.HistoryScreen

private val LIBRARY_TABS = listOf("Mi lista", "Historial", "Estadísticas")

/**
 * «Mi lista» en móvil: agrupa Colecciones/Favoritos, Historial y Estadísticas reales.
 */
@Composable
fun HavenLibraryScreen(
    onOpenFavorite: (Favorite) -> Unit,
    onPlayProgress: (WatchProgress) -> Unit,
    modifier: Modifier = Modifier,
    statsViewModel: LibraryStatsViewModel = hiltViewModel(),
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val spacing = HavenTheme.spacing
    val statsState by statsViewModel.state.collectAsStateWithLifecycle()
    val capsuleShape = RoundedCornerShape(100.dp)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                .background(HavenColors.SurfaceBase, capsuleShape)
                .border(1.dp, HavenColors.Border.copy(alpha = 0.45f), capsuleShape)
                .padding(spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LIBRARY_TABS.forEachIndexed { index, label ->
                MobileLibraryTabPill(
                    label = label,
                    isSelected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when (selectedTab) {
            0 -> FavoritesScreen(
                onOpen = onOpenFavorite,
                modifier = Modifier.weight(1f),
            )
            1 -> HistoryScreen(
                onPlay = onPlayProgress,
                modifier = Modifier.weight(1f),
            )
            else -> LibraryStatsPanel(
                state = statsState,
                onPlayProgress = onPlayProgress,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MobileLibraryTabPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val focusTokens = HavenTheme.focus
    val pillShape = RoundedCornerShape(100.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale = 1f

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(pillShape)
            .background(
                color = if (isSelected) HavenColors.AccentPrimary else Color.Transparent,
                shape = pillShape,
            )
            .border(
                width = if (focused) focusTokens.borderWidth else 0.dp,
                color = if (focused) HavenColors.AccentBright else Color.Transparent,
                shape = pillShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                role = Role.Tab
                selected = isSelected
            }
            .padding(horizontal = spacing.sm, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (isSelected) HavenColors.BgPrimary else HavenColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LibraryStatsPanel(
    state: LibraryStatsUiState,
    onPlayProgress: (WatchProgress) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val hours = state.totalMinutesWatched / 60
    val mins = state.totalMinutesWatched % 60
    val timeText = if (hours > 0) "${hours}h ${mins}m" else "${mins} min"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = spacing.gutter,
            end = spacing.gutter,
            top = spacing.sm,
            bottom = spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        item(key = "stats_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    MobileStatCard(
                        label = "Películas vistas",
                        value = "${state.moviesWatchedCount}",
                        modifier = Modifier.weight(1f),
                    )
                    MobileStatCard(
                        label = "En seguimiento",
                        value = "${state.episodesInProgressCount}",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    MobileStatCard(
                        label = "Tiempo reproducido",
                        value = timeText,
                        modifier = Modifier.weight(1f),
                    )
                    MobileStatCard(
                        label = "Mi lista",
                        value = "${state.favoritesCount}",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "stats_activity") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(HavenColors.SurfaceBase)
                    .border(1.dp, HavenColors.Border.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
                    .padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = "Actividad reciente",
                    style = MaterialTheme.typography.titleMedium,
                    color = HavenColors.TextPrimary,
                )
                Text(
                    text = "Últimos 7 días: ${state.recent7DaysCount} · Últimos 30 días: ${state.recent30DaysCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.TextSecondary,
                )
                if (state.topGenres.isNotEmpty()) {
                    Text(
                        text = "Categorías: " + state.topGenres.joinToString(" · ") { "${it.first} (${it.second})" },
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextPrimary,
                    )
                }
            }
        }

        if (state.following.isNotEmpty()) {
            item(key = "following_header") {
                Text(
                    text = "Series y Anime en seguimiento",
                    style = MaterialTheme.typography.titleMedium,
                    color = HavenColors.TextPrimary,
                )
            }
            items(state.following, key = { "fol-${it.mediaId}" }) { item ->
                HavenListRow(
                    title = item.title,
                    subtitle = item.episodeLabel,
                    onClick = { onPlayProgress(item.progress) },
                    leading = {
                        HavenPosterImage(
                            url = item.posterUrl,
                            contentDescription = item.title,
                            modifier = Modifier.width(48.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun MobileStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(HavenColors.SurfaceBase)
            .border(1.dp, HavenColors.Border.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = HavenColors.AccentBright,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = HavenColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
