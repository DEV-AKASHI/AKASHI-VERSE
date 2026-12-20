package com.akashiverse.feature.search.presentation.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.ui.component.*

/** One scrolling surface, real catalog artwork, no placeholder illustration. */
@Composable
internal fun SearchExploreContent(
    items: List<MediaItem>, recentQueries: List<String>, onOpen: (String) -> Unit,
    onQuery: (String) -> Unit, onClearRecent: () -> Unit, onFilters: () -> Unit,
    only4k: Boolean = false, onToggle4k: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = ((maxWidth - spacing.gutter * 2) / (108.dp * fontScale.coerceAtLeast(1f)))
            .toInt().coerceIn(2, if (spacing.gutter >= 40.dp) 6 else 3)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
            item("heading") {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text("Explora tu catálogo", style = MaterialTheme.typography.titleLarge,
                        color = HavenColors.TextPrimary, modifier = Modifier.weight(1f))
                    HavenFilterChip("4K UHD", only4k, onToggle4k)
                    HavenButton("Filtros", onClick = onFilters, variant = HavenButtonVariant.Ghost)
                }
            }
            if (recentQueries.isNotEmpty()) item("recent") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Búsquedas recientes", style = MaterialTheme.typography.titleMedium,
                            color = HavenColors.TextPrimary, modifier = Modifier.weight(1f))
                        HavenButton("Limpiar", onClick = onClearRecent, variant = HavenButtonVariant.Ghost)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        items(recentQueries.distinct(), key = { it }) { query ->
                            HavenFilterChip(query, false, { onQuery(query) })
                        }
                    }
                }
            }
            items(items.distinctBy { it.id }.take(18).chunked(columns), key = { row -> row.joinToString { it.id } }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { item ->
                        HavenFocusableCard(onClick = { onOpen(item.id) }, modifier = Modifier.weight(1f)) {
                            HavenPosterContent(title = item.title, posterUrl = item.posterUrl,
                                subtitle = item.year?.toString(), rating = item.rating)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            item("browse-types") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(if (items.isEmpty()) "Escribe un título para buscar en las fuentes disponibles." else "O descubre algo diferente",
                        style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        items(listOf("Anime", "Acción", "Comedia", "Ciencia ficción", "Drama")) { genre ->
                            HavenFilterChip(genre, false, { onQuery(genre) })
                        }
                    }
                }
            }
        }
    }
}
