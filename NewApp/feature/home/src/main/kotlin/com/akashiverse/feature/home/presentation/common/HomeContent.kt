package com.akashiverse.feature.home.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenFilterChip
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenContentRow
import com.akashiverse.core.ui.component.HavenImageDefaults
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.format.havenProgressFraction

private val EPISODE_TAG_REGEX = Regex(":s(\\d+):e(\\d+)")

/**
 * Cuerpo de Inicio, compartido por móvil y TV.
 *
 * La diferencia entre superficies entra por [heroAspectRatio] y por el espaciado del
 * tema (`HavenSpacing.Tv` en televisión). El resto es una sola implementación: bento con
 * un destacado estático, filtros, «Continuar viendo» y filas por sección del catálogo.
 * En móvil, los chips de filtro permiten filtrar por Películas, Series y Animes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeUiState,
    onOpenMedia: (String) -> Unit,
    onContinueWatching: (ContinueWatchingItem) -> Unit,
    onPlayEpisode: (mediaId: String, episodeId: String, title: String) -> Unit,
    onRefresh: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    heroAspectRatio: Float = HavenImageDefaults.BackdropAspectRatio,
    posterWidth: Dp = 124.dp,
    continueWidth: Dp = 200.dp,
    showTypeFilterChips: Boolean = false,
    onUpdateFilter: (HomeFilterState) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onSeeMore: (HomeSectionKey) -> Unit = {},
    onRemoveContinueWatching: ((String) -> Unit)? = null,
    onResolveHeroPreview: (suspend (MediaItem) -> String?)? = null,
) {
    // Static Home also disables motion in the existing shared buttons and row cards.
    HavenTheme(
        spacing = HavenTheme.spacing,
        focus = HavenTheme.focus,
        typography = MaterialTheme.typography,
        reduceMotion = true,
    ) {
        val spacing = HavenTheme.spacing
        val error = state.error
        var showFiltersSheet by remember { mutableStateOf(false) }
        val television = spacing.gutter >= 40.dp
        // Desplazar el Hero junto con las filas en TV da 100% de la pantalla visible y evita que el foco se pierda abajo.
        val pinnedContext = false
        val listState = rememberLazyListState()
        val focusedMediaIdState = rememberSaveable { mutableStateOf<String?>(null) }
        val catalogPosterWidth = if (television) 200.dp else posterWidth
        val focusCatalog = remember(state.sections, state.heroItems, state.continueWatching) {
            val resumable = state.continueWatching.mapNotNull { saved ->
                val type = when (saved.mediaId.substringBefore(':').substringBefore('@').lowercase()) {
                    "movie" -> MediaType.MOVIE
                    "series" -> MediaType.SERIES
                    "anime" -> MediaType.ANIME
                    else -> null
                }
                type?.let { MediaItem(id = saved.mediaId, title = saved.title, type = it, posterUrl = saved.posterUrl) }
            }
            (resumable + state.heroItems + state.sections.flatMap { it.items }).associateBy { it.id }
        }
        val onMediaFocused: (MediaItem) -> Unit = remember(television) {
            { item -> if (television && focusedMediaIdState.value != item.id) focusedMediaIdState.value = item.id }
        }
        val featuredSurface: @Composable () -> Unit = {
            // Leer focusedMediaId solo dentro del Hero evita recomponer todas las filas al navegar con D-Pad.
            val featuredItem = if (television) {
                focusCatalog[focusedMediaIdState.value] ?: state.heroItems.firstOrNull()
            } else {
                state.heroItems.firstOrNull()
            }
            HomeBento(state = state, onSeeMore = onSeeMore, featuredItem = featuredItem) { heroModifier ->
                featuredItem?.let { item ->
                    HeroSlide(
                        item = item,
                        aspectRatio = heroAspectRatio,
                        onOpenDetail = { onOpenMedia(item.releaseMediaId) },
                        // En TV de recursos limitados no levantar un segundo ExoPlayer al mover el foco por Inicio.
                        onResolvePreview = if (television) null else onResolveHeroPreview,
                        indicatorVisible = false,
                        playbackPreferences = state.playbackPreferences,
                        modifier = heroModifier,
                    )
                }
            }
        }


        val filteredSections = if (state.filter.type != null) {
            state.catalogSections.map { section ->
                section.copy(items = section.items.filter { it.type == state.filter.type })
            }.filter { it.items.isNotEmpty() }
        } else {
            state.catalogSections
        }

        val filteredContinueWatching = if (state.filter.isActive) {
            emptyList<ContinueWatchingItem>()
        } else {
            state.continueWatching
        }

        val recentMovies = remember(filteredSections) {
            filteredSections.flatMap { it.items }
                .filter { it.type == MediaType.MOVIE }
                .recentReleases()
                .sortedWith(compareByDescending<MediaItem> { it.year ?: 0 }.thenByDescending { it.rating ?: 0.0 })
                .take(15)
        }
        val recentSeries = remember(filteredSections) {
            filteredSections.flatMap { it.items }
                .filter { it.type == MediaType.SERIES }
                .distinctBy { it.id }
                .sortedWith(compareByDescending<MediaItem> { it.year ?: 0 }.thenByDescending { it.rating ?: 0.0 })
                .take(15)
        }
        val recentAnime = remember(filteredSections) {
            filteredSections.flatMap { it.items }
                .filter { it.type == MediaType.ANIME }
                .distinctBy { it.id }
                .sortedWith(compareByDescending<MediaItem> { it.year ?: 0 }.thenByDescending { it.rating ?: 0.0 })
                .take(15)
        }

        when {
            state.isLoading && state.sections.isEmpty() && state.continueWatching.isEmpty() -> {
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Loading("Cargando catálogo"),
                    modifier = modifier,
                )
            }

            error != null && state.sections.isEmpty() && state.continueWatching.isEmpty() -> {
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Error(error, "Reintentar"),
                    modifier = modifier,
                    onRetry = onRefresh,
                )
            }

            state.isEmpty -> {
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Empty(
                        title = "Nada que mostrar",
                        message = "No pudimos cargar el catálogo en este momento. Comprueba tu conexión e inténtalo de nuevo.",
                        actionLabel = "Reintentar",
                    ),
                    modifier = modifier,
                    onAction = onRefresh,
                )
            }

            else -> {
                Column(modifier.fillMaxSize()) {
                if (pinnedContext) featuredSurface()
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = spacing.xxl),
                    verticalArrangement = Arrangement.spacedBy(spacing.xl),
                ) {
                    if (!pinnedContext) item(key = "hero") { featuredSurface() }
                    if (filteredContinueWatching.isNotEmpty()) {
                        item(key = "continue") {
                            HavenContentRow(title = "Continuar viendo", items = filteredContinueWatching,
                                itemKey = { it.mediaId }, onItemClick = onContinueWatching,
                                onItemFocused = { focusCatalog[it.mediaId]?.let(onMediaFocused) }) { item ->
                                ContinueWatchingCard(item = item, width = continueWidth,
                                    onRemove = onRemoveContinueWatching?.let { remove -> { remove(item.mediaId) } })
                            }
                        }
                    }
                    if (!television && !state.filter.isActive) {
                        item(key = "quick-updates") { HomeQuickUpdates(state, onSeeMore) }
                    }

                    if (error != null) {
                        item(key = "error") {
                            HomeErrorBanner(
                                message = error,
                                onRetry = onRefresh,
                                onDismiss = onDismissError,
                            )
                        }
                    }

                    // Sección dedicada de Filtros + Hubs rápidos estilo Disney+ / Netflix
                    if (showTypeFilterChips) {
                        item(key = "filters_trigger") {
                            FiltersTriggerBar(
                                filter = state.filter,
                                onOpenFilters = { showFiltersSheet = true },
                                onSelectType = { selected ->
                                    val nextType = if (state.filter.type == selected) null else selected
                                    onUpdateFilter(state.filter.copy(type = nextType))
                                },
                                onClearFilters = onClearFilters,
                            )
                        }
                    }

                    if (state.filter.isActive) {
                        item(key = "filtered_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.gutter),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Resultados filtrados",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = HavenColors.TextPrimary,
                                )
                                Text(
                                    text = "${state.filteredItems.size} títulos",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = HavenColors.AccentPrimary,
                                )
                            }
                        }

                        if (state.filteredItems.isEmpty()) {
                            item(key = "filtered_empty") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = spacing.gutter, vertical = spacing.xl),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                                ) {
                                    Text(
                                        text = "No hay títulos que coincidan con los filtros seleccionados.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = HavenColors.TextSecondary,
                                    )
                                    HavenButton(
                                        text = "Limpiar filtros",
                                        onClick = onClearFilters,
                                        variant = HavenButtonVariant.Secondary,
                                    )
                                }
                            }
                        } else {
                            val rows = state.filteredItems.chunked(3)
                            items(rows, key = { row -> row.joinToString("-") { it.id } }) { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = spacing.gutter),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    rowItems.forEach { item ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onOpenMedia(item.id) },
                                        ) {
                                            HomePosterContent(
                                                title = item.title,
                                                posterUrl = if (television) item.backdropUrl ?: item.posterUrl else item.posterUrl,
                                                modifier = Modifier.fillMaxWidth(),
                                                subtitle = item.year?.toString(),
                                                rating = item.rating,
                                            )
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {

                    if (!state.filter.isActive) {
                        state.episodeSections.forEach { section ->
                            val sectionKey = if (section.id.endsWith(":series")) HomeSectionKey.NEW_SERIES_EPISODES else HomeSectionKey.NEW_ANIME_EPISODES
                            if (section.items.isEmpty()) {
                                item(key = "updates:${section.id}") {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutter),
                                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                    ) {
                                        Text(section.title, style = MaterialTheme.typography.titleLarge,
                                            color = HavenColors.TextPrimary)
                                        Text("No se recibieron capítulos recientes para esta sección. Actualiza para volver a consultarlos.",
                                            style = MaterialTheme.typography.bodyMedium, color = HavenColors.TextSecondary)
                                        HavenButton(text = "Actualizar capítulos", onClick = onRefresh,
                                            variant = HavenButtonVariant.Secondary)
                                    }
                                }
                            } else {
                                item(key = "updates:${section.id}") {
                                    HavenContentRow(
                                        title = section.title,
                                        items = section.items,
                                        itemKey = { it.id },
                                        onItemClick = { media -> media.openFromHomeSection(sectionKey, onOpenMedia, onPlayEpisode) },
                                        onSeeAll = { onSeeMore(sectionKey) },
                                        onItemFocused = onMediaFocused,
                                    ) { media ->
                                        HomePosterContent(
                                            title = media.title,
                                            posterUrl = if (television) media.backdropUrl ?: media.posterUrl else media.posterUrl,
                                            modifier = Modifier.width(catalogPosterWidth),
                                            subtitle = media.episodeReleaseLabel,
                                            badge = null,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sección exclusiva 4K UHD (solo se muestra con títulos verificados >= 2160p).
                    if (state.uhd4kItems.isNotEmpty()) {
                        item(key = "home_uhd_4k") {
                            HavenContentRow(
                                title = "4K UHD",
                                items = state.uhd4kItems,
                                itemKey = { "uhd4k-${it.id}" },
                                onItemClick = { media -> onOpenMedia(media.id) },
                                onItemFocused = onMediaFocused,
                            ) { item ->
                                HomePosterContent(
                                    title = item.title,
                                    posterUrl = if (television) item.backdropUrl ?: item.posterUrl else item.posterUrl,
                                    modifier = Modifier.width(catalogPosterWidth),
                                    subtitle = item.year?.toString(),
                                    badge = "4K",
                                    rating = item.rating,
                                )
                            }
                        }
                    }

                    // Carriles de novedades recientes por categoría y recomendaciones.
                    if (recentMovies.isNotEmpty()) {
                        item(key = "recent_movies") {
                            HavenContentRow(
                                title = "Películas recientes",
                                items = recentMovies,
                                itemKey = { "recent-movie-${it.id}" },
                                onItemClick = { media -> onOpenMedia(media.id) },
                                onSeeAll = { onSeeMore(HomeSectionKey.RECENT_MOVIES) },
                                onItemFocused = onMediaFocused,
                            ) { item ->
                                HomePosterContent(
                                    title = item.title,
                                    posterUrl = if (television) item.backdropUrl ?: item.posterUrl else item.posterUrl,
                                    modifier = Modifier.width(catalogPosterWidth),
                                    subtitle = item.year?.toString(),
                                    badge = item.year?.toString(),
                                )
                            }
                        }
                    }

                    if (recentSeries.isNotEmpty()) {
                        item(key = "recent_series") {
                            HavenContentRow(
                                title = "Series del catálogo",
                                items = recentSeries,
                                itemKey = { "recent-series-${it.id}" },
                                onItemClick = { media -> onOpenMedia(media.id) },
                                onSeeAll = { onSeeMore(HomeSectionKey.NEW_SERIES) },
                                onItemFocused = onMediaFocused,
                            ) { item ->
                                HomePosterContent(
                                    title = item.title,
                                    posterUrl = if (television) item.backdropUrl ?: item.posterUrl else item.posterUrl,
                                    modifier = Modifier.width(catalogPosterWidth),
                                    subtitle = item.year?.toString(),
                                    badge = null,
                                )
                            }
                        }
                    }

                    if (recentAnime.isNotEmpty()) {
                        item(key = "recent_anime") {
                            HavenContentRow(
                                title = "Anime del catálogo",
                                items = recentAnime,
                                itemKey = { "recent-anime-${it.id}" },
                                onItemClick = { media -> onOpenMedia(media.id) },
                                onSeeAll = { onSeeMore(HomeSectionKey.NEW_ANIME) },
                                onItemFocused = onMediaFocused,
                            ) { item ->
                                HomePosterContent(
                                    title = item.title,
                                    posterUrl = if (television) item.backdropUrl ?: item.posterUrl else item.posterUrl,
                                    modifier = Modifier.width(catalogPosterWidth),
                                    subtitle = item.year?.toString(),
                                    badge = null,
                                )
                            }
                        }
                    }

                    if (state.topTenItems.isNotEmpty()) {
                        item(key = "home_top_10") {
                            HavenContentRow(
                                title = "Mejor valorados · Top 10",
                                items = state.topTenItems,
                                itemKey = { (_, media) -> "hometop-${media.id}" },
                                onItemClick = { (_, media) -> onOpenMedia(media.id) },
                                onSeeAll = { onSeeMore(HomeSectionKey.TOP_10) },
                                onItemFocused = { (_, media) -> onMediaFocused(media) },
                            ) { (rank, media) ->
                                HomePosterContent(
                                    title = media.title,
                                    posterUrl = if (television) media.backdropUrl ?: media.posterUrl else media.posterUrl,
                                    modifier = Modifier.width(catalogPosterWidth),
                                    subtitle = media.year?.toString(),
                                    badge = "#$rank",
                                    rating = media.rating,
                                )
                            }
                        }
                    }

                    if (state.topOfMomentItems.isNotEmpty()) {
                        item(key = "top_of_moment") {
                            HavenContentRow(
                                title = "Más títulos destacados",
                                items = state.topOfMomentItems,
                                itemKey = { "moment-${it.id}" },
                                onItemClick = { media -> onOpenMedia(media.id) },
                                onSeeAll = { onSeeMore(HomeSectionKey.TOP_OF_MOMENT) },
                                onItemFocused = onMediaFocused,
                            ) { item ->
                                HomePosterContent(
                                    title = item.title,
                                    posterUrl = if (television) item.backdropUrl ?: item.posterUrl else item.posterUrl,
                                    modifier = Modifier.width(catalogPosterWidth),
                                    subtitle = item.year?.toString(),
                                    badge = null,
                                    rating = item.rating,
                                )
                            }
                        }
                    }

                    if (state.mostViewedItems.isNotEmpty()) {
                        item(key = "discover") {
                            HavenContentRow(
                                title = HomeSectionKey.MOST_VIEWED.title,
                                items = state.mostViewedItems,
                                itemKey = { "discover-${it.id}" },
                                onItemClick = { media -> onOpenMedia(media.id) },
                                onSeeAll = { onSeeMore(HomeSectionKey.MOST_VIEWED) },
                                onItemFocused = onMediaFocused,
                            ) { item ->
                                HomePosterContent(
                                    title = item.title,
                                    posterUrl = if (television) item.backdropUrl ?: item.posterUrl else item.posterUrl,
                                    modifier = Modifier.width(catalogPosterWidth),
                                    subtitle = item.year?.toString(),
                                    rating = item.rating,
                                )
                            }
                        }
                    }

                    if (state.recommendedItems.isNotEmpty()) {
                        item(key = "recommended_for_you") {
                            HavenContentRow(
                                title = state.recommendationContextTitle?.let { "Porque viste «$it»" } ?: "Recomendado para ti",
                                items = state.recommendedItems,
                                itemKey = { "rec-${it.id}" },
                                onItemClick = { media -> onOpenMedia(media.id) },
                                onSeeAll = { onSeeMore(HomeSectionKey.RECOMMENDED) },
                                onItemFocused = onMediaFocused,
                            ) { item ->
                                HomePosterContent(
                                    title = item.title,
                                    posterUrl = if (television) item.backdropUrl ?: item.posterUrl else item.posterUrl,
                                    modifier = Modifier.width(catalogPosterWidth),
                                    subtitle = item.year?.toString(),
                                    rating = item.rating,
                                )
                            }
                        }
                    }

                    }
                }

                }
                if (showFiltersSheet) {
                    HomeFiltersSheet(
                        currentFilter = state.filter,
                        availableGenres = state.availableGenres,
                        onDismiss = { showFiltersSheet = false },
                        onApply = { updated ->
                            onUpdateFilter(updated)
                            showFiltersSheet = false
                        },
                        onClear = {
                            onClearFilters()
                            showFiltersSheet = false
                        },
                    )
                }
            }
        }
    }
}

/**
 * Barra dedicada de acceso a la sección especial de Filtros (estilo minimalista HBO Max / Netflix).
 * Muestra el botón pill «Filtros» con contador de activos y los chips activos para limpiar rápido.
 */
@Composable
private fun FiltersTriggerBar(
    filter: HomeFilterState,
    onOpenFilters: () -> Unit,
    onSelectType: (MediaType) -> Unit,
    onClearFilters: () -> Unit,
) {
    val spacing = HavenTheme.spacing
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "open_filters") {
            HavenFilterChip(
                text = if (filter.isActive) "Filtros (${filter.activeCount})" else "Filtros",
                selected = filter.isActive,
                onClick = onOpenFilters,
                leadingIcon = {
                    Icon(painterResource(DesignR.drawable.ic_haven_sliders), contentDescription = null,
                        tint = if (filter.isActive) HavenColors.AccentBright else HavenColors.TextSecondary,
                        modifier = Modifier.size(18.dp))
                },
            )
        }
        items(listOf(MediaType.MOVIE, MediaType.SERIES, MediaType.ANIME), key = { it.name }) { type ->
            HavenFilterChip(text = typeLabel(type), selected = filter.type == type, onClick = { onSelectType(type) })
        }
        filter.genre?.let { genre ->
            item(key = "active_genre") { HavenFilterChip(text = genre, selected = true, onClick = onOpenFilters) }
        }
        if (filter.sortOrder != HomeSortOrder.DEFAULT) {
            item(key = "active_sort") { HavenFilterChip(text = filter.sortOrder.label, selected = true, onClick = onOpenFilters) }
        }
        if (filter.isActive) {
            item(key = "clear_all") { HavenButton(text = "Limpiar", onClick = onClearFilters, variant = HavenButtonVariant.Ghost) }
        }
    }
}

@Composable
private fun ActiveFilterPill(label: String, onClick: () -> Unit) {
    val pillShape = RoundedCornerShape(100.dp)
    Box(
        modifier = Modifier
            .clip(pillShape)
            .background(HavenColors.SurfaceAlt, pillShape)
            .border(1.dp, HavenColors.AccentPrimary.copy(alpha = 0.6f), pillShape)
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = HavenColors.TextPrimary,
        )
    }
}

/** Sección especial de «Filtros» en hoja modal inferior con Tipo, Género y Orden. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HomeFiltersSheet(
    currentFilter: HomeFilterState,
    availableGenres: List<String>,
    onDismiss: () -> Unit,
    onApply: (HomeFilterState) -> Unit,
    onClear: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val spacing = HavenTheme.spacing
    var draft by remember(currentFilter) { mutableStateOf(currentFilter) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HavenColors.SurfaceBase,
        contentColor = HavenColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter)
                .padding(bottom = spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Filtros",
                    style = MaterialTheme.typography.headlineSmall,
                    color = HavenColors.TextPrimary,
                )
                if (draft.isActive) {
                    Text(
                        text = "Restablecer",
                        style = MaterialTheme.typography.labelLarge,
                        color = HavenColors.AccentPrimary,
                        modifier = Modifier
                            .clickable { draft = HomeFilterState() }
                            .padding(vertical = 4.dp, horizontal = 8.dp),
                    )
                }
            }

            // 1. Tipo de contenido
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = "Tipo de contenido",
                    style = MaterialTheme.typography.titleSmall,
                    color = HavenColors.TextSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    FilterOptionChip(
                        label = "Todos",
                        selected = draft.type == null,
                        onClick = { draft = draft.copy(type = null) },
                    )
                    listOf(MediaType.MOVIE, MediaType.SERIES, MediaType.ANIME).forEach { type ->
                        FilterOptionChip(
                            label = typeLabel(type),
                            selected = draft.type == type,
                            onClick = { draft = draft.copy(type = type) },
                        )
                    }
                }
            }

            // 2. Género (si el catálogo reporta géneros)
            if (availableGenres.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = "Sección del catálogo",
                        style = MaterialTheme.typography.titleSmall,
                        color = HavenColors.TextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        FilterOptionChip(
                            label = "Todos",
                            selected = draft.genre == null,
                            onClick = { draft = draft.copy(genre = null) },
                        )
                        availableGenres.take(18).forEach { genre ->
                            FilterOptionChip(
                                label = genre,
                                selected = draft.genre == genre,
                                onClick = {
                                    draft = draft.copy(
                                        genre = if (draft.genre == genre) null else genre,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // 3. Ordenar por
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = "Ordenar por",
                    style = MaterialTheme.typography.titleSmall,
                    color = HavenColors.TextSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    HomeSortOrder.entries.forEach { order ->
                        FilterOptionChip(
                            label = order.label,
                            selected = draft.sortOrder == order,
                            onClick = { draft = draft.copy(sortOrder = order) },
                        )
                    }
                }
            }

            // Acciones del pie (Limpiar / Aplicar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                HavenButton(
                    text = "Limpiar",
                    onClick = onClear,
                    variant = HavenButtonVariant.Secondary,
                    modifier = Modifier.weight(1f),
                )
                HavenButton(
                    text = "Aplicar filtros",
                    onClick = { onApply(draft) },
                    variant = HavenButtonVariant.Primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Chip de opción dentro de la sección Filtros con estilo flat + borde sutil. */
@Composable
private fun FilterOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(100.dp)
    val bgColor = if (selected) HavenColors.AccentPrimary else HavenColors.SurfaceBase
    val textColor = if (selected) HavenColors.BgPrimary else HavenColors.TextPrimary

    Box(
        modifier = Modifier
            .havenGlass(
                shape = shape,
                tint = bgColor,
                style = HavenGlassStyle.Control,
                selected = selected,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
        )
    }
}

/** Header de sección con ícono y título, estilo Netflix/HBO Max. */
@Composable
private fun SectionHeader(title: String) {
    val spacing = HavenTheme.spacing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = HavenColors.TextPrimary,
        )
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(24.dp)
                .background(HavenColors.AccentPrimary),
        )
    }
}

private fun typeLabel(type: MediaType): String = when (type) {
    MediaType.MOVIE -> "Películas"
    MediaType.SERIES -> "Series"
    MediaType.ANIME -> "Anime"
    MediaType.LIVE -> "En Vivo"
}

/** Single featured item. Preview navigation occurs only after an explicit click. */
@Suppress("UNUSED_PARAMETER")
@Composable
private fun HeroSlide(
    playbackPreferences: com.akashiverse.core.model.PlaybackPreferences = com.akashiverse.core.model.PlaybackPreferences(),
    item: MediaItem,
    aspectRatio: Float,
    onOpenDetail: () -> Unit = {},
    onResolvePreview: (suspend (MediaItem) -> String?)? = null,
    indicatorVisible: Boolean = false,
    modifier: Modifier = Modifier,
) {
    HomeFeaturedCard(item = item, aspectRatio = aspectRatio, onOpenDetail = onOpenDetail, modifier = modifier)
}

/** Tarjeta 16:9 de «Continuar viendo» estilo Netflix / Max con progreso, tiempo restante y quitar. */
@Composable
private fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    width: Dp,
    onRemove: (() -> Unit)? = null,
) {
    val spacing = HavenTheme.spacing
    val fraction = havenProgressFraction(item.progress.positionMs, item.progress.durationMs)
    val remainingLabel = remember(item.progress.positionMs, item.progress.durationMs) {
        val remMs = (item.progress.durationMs - item.progress.positionMs).coerceAtLeast(0L)
        if (item.progress.durationMs > 0L && remMs >= 60_000L) {
            "Quedan ${remMs / 60_000L} min"
        } else if (item.progress.durationMs > 0L) {
            "< 1 min"
        } else {
            null
        }
    }

    Column(modifier = Modifier.width(width)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp)),
        ) {
            HavenPosterImage(
                url = item.posterUrl,
                contentDescription = item.title,
                crossfadeMillis = 0,
                aspectRatio = HavenImageDefaults.BackdropAspectRatio,
            )

            // Icono de play centrado con cristal líquido y anillo cian
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp)
                    .havenGlass(
                        shape = HavenGlassTokens.PillShape,
                        tint = HavenColors.SurfaceBase,
                        style = HavenGlassStyle.Chrome,
                        selected = true,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(DesignR.drawable.ic_haven_play),
                    contentDescription = null,
                    tint = HavenColors.AccentBright,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (remainingLabel != null) {
                Text(
                    text = remainingLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = HavenColors.TextPrimary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .havenGlass(
                            shape = HavenGlassTokens.PillShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Overlay,
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }

            if (onRemove != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(48.dp)
                        .havenGlass(
                            shape = HavenGlassTokens.PillShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Overlay,
                        )
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(DesignR.drawable.ic_haven_close), contentDescription = "Quitar de Continuar viendo",
                        tint = HavenColors.TextPrimary, modifier = Modifier.size(20.dp))
                }
            }

            // Gradiente inferior para legibilidad
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                HavenColors.BgPrimary.copy(alpha = 0.82f),
                            ),
                        ),
                    ),
            )

            // Barra de progreso neón
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .height(4.dp)
                    .background(HavenColors.SurfaceHigh, RoundedCornerShape(2.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(HavenColors.AccentBright, RoundedCornerShape(2.dp)),
                )
            }
        }

        // Título y episodio
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = spacing.xs),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = HavenColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val episodeLabel = remember(item.progress.episodeId) {
                val raw = item.progress.episodeId
                if (raw.isNullOrBlank()) {
                    null
                } else {
                    EPISODE_TAG_REGEX.find(raw)?.let { m ->
                        "Temporada ${m.groupValues[1]} · Episodio ${m.groupValues[2]}"
                    } ?: "Continuar viendo"
                }
            }
            if (episodeLabel != null) {
                Text(
                    text = episodeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.AccentBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** Aviso de refresco fallido: se conserva el catálogo cacheado y se ofrece reintentar. */
@Composable
private fun HomeErrorBanner(message: String, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val spacing = HavenTheme.spacing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter)
            .havenGlass(
                shape = HavenGlassTokens.ControlShape,
                tint = HavenColors.SurfaceBase,
                style = HavenGlassStyle.Panel,
            )
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(HavenColors.StatusWarning),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = HavenColors.TextPrimary.copy(alpha = 0.90f),
            modifier = Modifier.weight(1f),
            maxLines = 2,
        )
        HavenButton(
            text = "Reintentar",
            onClick = onRetry,
            variant = HavenButtonVariant.Secondary,
        )
        HavenButton(
            text = "Ocultar",
            onClick = onDismiss,
            variant = HavenButtonVariant.Ghost,
        )
    }
}

/** Póster 2:3 con número Top 10 grande estilo Netflix y rating. */
@Composable
private fun TopTenPosterCard(rank: Int, item: MediaItem, width: Dp) {
    val spacing = HavenTheme.spacing
    Column(modifier = Modifier.width(width)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            HavenPosterImage(
                url = item.posterUrl,
                contentDescription = item.title,
                crossfadeMillis = 0,
            )

            // Gradiente inferior sutil
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(60.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                HavenColors.BgPrimary.copy(alpha = 0.6f),
                            ),
                        ),
                    ),
            )

            // Número grande en la esquina inferior izquierda (estilo Netflix Top 10)
            Text(
                text = "$rank",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = HavenColors.AccentPrimary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
            )

            // Rating en la esquina superior derecha
            item.rating?.let { rating ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(HavenColors.BgPrimary.copy(alpha = 0.85f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_star),
                        contentDescription = null,
                        tint = HavenColors.StatusWarning,
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = String.format("%.1f", rating),
                        style = MaterialTheme.typography.labelSmall,
                        color = HavenColors.StatusWarning,
                    )
                }
            }
        }

        // Título con mejor jerarquía
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = HavenColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
        )

        // Año como subtítulo
        item.year?.let { year ->
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 4.dp),
            )
        }
    }
}

private const val HERO_LIMIT = 5
private const val TOP_TEN_LIMIT = 10
