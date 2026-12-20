package com.akashiverse.feature.search.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.zIndex
import com.akashiverse.core.designsystem.R as DesignR
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.HavenGlassIconButton
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenContentGrid
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.HavenTextField

private val QUICK_SUGGESTIONS = listOf(
    "Estrenos ${java.time.Year.now().value}",
    "Anime",
    "Acción",
    "Naruto",
    "One Piece",
    "Spider-Man",
    "Batman",
    "Dragon Ball",
)

private val TYPE_FILTER_OPTIONS: List<Pair<MediaType?, String>> = listOf(
    null to "Todos",
    MediaType.MOVIE to "Películas",
    MediaType.SERIES to "Series",
    MediaType.ANIME to "Anime",
)

/**
 * Búsqueda compartida: campo de búsqueda + chips rápidos de tipo y «Filtros» + cuadrícula.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchContent(
    state: SearchUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit,
    onOpenMedia: (String) -> Unit,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = 132.dp,
    requestInitialFocus: Boolean = false,
    selectedTypeFilter: MediaType? = (state as? SearchUiState.Success)?.selectedType,
    recentQueries: List<String> = emptyList(),
    discoveryItems: List<MediaItem> = emptyList(),
    predictiveSuggestions: List<MediaItem> = emptyList(),
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (MediaItem) -> Unit = {},
    onVoiceSearchClick: (() -> Unit)? = null,
    onSubmitQuery: (String) -> Unit = {},
    onClearRecentQueries: () -> Unit = {},
    onSelectType: (MediaType?) -> Unit = {},
    onSelectYear: (Int?) -> Unit = {},
    onSelectTag: (String?) -> Unit = {},
    only4k: Boolean = false,
    onToggle4k: () -> Unit = {},
    onApplyFilters: (MediaType?, Int?, String?, SearchSortOrder, SearchLanguage) -> Unit = { type, year, tag, _, _ ->
        onSelectType(type)
        onSelectYear(year)
        onSelectTag(tag)
    },
    onClearFilters: () -> Unit = {},
    onLoadMore: () -> Unit = {},
) {
    val spacing = HavenTheme.spacing
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var showFiltersSheet by remember { mutableStateOf(false) }
    var viewMode by rememberSaveable { mutableStateOf(SearchViewMode.FLOW) }

    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) focusRequester.requestFocus()
    }

    val activeType = (state as? SearchUiState.Success)?.selectedType ?: selectedTypeFilter
    val activeYear = (state as? SearchUiState.Success)?.selectedYear
    val activeTag = (state as? SearchUiState.Success)?.selectedTag
    val activeOnly4k = (state as? SearchUiState.Success)?.only4k ?: only4k
    val activeLanguage = (state as? SearchUiState.Success)?.selectedLanguage ?: SearchLanguage.ALL
    val activeSort = (state as? SearchUiState.Success)?.selectedSort ?: SearchSortOrder.RECENT
    val availableYears = (state as? SearchUiState.Success)?.availableYears?.takeIf { it.isNotEmpty() }
        ?: SearchViewModel.RECENT_YEARS
    val availableTags = (state as? SearchUiState.Success)?.availableTags ?: SearchViewModel.GENRE_TAGS

    Column(modifier = modifier.fillMaxSize()) {
        // Barra de búsqueda cápsula unificada (lupa + campo + voz + botón Buscar)
        val searchCapsuleShape = RoundedCornerShape(100.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                .clip(searchCapsuleShape)
                .havenGlass(
                    shape = searchCapsuleShape,
                    tint = HavenColors.SurfaceBase,
                    style = HavenGlassStyle.Chrome,
                )
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = painterResource(DesignR.drawable.ic_nav_search),
                contentDescription = null,
                tint = HavenColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Películas, series o anime",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HavenColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = HavenColors.TextPrimary,
                    ),
                    cursorBrush = SolidColor(HavenColors.AccentBright),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            onSubmitQuery(query)
                            keyboard?.hide()
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .semantics { contentDescription = "Buscar películas, series o anime" },
                )
            }
            if (query.isNotEmpty()) {
                HavenGlassIconButton(
                    onClick = {
                        onClear()
                        focusRequester.requestFocus()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Limpiar búsqueda" },
                ) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_close),
                        contentDescription = "Limpiar",
                        tint = HavenColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (onVoiceSearchClick != null && query.isEmpty()) {
                HavenGlassIconButton(
                    onClick = onVoiceSearchClick,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Buscar por voz" },
                ) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_mic),
                        contentDescription = "Buscar por voz",
                        tint = HavenColors.TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .havenGlass(
                        shape = CircleShape,
                        tint = HavenColors.AccentPrimary,
                        style = HavenGlassStyle.Control,
                    )
                    .clickable {
                        onSubmitQuery(query)
                        keyboard?.hide()
                    }
                    .semantics { contentDescription = "Buscar" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(DesignR.drawable.ic_nav_search), contentDescription = null,
                    tint = HavenColors.BgPrimary, modifier = Modifier.size(22.dp))
            }
        }

        // Coincidencias predictivas instantáneas por cada letra escrita
        if (query.isNotBlank() && predictiveSuggestions.isNotEmpty() &&
            (state !is SearchUiState.Success || state.isUpdating)) {
            com.akashiverse.core.ui.component.HavenContentRow(
                title = "Coincidencias", items = predictiveSuggestions.take(5),
                itemKey = { "predictive-${it.id}" }, onItemClick = { onOpenMedia(it.id) },
            ) { match ->
                Column(Modifier.width(112.dp)) {
                    com.akashiverse.core.ui.component.HavenPosterContent(title = match.title,
                        posterUrl = match.posterUrl, subtitle = match.year?.toString())
                }
            }
        }

        when (state) {
            SearchUiState.Idle -> SearchExploreContent(
                items = discoveryItems, recentQueries = recentQueries,
                onOpen = onOpenMedia, onQuery = onQueryChange, onClearRecent = onClearRecentQueries,
                onFilters = { showFiltersSheet = true },
                only4k = activeOnly4k, onToggle4k = onToggle4k,
                modifier = Modifier.weight(1f),
            )

            SearchUiState.Loading -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Loading("Buscando"),
                modifier = Modifier.weight(1f),
            )

            SearchUiState.Empty -> {
                SearchFiltersTriggerBar(
                    selectedType = activeType,
                    selectedYear = activeYear,
                    selectedTag = activeTag,
                    selectedLanguage = activeLanguage,
                    only4k = activeOnly4k,
                    onToggle4k = onToggle4k,
                    onSelectType = onSelectType,
                    onOpenFilters = { showFiltersSheet = true },
                    onClearFilters = onClearFilters,
                )
                HavenLoadingErrorEmpty(
                    state = HavenPlaceholderState.Empty(
                        title = "Sin resultados",
                        message = if (activeOnly4k) {
                            "No encontramos títulos 4K UHD para esa búsqueda. Prueba otro título o desactiva el filtro 4K."
                        } else {
                            "Prueba con otro título o ajusta los filtros activos."
                        },
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            is SearchUiState.Error -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Error(state.message, "Reintentar"),
                modifier = Modifier.weight(1f),
                onRetry = onRetry,
            )

            is SearchUiState.Success -> {
                SearchFiltersTriggerBar(
                    selectedType = state.selectedType,
                    selectedYear = state.selectedYear,
                    selectedTag = state.selectedTag,
                    selectedLanguage = state.selectedLanguage,
                    only4k = state.only4k,
                    onToggle4k = onToggle4k,
                    onSelectType = onSelectType,
                    onOpenFilters = { showFiltersSheet = true },
                    onClearFilters = onClearFilters,
                )

                if (state.items.isEmpty()) {
                    HavenLoadingErrorEmpty(
                        state = HavenPlaceholderState.Empty(
                            title = "Sin coincidencias",
                            message = "Ningún resultado cumple los filtros seleccionados.",
                            actionLabel = "Quitar filtros",
                        ),
                        modifier = Modifier.weight(1f),
                        onAction = onClearFilters,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.gutter, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.isUpdating) {
                                "${state.items.size} coincidencias · Buscando más…"
                            } else {
                                "${state.items.size} resultados · ${state.selectedSort.label}"
                            },
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.isUpdating) HavenColors.AccentBright else HavenColors.TextSecondary,
                        )
                        SearchViewModeToggle(
                            viewMode = viewMode,
                            onChangeViewMode = { viewMode = it },
                            flowLabel = "Cuadrícula",
                        )
                    }
                    if (viewMode == SearchViewMode.LIST) {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(
                                horizontal = spacing.gutter,
                                vertical = spacing.xs,
                            ),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            items(state.items, key = { "list-${it.id}" }) { item ->
                                SearchListResultRow(
                                    item = item,
                                    isFavorite = item.id in favoriteIds,
                                    onClick = { onOpenMedia(item.id) },
                                    onToggleFavorite = { onToggleFavorite(item) },
                                )
                            }
                        }
                    } else {
                        HavenContentGrid(
                            items = state.items,
                            onItemClick = { onOpenMedia(it.id) },
                            modifier = Modifier.weight(1f),
                            minCellWidth = minCellWidth,
                            itemKey = { it.id },
                        ) { item ->
                            HavenPosterContent(
                                title = item.title,
                                posterUrl = item.posterUrl,
                                subtitle = item.metaLine(),
                                badge = when {
                                    state.only4k -> "4K UHD"
                                    item.type == MediaType.LIVE -> "EN VIVO"
                                    else -> item.year?.toString()
                                },
                                rating = item.rating,
                            )
                        }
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
                                onClick = onLoadMore,
                                enabled = !state.isLoadingMore,
                                variant = HavenButtonVariant.Secondary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFiltersSheet) {
        SearchFiltersSheet(
            selectedType = activeType,
            selectedYear = activeYear,
            selectedTag = activeTag,
            selectedLanguage = activeLanguage,
            selectedSort = activeSort,
            availableYears = availableYears,
            availableTags = availableTags,
            onDismiss = { showFiltersSheet = false },
            onApply = { type, year, tag, sort, language ->
                onApplyFilters(type, year, tag, sort, language)
                showFiltersSheet = false
            },
            onClear = {
                onClearFilters()
                showFiltersSheet = false
            },
        )
    }
}

@Composable
private fun SearchDiscoverySection(
    title: String,
    items: List<String>,
    keyPrefix: String,
    onItemClick: (String) -> Unit,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val spacing = HavenTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = HavenColors.TextSecondary,
            )
            if (actionLabel != null && onActionClick != null) {
                SearchPill(
                    label = actionLabel,
                    selected = false,
                    idleContainerColor = HavenColors.SurfaceBase,
                    idleTextColor = HavenColors.AccentPrimary,
                    onClick = onActionClick,
                )
            }
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            items(items, key = { "$keyPrefix-$it" }) { item ->
                SearchPill(
                    label = item,
                    selected = false,
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}

/**
 * Pestañas limpias de tipo (`Todo | Películas | Series | Anime`) + barra compacta de 3 disparadores
 * (`Género ▾ | Año ▾ | Filtros`) inspirada en el rediseño de descubrimiento.
 */
@Composable
private fun SearchFiltersTriggerBar(
    selectedType: MediaType?,
    selectedYear: Int?,
    selectedTag: String?,
    selectedLanguage: SearchLanguage,
    only4k: Boolean = false,
    onToggle4k: () -> Unit = {},
    onSelectType: (MediaType?) -> Unit,
    onOpenFilters: () -> Unit,
    onClearFilters: () -> Unit,
) {
    val spacing = HavenTheme.spacing
    val activeCount = (if (selectedType != null) 1 else 0) +
        (if (selectedYear != null) 1 else 0) +
        (if (selectedTag != null) 1 else 0) +
        (if (selectedLanguage != SearchLanguage.ALL) 1 else 0) +
        (if (only4k) 1 else 0)
    val isActive = activeCount > 0

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TYPE_FILTER_OPTIONS.forEach { (type, label) ->
                val selected = selectedType == type
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectType(type) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (selected) HavenColors.TextPrimary else HavenColors.TextSecondary,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth(0.75f)
                            .height(2.dp)
                            .background(if (selected) HavenColors.AccentPrimary else Color.Transparent),
                    )
                }
            }
        }

        HorizontalDivider(color = HavenColors.Border.copy(alpha = 0.45f), thickness = 1.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter)
                .havenGlass(
                    shape = HavenGlassTokens.ControlShape,
                    tint = HavenColors.SurfaceBase,
                    selected = isActive,
                    style = HavenGlassStyle.Control,
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchFilterTriggerItem(
                iconRes = DesignR.drawable.ic_nav_movies,
                label = selectedTag ?: "Género",
                showChevron = true,
                active = selectedTag != null,
                onClick = onOpenFilters,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(HavenGlassTokens.EdgeShadow),
            )
            SearchFilterTriggerItem(
                iconRes = DesignR.drawable.ic_haven_calendar,
                label = selectedYear?.toString() ?: "Año",
                showChevron = true,
                active = selectedYear != null,
                onClick = onOpenFilters,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(HavenGlassTokens.EdgeShadow),
            )
            SearchFilterTriggerItem(
                iconRes = DesignR.drawable.ic_haven_play,
                label = "4K",
                showChevron = false,
                active = only4k,
                onClick = onToggle4k,
                modifier = Modifier.weight(0.85f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(HavenGlassTokens.EdgeShadow),
            )
            SearchFilterTriggerItem(
                iconRes = DesignR.drawable.ic_haven_sliders,
                label = if (isActive) "Filtros ($activeCount)" else "Filtros",
                showChevron = false,
                active = isActive,
                onClick = onOpenFilters,
                modifier = Modifier.weight(1f),
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .havenGlass(
                            shape = HavenGlassTokens.PillShape,
                            tint = HavenColors.SurfaceHigh,
                            selected = true,
                            style = HavenGlassStyle.Control,
                        )
                        .clickable(onClick = onClearFilters),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_close),
                        contentDescription = "Quitar filtros",
                        tint = HavenColors.AccentBright,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchFilterTriggerItem(
    iconRes: Int,
    label: String,
    showChevron: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (active) HavenColors.AccentBright else HavenColors.TextSecondary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (active) HavenColors.AccentBright else HavenColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp),
        )
        if (showChevron) {
            Icon(
                painter = painterResource(DesignR.drawable.ic_haven_chevron_down),
                contentDescription = null,
                tint = if (active) HavenColors.AccentBright else HavenColors.TextSecondary,
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(14.dp),
            )
        }
    }
}

private enum class SearchViewMode {
    FLOW,
    LIST,
}

@Composable
private fun SearchViewModeToggle(
    viewMode: SearchViewMode,
    onChangeViewMode: (SearchViewMode) -> Unit,
    flowLabel: String = "Cuadrícula",
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.akashiverse.core.ui.component.HavenFilterChip(text = flowLabel,
            selected = viewMode == SearchViewMode.FLOW, onClick = { onChangeViewMode(SearchViewMode.FLOW) })
        com.akashiverse.core.ui.component.HavenFilterChip(text = "Lista",
            selected = viewMode == SearchViewMode.LIST, onClick = { onChangeViewMode(SearchViewMode.LIST) })
    }
}

@Composable
private fun SearchDiscoveryFlowOrList(
    items: List<MediaItem>,
    viewMode: SearchViewMode,
    favoriteIds: Set<String>,
    onChangeViewMode: (SearchViewMode) -> Unit,
    onOpenMedia: (String) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
) {
    val spacing = HavenTheme.spacing
    val scope = rememberCoroutineScope()
    val initialPage = if (items.size > 2) 1 else 0
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { items.size })
    val safeIndex = pagerState.currentPage.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val activeItem = items.getOrNull(safeIndex)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Para descubrir",
                modifier = Modifier.weight(1f),
                maxLines = 2,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = HavenColors.TextPrimary,
            )
            SearchViewModeToggle(
                viewMode = viewMode,
                onChangeViewMode = onChangeViewMode,
                flowLabel = "Flow",
            )
        }

        if (viewMode == SearchViewMode.FLOW && activeItem != null) {
            // Tarjeta cinemática de vista previa sincronizada con el carrusel Coverflow
            val previewShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter)
                    .height(176.dp)
                    .clip(previewShape)
                    .background(HavenColors.SurfaceAlt, previewShape)
                    .border(1.dp, HavenColors.Border.copy(alpha = 0.55f), previewShape)
                    .clickable { onOpenMedia(activeItem.id) },
            ) {
                HavenPosterImage(
                    url = activeItem.backdropUrl ?: activeItem.posterUrl,
                    contentDescription = activeItem.title,
                    modifier = Modifier.fillMaxSize(),
                    aspectRatio = 16f / 9f,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    HavenColors.BgPrimary.copy(alpha = 0.96f),
                                    HavenColors.BgPrimary.copy(alpha = 0.78f),
                                    HavenColors.BgPrimary.copy(alpha = 0.18f),
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.75f)
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = activeItem.title.uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = HavenColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        add(
                            when (activeItem.type) {
                                MediaType.MOVIE -> "Película"
                                MediaType.SERIES -> "Serie"
                                MediaType.ANIME -> "Anime"
                                MediaType.LIVE -> "En vivo"
                            },
                        )
                        activeItem.year?.let { add(it.toString()) }
                        activeItem.rating?.let { add("★ ${String.format(java.util.Locale.US, "%.1f", it)}") }
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = HavenColors.AccentBright,
                        maxLines = 1,
                    )
                    activeItem.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                        Text(
                            text = overview,
                            style = MaterialTheme.typography.bodySmall,
                            color = HavenColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(HavenColors.BgPrimary.copy(alpha = 0.65f), RoundedCornerShape(100.dp))
                            .border(1.dp, HavenColors.TextPrimary.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
                            .clickable { onOpenMedia(activeItem.id) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "Ver detalle →",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = HavenColors.TextPrimary,
                        )
                    }
                }
            }

            // Carrusel Coverflow real con solapamiento, profundidad y borde destacado
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 104.dp),
                pageSpacing = (-22).dp,
                beyondViewportPageCount = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(242.dp),
            ) { page ->
                val item = items[page]
                val pageOffset = abs(
                    (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction,
                ).coerceIn(0f, 1.5f)
                val isCenter = page == safeIndex
                val scale = (1f - (pageOffset * 0.14f)).coerceIn(0.80f, 1f)
                val alphaVal = (1f - (pageOffset * 0.35f)).coerceIn(0.45f, 1f)
                val cardShape = RoundedCornerShape(16.dp)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (isCenter) 2f else (1f - pageOffset * 0.5f))
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = alphaVal
                        }
                        .clip(cardShape)
                        .background(HavenColors.SurfaceAlt, cardShape)
                        .border(
                            width = if (isCenter) 2.dp else 1.dp,
                            color = if (isCenter) HavenColors.AccentBright else HavenColors.Border.copy(alpha = 0.35f),
                            shape = cardShape,
                        )
                        .clickable {
                            if (isCenter) {
                                onOpenMedia(item.id)
                            } else {
                                scope.launch { pagerState.scrollToPage(page) }
                            }
                        },
                ) {
                    HavenPosterImage(
                        url = item.posterUrl,
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize(),
                        aspectRatio = 2f / 3f,
                    )
                    // Gradiente inferior suave con título
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, HavenColors.BgPrimary.copy(alpha = 0.92f)),
                                ),
                            ),
                    )
                    item.rating?.let { rating ->
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(HavenColors.BgPrimary.copy(alpha = 0.82f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                painter = painterResource(DesignR.drawable.ic_haven_star),
                                contentDescription = null,
                                tint = HavenColors.StatusWarning,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = String.format(java.util.Locale.US, "%.1f", rating),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = HavenColors.TextPrimary,
                            )
                        }
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = HavenColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                }
            }

            Text(
                text = "${safeIndex + 1} / ${items.size}",
                style = MaterialTheme.typography.labelMedium,
                color = HavenColors.TextSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                items.forEach { item ->
                    SearchListResultRow(
                        item = item,
                        isFavorite = item.id in favoriteIds,
                        onClick = { onOpenMedia(item.id) },
                        onToggleFavorite = { onToggleFavorite(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchListResultRow(
    item: MediaItem,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val spacing = HavenTheme.spacing
    val rowShape = RoundedCornerShape(12.dp)
    HavenFocusableCard(
        onClick = onClick,
        shape = rowShape,
        containerColor = HavenColors.SurfaceAlt,
        focusPadding = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            HavenPosterImage(
                url = item.backdropUrl ?: item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp)),
                aspectRatio = 16f / 9f,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = HavenColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    add(
                        when (item.type) {
                            MediaType.MOVIE -> "Película"
                            MediaType.SERIES -> "Serie"
                            MediaType.ANIME -> "Anime"
                            MediaType.LIVE -> "En vivo"
                        },
                    )
                    item.year?.let { add(it.toString()) }
                    item.rating?.let { add("★ ${String.format(java.util.Locale.US, "%.1f", it)}") }
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = HavenColors.AccentBright,
                    maxLines = 1,
                )
                item.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleFavorite),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(
                        if (isFavorite) DesignR.drawable.ic_haven_heart_filled else DesignR.drawable.ic_haven_heart_outline,
                    ),
                    contentDescription = if (isFavorite) "Quitar de Mi lista" else "Agregar a Mi lista",
                    tint = if (isFavorite) HavenColors.AccentBright else HavenColors.TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Pill compacta compatible con toque y D-Pad (borde de foco + escala pura en draw phase).
 */
@Composable
private fun SearchPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    idleContainerColor: Color = HavenColors.SurfaceAlt,
    idleBorderColor: Color = HavenColors.Border,
    idleTextColor: Color = HavenColors.TextPrimary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val textColor = when {
        selected -> HavenColors.AccentBright
        focused -> HavenColors.TextPrimary
        else -> idleTextColor
    }

    Box(
        modifier = modifier
            .havenGlass(
                shape = HavenGlassTokens.PillShape,
                tint = idleContainerColor,
                selected = selected,
                focused = focused,
                style = HavenGlassStyle.Control,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                this.selected = selected
            }
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
        )
    }
}

/** Sección especial de «Filtros» del buscador en hoja modal inferior. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SearchFiltersSheet(
    selectedType: MediaType?,
    selectedYear: Int?,
    selectedTag: String?,
    selectedLanguage: SearchLanguage,
    selectedSort: SearchSortOrder,
    availableYears: List<Int>,
    availableTags: List<String>,
    onDismiss: () -> Unit,
    onApply: (MediaType?, Int?, String?, SearchSortOrder, SearchLanguage) -> Unit,
    onClear: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val spacing = HavenTheme.spacing
    var draftType by remember(selectedType) { mutableStateOf(selectedType) }
    var draftYear by remember(selectedYear) { mutableStateOf(selectedYear) }
    var draftTag by remember(selectedTag) { mutableStateOf(selectedTag) }
    var draftLanguage by remember(selectedLanguage) { mutableStateOf(selectedLanguage) }
    var draftSort by remember(selectedSort) { mutableStateOf(selectedSort) }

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
                if (draftType != null || draftYear != null || draftTag != null || draftLanguage != SearchLanguage.ALL) {
                    SearchPill(
                        label = "Restablecer",
                        selected = false,
                        idleContainerColor = HavenColors.SurfaceBase,
                        idleTextColor = HavenColors.AccentPrimary,
                        onClick = {
                            draftType = null
                            draftYear = null
                            draftTag = null
                            draftLanguage = SearchLanguage.ALL
                        },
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
                    TYPE_FILTER_OPTIONS.forEach { (type, label) ->
                        SearchPill(
                            label = label,
                            selected = draftType == type,
                            onClick = { draftType = type },
                        )
                    }
                }
            }

            // 2. Género / Temática
            if (availableTags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = "Género",
                        style = MaterialTheme.typography.titleSmall,
                        color = HavenColors.TextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        SearchPill(
                            label = "Todos",
                            selected = draftTag == null,
                            onClick = { draftTag = null },
                        )
                        availableTags.forEach { tag ->
                            SearchPill(
                                label = tag,
                                selected = draftTag == tag,
                                onClick = { draftTag = if (draftTag == tag) null else tag },
                            )
                        }
                    }
                }
            }

            // 3. Año de estreno
            if (availableYears.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = "Año",
                        style = MaterialTheme.typography.titleSmall,
                        color = HavenColors.TextSecondary,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        item(key = "year-all") {
                            SearchPill(
                                label = "Todos",
                                selected = draftYear == null,
                                onClick = { draftYear = null },
                            )
                        }
                        items(availableYears, key = { "year-$it" }) { year ->
                            SearchPill(
                                label = year.toString(),
                                selected = draftYear == year,
                                onClick = { draftYear = if (draftYear == year) null else year },
                            )
                        }
                    }
                }
            }

            // 4. Idioma
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = "Idioma",
                    style = MaterialTheme.typography.titleSmall,
                    color = HavenColors.TextSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    SearchLanguage.entries.forEach { lang ->
                        SearchPill(
                            label = lang.label,
                            selected = draftLanguage == lang,
                            onClick = { draftLanguage = lang },
                        )
                    }
                }
            }

            // 5. Ordenar por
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
                    SearchSortOrder.entries.forEach { order ->
                        SearchPill(
                            label = order.label,
                            selected = draftSort == order,
                            onClick = { draftSort = order },
                        )
                    }
                }
            }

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
                    onClick = { onApply(draftType, draftYear, draftTag, draftSort, draftLanguage) },
                    variant = HavenButtonVariant.Primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Año y tipo, con lo que haya disponible. */
private fun MediaItem.metaLine(): String? {
    val type = when (type) {
        MediaType.MOVIE -> "Película"
        MediaType.SERIES -> "Serie"
        MediaType.ANIME -> "Anime"
        MediaType.LIVE -> "En vivo"
    }
    return listOfNotNull(year?.toString(), type).joinToString(" | ")
}
