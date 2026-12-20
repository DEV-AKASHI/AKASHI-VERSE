package com.akashiverse.tv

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.akashiverse.feature.favorites.presentation.tv.FavoritesScreen
import com.akashiverse.feature.history.presentation.tv.HistoryScreen

private enum class TvLibraryTab(val label: String) {
    FAVORITES("Mi lista"),
    HISTORY("Historial"),
    STATS("Estadísticas"),
}

/**
 * «Mi lista» en Android TV: agrupa colecciones personales, historial y estadísticas reales.
 */
@Composable
fun HavenLibraryScreen(
    onOpenFavorite: (Favorite) -> Unit,
    onPlayProgress: (WatchProgress) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by rememberSaveable { mutableStateOf(TvLibraryTab.FAVORITES) }
    val spacing = HavenTheme.spacing
    val capsuleShape = RoundedCornerShape(100.dp)

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter, vertical = spacing.md),
        ) {
            Row(
                modifier = Modifier
                    .background(HavenColors.SurfaceBase, capsuleShape)
                    .border(1.dp, HavenColors.Border.copy(alpha = 0.45f), capsuleShape)
                    .padding(spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvLibraryTab.entries.forEach { tab ->
                    TvLibraryTabPill(
                        label = tab.label,
                        isSelected = activeTab == tab,
                        onClick = { activeTab = tab },
                    )
                }
            }
        }

        when (activeTab) {
            TvLibraryTab.FAVORITES -> FavoritesScreen(
                onOpen = onOpenFavorite,
                modifier = Modifier.weight(1f),
            )
            TvLibraryTab.HISTORY -> HistoryScreen(
                onPlay = onPlayProgress,
                modifier = Modifier.weight(1f),
            )
            TvLibraryTab.STATS -> TvLibraryStatsPanel(
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TvLibraryTabPill(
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
            .padding(horizontal = spacing.lg, vertical = 10.dp),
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
private fun TvLibraryStatsPanel(
    modifier: Modifier = Modifier,
    viewModel: TvLibraryStatsViewModel = hiltViewModel(),
) {
    val stats by viewModel.state.collectAsStateWithLifecycle()
    val spacing = HavenTheme.spacing

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        item(key = "tv-stats-summary") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                TvStatCard("Películas vistas", "${stats.moviesWatchedCount}", Modifier.weight(1f))
                TvStatCard("Episodios", "${stats.episodesInProgressCount}", Modifier.weight(1f))
                TvStatCard("Minutos reales", "${stats.totalMinutesWatched} min", Modifier.weight(1f))
                TvStatCard("Mi lista", "${stats.favoritesCount}", Modifier.weight(1f))
            }
        }
        item(key = "tv-stats-activity") {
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
                    text = "Últimos 7 días: ${stats.recent7DaysCount} títulos · Últimos 30 días: ${stats.recent30DaysCount} títulos",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.TextSecondary,
                )
            }
        }
        if (stats.topGenres.isNotEmpty()) {
            item(key = "tv-stats-genres-title") {
                Text(
                    text = "Géneros más vistos",
                    style = MaterialTheme.typography.titleMedium,
                    color = HavenColors.TextPrimary,
                )
            }
            items(stats.topGenres, key = { it.first }) { (genre, count) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(HavenColors.SurfaceBase)
                        .border(1.dp, HavenColors.Border.copy(alpha = 0.45f), MaterialTheme.shapes.small)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = genre, style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextPrimary)
                    Text(text = "$count", style = MaterialTheme.typography.labelLarge, color = HavenColors.AccentBright)
                }
            }
        }
    }
}

@Composable
private fun TvStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val spacing = HavenTheme.spacing
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(HavenColors.SurfaceBase)
            .border(1.dp, HavenColors.Border.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(text = value, style = MaterialTheme.typography.headlineSmall, color = HavenColors.AccentBright)
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = HavenColors.TextSecondary)
    }
}
