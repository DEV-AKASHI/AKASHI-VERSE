package com.akashiverse.feature.search.presentation.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.akashiverse.core.ui.component.HavenFilterChip
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.core.ui.component.HavenTvKeyboard
import com.akashiverse.feature.search.presentation.common.SearchUiState
import com.akashiverse.feature.search.presentation.common.SearchViewModel

private val TV_TYPE_FILTERS: List<Pair<MediaType?, String>> = listOf(
    null to "Todos",
    MediaType.MOVIE to "Películas",
    MediaType.SERIES to "Series",
    MediaType.ANIME to "Anime",
)

/**
 * Búsqueda en Android TV estilo Netflix:
 * - Izquierda: teclado compacto 6×6 integrado (`HavenTvKeyboard`) + filtros rápidos (incluye 4K UHD).
 * - Derecha: resultados en vivo por cada letra o catálogo para descubrir.
 * Nunca abre el teclado del sistema (Gboard TV).
 */
@Composable
fun SearchScreen(
    onOpenMedia: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recentQueries by viewModel.recentQueries.collectAsStateWithLifecycle()
    val discoveryItems by viewModel.discoveryItems.collectAsStateWithLifecycle()
    val activeTypeFilter by viewModel.activeTypeFilter.collectAsStateWithLifecycle()
    val activeOnly4k by viewModel.activeOnly4k.collectAsStateWithLifecycle()
    val spacing = HavenTheme.spacing

    LaunchedEffect(Unit) {
        if (query.isNotBlank()) viewModel.onQueryChange(query)
    }

    val selectedType = (state as? SearchUiState.Success)?.selectedType ?: activeTypeFilter
    val selectedOnly4k = (state as? SearchUiState.Success)?.only4k ?: activeOnly4k

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = spacing.gutter, vertical = spacing.md),
        horizontalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        // Columna izquierda: teclado compacto integrado estilo Netflix + filtros rápidos
        Column(
            modifier = Modifier
                .width(332.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = "Buscar",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = HavenColors.TextPrimary,
            )

            HavenTvKeyboard(
                value = query,
                onValueChange = { text ->
                    query = text
                    if (text.isEmpty()) {
                        viewModel.clearQuery()
                    } else {
                        viewModel.onQueryChange(text)
                    }
                },
                placeholder = "Películas, series o anime…",
                requestInitialFocus = true,
                onSubmit = {
                    if (query.isNotBlank()) viewModel.recordQuery(query)
                },
                modifier = Modifier.fillMaxWidth(),
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                item(key = "filter-4k") {
                    HavenFilterChip(
                        text = "4K UHD",
                        selected = selectedOnly4k,
                        onClick = viewModel::toggleOnly4k,
                    )
                }
                items(TV_TYPE_FILTERS, key = { it.second }) { (type, label) ->
                    HavenFilterChip(
                        text = label,
                        selected = !selectedOnly4k && selectedType == type,
                        onClick = { viewModel.selectType(type) },
                    )
                }
            }

            if (recentQueries.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Recientes",
                            style = MaterialTheme.typography.labelLarge,
                            color = HavenColors.TextSecondary,
                        )
                        HavenButton(
                            text = "Limpiar",
                            onClick = viewModel::clearRecentQueries,
                            variant = HavenButtonVariant.Ghost,
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(recentQueries.distinct().take(6), key = { "recent-$it" }) { recent ->
                            HavenFilterChip(
                                text = recent,
                                selected = false,
                                onClick = {
                                    query = recent
                                    viewModel.onQueryChange(recent)
                                },
                            )
                        }
                    }
                }
            }
        }

        // Columna derecha: resultados en vivo o exploración visual del catálogo
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            when (val current = state) {
                SearchUiState.Idle -> {
                    Text(
                        text = "Explora tu catálogo",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = HavenColors.TextPrimary,
                    )
                    if (discoveryItems.isEmpty()) {
                        HavenLoadingErrorEmpty(
                            state = HavenPlaceholderState.Empty(
                                title = "Empieza a escribir",
                                message = "Usa el teclado compacto de la izquierda o elige 4K UHD para filtrar.",
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        HavenContentGrid(
                            items = discoveryItems.distinctBy { it.id }.take(24),
                            onItemClick = { onOpenMedia(it.id) },
                            modifier = Modifier.weight(1f),
                            minCellWidth = 148.dp,
                            itemKey = { "disc-${it.id}" },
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

                SearchUiState.Loading -> HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Loading("Buscando «$query»…"),
                    modifier = Modifier.weight(1f),
                )

                SearchUiState.Empty -> HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Empty(
                        title = "Sin resultados",
                        message = if (selectedOnly4k) {
                            "No encontramos títulos 4K UHD para esa búsqueda. Prueba otra palabra o desactiva 4K."
                        } else {
                            "Prueba con otro título o limpia los filtros activos."
                        },
                        actionLabel = if (selectedOnly4k || selectedType != null) "Quitar filtros" else null,
                    ),
                    modifier = Modifier.weight(1f),
                    onAction = viewModel::clearFilters,
                )

                is SearchUiState.Error -> HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Error(current.message, "Reintentar"),
                    modifier = Modifier.weight(1f),
                    onRetry = viewModel::retry,
                )

                is SearchUiState.Success -> {
                    Text(
                        text = if (current.isUpdating) {
                            "${current.items.size} coincidencias · Buscando más…"
                        } else if (current.only4k) {
                            "${current.items.size} títulos en 4K UHD"
                        } else {
                            "${current.items.size} resultados"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (current.isUpdating) HavenColors.AccentBright else HavenColors.TextSecondary,
                    )
                    if (current.items.isEmpty()) {
                        HavenLoadingErrorEmpty(
                            state = HavenPlaceholderState.Empty(
                                title = "Sin coincidencias",
                                message = "Ningún resultado cumple el filtro actual.",
                                actionLabel = "Quitar filtros",
                            ),
                            modifier = Modifier.weight(1f),
                            onAction = viewModel::clearFilters,
                        )
                    } else {
                        HavenContentGrid(
                            items = current.items,
                            onItemClick = { onOpenMedia(it.id) },
                            modifier = Modifier.weight(1f),
                            minCellWidth = 148.dp,
                            itemKey = { it.id },
                        ) { item ->
                            HavenPosterContent(
                                title = item.title,
                                posterUrl = item.posterUrl,
                                subtitle = item.year?.toString(),
                                badge = if (current.only4k) "4K UHD" else item.year?.toString(),
                                rating = item.rating,
                            )
                        }
                        if (current.canLoadMore) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = spacing.xs),
                                contentAlignment = Alignment.Center,
                            ) {
                                HavenButton(
                                    text = if (current.isLoadingMore) "Cargando…" else "Cargar más",
                                    onClick = viewModel::loadMore,
                                    enabled = !current.isLoadingMore,
                                    variant = HavenButtonVariant.Secondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
