package com.akashiverse.feature.home.presentation.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenContentGrid
import com.akashiverse.core.ui.component.HavenFilterChip
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.core.ui.component.HavenTopBar
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.feature.home.presentation.common.HomeSectionKey
import com.akashiverse.feature.home.presentation.common.HomeViewModel
import com.akashiverse.feature.home.presentation.common.episodeReleaseLabel
import com.akashiverse.feature.home.presentation.common.isEpisodeSection
import com.akashiverse.feature.home.presentation.common.openFromHomeSection
import com.akashiverse.feature.home.presentation.common.recentReleases

private enum class UhdCategoryFilter(val label: String) {
    ALL("Todo"),
    MOVIES("Películas"),
    DOCUMENTARIES("Documentales"),
    ANIMATION("Animación"),
}

private fun MediaItem.matchesUhdCategory(filter: UhdCategoryFilter): Boolean {
    if (filter == UhdCategoryFilter.ALL) return true
    val text = (overview.orEmpty() + " " + title).lowercase()
    val isDoc = listOf("documental", "espacio", "ciencia", "nasa", "apollo", "tierra", "earth", "luna", "moon", "expedition")
        .any { text.contains(it) }
    val isAnim = listOf("animaci", "corto", "magoo", "popeye", "sintel", "big buck", "spring", "charge", "coffee run", "wing it")
        .any { text.contains(it) }
    return when (filter) {
        UhdCategoryFilter.ALL -> true
        UhdCategoryFilter.DOCUMENTARIES -> isDoc
        UhdCategoryFilter.ANIMATION -> isAnim
        UhdCategoryFilter.MOVIES -> !isDoc && !isAnim
    }
}

/**
 * Pantalla dedicada para "Ver más ›" de cualquier sección del Inicio (Top 10, Lo más visto,
 * Recomendados, Estrenos, 4K UHD, etc.), sin redirigir al Buscador.
 */
@Composable
fun HomeSectionScreen(
    sectionKeyName: String,
    onBack: () -> Unit,
    onOpenMedia: (String) -> Unit,
    onPlayEpisode: (mediaId: String, episodeId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val spacing = HavenTheme.spacing
    val sectionKey = remember(sectionKeyName) {
        runCatching { HomeSectionKey.valueOf(sectionKeyName) }.getOrDefault(HomeSectionKey.TOP_10)
    }
    var uhdFilterName by rememberSaveable(sectionKey.name) { mutableStateOf(UhdCategoryFilter.ALL.name) }
    val uhdFilter = remember(uhdFilterName) {
        runCatching { UhdCategoryFilter.valueOf(uhdFilterName) }.getOrDefault(UhdCategoryFilter.ALL)
    }

    val rawItems = remember(state, sectionKey) {
        when (sectionKey) {
            HomeSectionKey.NEW_EPISODES,
            HomeSectionKey.NEW_SERIES_EPISODES,
            HomeSectionKey.NEW_ANIME_EPISODES -> state.episodesFor(sectionKey)
            HomeSectionKey.TOP_10 -> state.topTenItems.map { it.second }
            HomeSectionKey.TOP_OF_MOMENT -> state.topOfMomentItems
            HomeSectionKey.MOST_VIEWED -> state.mostViewedItems
            HomeSectionKey.RECOMMENDED -> state.recommendedItems
            HomeSectionKey.RECENT_MOVIES -> {
                val allMovies = state.catalogSections.flatMap { it.items }
                    .filter { it.type == MediaType.MOVIE }
                    .distinctBy { it.id }
                if (showBackButton) allMovies.recentReleases() else (allMovies.recentReleases() + allMovies).distinctBy { it.id }
            }
            HomeSectionKey.NEW_SERIES -> state.catalogSections.flatMap { it.items }
                .filter { it.type == MediaType.SERIES }
                .distinctBy { it.id }
            HomeSectionKey.NEW_ANIME -> state.catalogSections.flatMap { it.items }
                .filter { it.type == MediaType.ANIME }
                .distinctBy { it.id }
            HomeSectionKey.UHD_4K -> state.uhd4kItems
        }
    }

    val items = remember(rawItems, sectionKey, uhdFilter) {
        if (sectionKey == HomeSectionKey.UHD_4K) {
            rawItems.filter { it.matchesUhdCategory(uhdFilter) }
        } else {
            rawItems
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (showBackButton) {
            HavenTopBar(
                title = sectionKey.title,
                subtitle = if (items.isNotEmpty()) "${items.size} ${if (sectionKey.isEpisodeSection) "capítulos" else "títulos"}" else null,
                onBack = onBack,
            )
        } else if (sectionKey == HomeSectionKey.UHD_4K) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                    .havenGlass(
                        shape = HavenGlassTokens.PanelShape,
                        tint = HavenColors.SurfaceBase,
                        selected = rawItems.isNotEmpty(),
                        style = HavenGlassStyle.Panel,
                    )
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "4K UHD",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = HavenColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (rawItems.isNotEmpty()) {
                            "${items.size} de ${rawItems.size} títulos verificados en 2160p"
                        } else {
                            "Catálogo verificado en resolución 2160p"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HavenButton(
                    text = "Actualizar",
                    onClick = viewModel::refresh,
                    variant = HavenButtonVariant.Ghost,
                )
            }
        } else {
            val rootTitle = when (sectionKey) {
                HomeSectionKey.RECENT_MOVIES -> "Películas"
                HomeSectionKey.NEW_SERIES -> "Series"
                HomeSectionKey.NEW_ANIME -> "Anime"
                else -> sectionKey.title
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = rootTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = HavenColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (items.isNotEmpty()) {
                        Text(
                            text = "${items.size} títulos disponibles",
                            style = MaterialTheme.typography.bodySmall,
                            color = HavenColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                HavenButton(
                    text = "Actualizar",
                    onClick = viewModel::refresh,
                    variant = HavenButtonVariant.Ghost,
                )
            }
        }

        if (sectionKey == HomeSectionKey.UHD_4K && rawItems.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                items(UhdCategoryFilter.entries, key = { it.name }) { category ->
                    val count = rawItems.count { it.matchesUhdCategory(category) }
                    if (category == UhdCategoryFilter.ALL || count > 0) {
                        HavenFilterChip(
                            text = if (category == UhdCategoryFilter.ALL) category.label else "${category.label} ($count)",
                            selected = uhdFilter == category,
                            onClick = { uhdFilterName = category.name },
                        )
                    }
                }
            }
        }

        when {
            state.isLoading && items.isEmpty() -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Loading("Cargando ${sectionKey.title}"),
                modifier = Modifier.weight(1f),
            )
            items.isEmpty() -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Empty(
                    title = when {
                        sectionKey == HomeSectionKey.UHD_4K && uhdFilter != UhdCategoryFilter.ALL ->
                            "Sin títulos 4K en ${uhdFilter.label}"
                        sectionKey == HomeSectionKey.UHD_4K -> "Sin títulos 4K verificados por ahora"
                        sectionKey.isEpisodeSection -> "Sin capítulos disponibles"
                        else -> "Sin títulos disponibles"
                    },
                    message = if (sectionKey == HomeSectionKey.UHD_4K) {
                        "Aquí aparecen títulos verificados en 4K (2160p). Conecta tu cuenta opcional de Real-Debrid en Ajustes → Fuentes para sumar estrenos 4K HDR."
                    } else {
                        "No hay elementos en esta sección por el momento."
                    },
                    actionLabel = if (sectionKey == HomeSectionKey.UHD_4K && uhdFilter != UhdCategoryFilter.ALL) {
                        "Ver todos"
                    } else if (sectionKey == HomeSectionKey.UHD_4K) {
                        "Actualizar"
                    } else {
                        "Reintentar"
                    },
                ),
                modifier = Modifier.weight(1f),
                onAction = {
                    if (sectionKey == HomeSectionKey.UHD_4K && uhdFilter != UhdCategoryFilter.ALL) {
                        uhdFilterName = UhdCategoryFilter.ALL.name
                    } else {
                        viewModel.refresh()
                    }
                },
            )
            else -> HavenContentGrid(
                items = items,
                onItemClick = { it.openFromHomeSection(sectionKey, onOpenMedia, onPlayEpisode) },
                modifier = Modifier.weight(1f),
                minCellWidth = 112.dp,
                itemKey = { "${sectionKey.name}-${it.id}" },
            ) { item ->
                val rank = if (sectionKey == HomeSectionKey.TOP_10) {
                    state.topTenItems.indexOfFirst { it.second.id == item.id }.takeIf { it >= 0 }?.plus(1)
                } else {
                    null
                }
                HavenPosterContent(
                    title = item.title,
                    posterUrl = item.posterUrl,
                    subtitle = if (sectionKey.isEpisodeSection) item.episodeReleaseLabel else item.year?.toString(),
                    badge = when {
                        sectionKey == HomeSectionKey.UHD_4K -> "4K UHD"
                        rank != null -> "#$rank"
                        !sectionKey.isEpisodeSection -> item.year?.toString()
                        else -> null
                    },
                    rating = item.rating,
                )
            }
        }
    }
}
