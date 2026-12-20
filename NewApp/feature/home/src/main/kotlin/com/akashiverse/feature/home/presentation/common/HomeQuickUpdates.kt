package com.akashiverse.feature.home.presentation.common

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.HavenFocusableCard

private val HomeBentoTile.shortTitle: String
    get() = when (section) {
        HomeSectionKey.NEW_SERIES_EPISODES -> "Capítulos de series"
        HomeSectionKey.NEW_ANIME_EPISODES -> "Capítulos de anime"
        else -> title
    }

@Composable
internal fun compactUpdateHeight(tiles: List<HomeBentoTile>, width: Dp): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val constraints = Constraints(maxWidth = with(density) { (width - 32.dp).roundToPx().coerceAtLeast(1) })
    val height = tiles.maxOf { tile ->
        measurer.measure(AnnotatedString(tile.shortTitle), MaterialTheme.typography.titleMedium,
            constraints = constraints, maxLines = 2).size.height +
            measurer.measure(AnnotatedString(tile.count?.let { "$it disponibles" } ?: "Explorar"),
                MaterialTheme.typography.bodyMedium, constraints = constraints).size.height
    }
    return maxOf(88.dp, with(density) { height.toDp() } + 40.dp)
}

@Composable
internal fun HomeUpdateShortcut(tile: HomeBentoTile, onClick: () -> Unit, modifier: Modifier = Modifier) {
    HavenFocusableCard(onClick = onClick, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tile.shortTitle, style = MaterialTheme.typography.titleMedium,
                color = HavenColors.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(tile.count?.let { "$it disponibles" } ?: "Explorar",
                style = MaterialTheme.typography.bodyMedium, color = HavenColors.AccentBright,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun HomeQuickUpdates(state: HomeUiState, onSeeMore: (HomeSectionKey) -> Unit) {
    val tiles = remember(state.sections) { homeBentoTiles(state) }
    val spacing = HavenTheme.spacing
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter)) {
        val width = maxWidth
        if (width / LocalDensity.current.fontScale < 300.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                tiles.forEach { HomeUpdateShortcut(it, { onSeeMore(it.section) }, Modifier.fillMaxWidth()) }
            }
        } else {
            val height = compactUpdateHeight(tiles, (width - spacing.sm) / 2)
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                tiles.forEach { HomeUpdateShortcut(it, { onSeeMore(it.section) }, Modifier.weight(1f).height(height)) }
            }
        }
    }
}
