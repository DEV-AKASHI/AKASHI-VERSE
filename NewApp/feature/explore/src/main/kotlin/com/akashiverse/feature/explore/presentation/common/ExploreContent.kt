package com.akashiverse.feature.explore.presentation.common

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.player.HavenInlineVideoPreview
import com.akashiverse.core.ui.component.HavenImageDefaults
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.core.ui.component.HavenTextField

@Composable
fun ExploreContent(
    state: ExploreUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSelectCategory: (String?) -> Unit = {},
    onSelectActor: (String?) -> Unit = {},
    onSelectProvider: (String?) -> Unit = {},
    onSelectSortOrder: (ExploreSortOrder) -> Unit = {},
    onSelectRecommendationCategory: (String) -> Unit = {},
    onSubmitPin: (String) -> Unit,
    onLockNow: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRetry: () -> Unit,
    onOpenMedia: (String) -> Unit,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = 148.dp,
) {
    val spacing = HavenTheme.spacing
    val keyboard = LocalSoftwareKeyboardController.current

    Column(modifier = modifier.fillMaxSize()) {
        when (state) {
            ExploreUiState.Disabled -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Empty(
                    title = "Explorar está desactivado",
                    message = "Activa la sección Explorar en Ajustes para acceder a este catálogo.",
                ),
                modifier = Modifier.weight(1f),
            )

            is ExploreUiState.PinLocked -> {
                var pin by rememberSaveable { mutableStateOf("") }
                val cardShape = MaterialTheme.shapes.large
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 380.dp)
                            .clip(cardShape)
                            .background(HavenColors.SurfaceBase, cardShape)
                            .border(
                                width = 1.dp,
                                color = HavenColors.AccentPrimary.copy(alpha = 0.45f),
                                shape = cardShape,
                            )
                            .padding(spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Text(
                            text = "Contenido protegido con PIN",
                            style = MaterialTheme.typography.titleMedium,
                            color = HavenColors.TextPrimary,
                        )
                        Text(
                            text = "Ingresa tu PIN para acceder al catálogo privado.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HavenColors.TextSecondary,
                        )
                        HavenTextField(
                            value = pin,
                            onValueChange = { value -> pin = value.filter(Char::isDigit).take(8) },
                            placeholder = "Ingresa tu PIN",
                            label = "PIN",
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                keyboard?.hide()
                                onSubmitPin(pin)
                            }),
                        )
                        if (state.error != null) {
                            Text(
                                text = state.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = HavenColors.StatusError,
                            )
                        }
                        HavenButton(
                            text = "Desbloquear",
                            onClick = {
                                keyboard?.hide()
                                onSubmitPin(pin)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            ExploreUiState.Loading -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Loading("Cargando Explorar"),
                modifier = Modifier.weight(1f),
            )

            is ExploreUiState.Error -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Error(state.message, "Reintentar"),
                modifier = Modifier.weight(1f),
                onRetry = onRetry,
            )

            is ExploreUiState.Ready -> {
                var activeFilterDrawer by rememberSaveable { mutableStateOf<String?>(null) }
                val searchCapsuleShape = RoundedCornerShape(100.dp)

                // Buscador cápsula unificada
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(searchCapsuleShape)
                            .background(HavenColors.SurfaceBase, searchCapsuleShape)
                            .border(1.dp, HavenColors.Border.copy(alpha = 0.7f), searchCapsuleShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            painter = painterResource(DesignR.drawable.ic_nav_search),
                            contentDescription = null,
                            tint = HavenColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Buscar título, categoría o actriz...",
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
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = HavenColors.TextPrimary),
                                cursorBrush = SolidColor(HavenColors.AccentBright),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (query.isNotEmpty() || state.selectedCategory != null || state.selectedActor != null || state.selectedProvider != null) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(HavenColors.SurfaceAlt, CircleShape)
                                    .clickable {
                                        onClearQuery()
                                        onSelectCategory(null)
                                        onSelectActor(null)
                                        onSelectProvider(null)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(DesignR.drawable.ic_haven_close),
                                    contentDescription = "Limpiar",
                                    tint = HavenColors.TextPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    if (state.isPinConfigured) {
                        ExplorePill(
                            text = "Bloquear",
                            selected = false,
                            onClick = onLockNow,
                        )
                    }
                }

                // Pestañas de secciones de Explorar: Top del día · Top semanal · Más vistos · Lo mejor de lo mejor · Más recientes
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = spacing.gutter),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(ExploreSortOrder.entries, key = { "sec-${it.name}" }) { order ->
                        val selected = state.sortOrder == order
                        Column(
                            modifier = Modifier
                                .clickable { onSelectSortOrder(order) }
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = order.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) HavenColors.TextPrimary else HavenColors.TextSecondary,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 36.dp else 0.dp)
                                    .height(2.5.dp)
                                    .background(
                                        if (selected) HavenColors.AccentPrimary else Color.Transparent,
                                        RoundedCornerShape(100.dp),
                                    ),
                            )
                        }
                    }
                }

                HorizontalDivider(color = HavenColors.Border.copy(alpha = 0.45f), thickness = 1.dp)

                // Barra de filtros limpia con divisores verticales (Fuentes | Categorías | Actores)
                val activeProviderLabel = ExploreViewModel.EXPLORE_PROVIDERS
                    .firstOrNull { it.first == state.selectedProvider }?.second ?: "Fuentes"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.gutter, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExploreFilterTab(
                        label = activeProviderLabel,
                        active = state.selectedProvider != null || activeFilterDrawer == "providers",
                        onClick = { activeFilterDrawer = if (activeFilterDrawer == "providers") null else "providers" },
                        modifier = Modifier.weight(1f),
                    )
                    Box(modifier = Modifier.width(1.dp).height(18.dp).background(HavenColors.Border.copy(alpha = 0.55f)))
                    ExploreFilterTab(
                        label = state.selectedCategory ?: "Categoría",
                        active = state.selectedCategory != null || activeFilterDrawer == "categories",
                        onClick = { activeFilterDrawer = if (activeFilterDrawer == "categories") null else "categories" },
                        modifier = Modifier.weight(1f),
                    )
                    Box(modifier = Modifier.width(1.dp).height(18.dp).background(HavenColors.Border.copy(alpha = 0.55f)))
                    ExploreFilterTab(
                        label = state.selectedActor ?: "Actores",
                        active = state.selectedActor != null || activeFilterDrawer == "actors",
                        onClick = { activeFilterDrawer = if (activeFilterDrawer == "actors") null else "actors" },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Panel desplegable único (cero saturación de 4 filas amontonadas)
                AnimatedVisibility(
                    enter = androidx.compose.animation.EnterTransition.None,
                    exit = androidx.compose.animation.ExitTransition.None,
                    visible = activeFilterDrawer == "providers",
                ) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item(key = "prov-all") {
                            ExplorePill(
                                text = "Todas las fuentes",
                                selected = state.selectedProvider == null,
                                onClick = {
                                    onSelectProvider(null)
                                    activeFilterDrawer = null
                                },
                            )
                        }
                        items(ExploreViewModel.EXPLORE_PROVIDERS, key = { "prov-${it.first}" }) { (id, label) ->
                            ExplorePill(
                                text = label,
                                selected = state.selectedProvider == id,
                                onClick = {
                                    onSelectProvider(id)
                                    activeFilterDrawer = null
                                },
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    enter = androidx.compose.animation.EnterTransition.None,
                    exit = androidx.compose.animation.ExitTransition.None,
                    visible = activeFilterDrawer == "categories",
                ) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item(key = "cat-all") {
                            ExplorePill(
                                text = "Todas",
                                selected = state.selectedCategory == null,
                                onClick = {
                                    onSelectCategory(null)
                                    activeFilterDrawer = null
                                },
                            )
                        }
                        items(ExploreViewModel.EXPLORE_CATEGORIES, key = { "cat-$it" }) { cat ->
                            ExplorePill(
                                text = cat,
                                selected = state.selectedCategory == cat,
                                onClick = {
                                    onSelectCategory(cat)
                                    activeFilterDrawer = null
                                },
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    enter = androidx.compose.animation.EnterTransition.None,
                    exit = androidx.compose.animation.ExitTransition.None,
                    visible = activeFilterDrawer == "actors",
                ) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item(key = "act-all") {
                            ExplorePill(
                                text = "Todos",
                                selected = state.selectedActor == null,
                                onClick = {
                                    onSelectActor(null)
                                    activeFilterDrawer = null
                                },
                            )
                        }
                        items(ExploreViewModel.EXPLORE_ACTORS, key = { "act-$it" }) { actor ->
                            ExplorePill(
                                text = actor,
                                selected = state.selectedActor == actor,
                                onClick = { onSelectActor(actor) },
                            )
                        }
                    }
                }

                if (state.items.isEmpty() && !state.isSearching) {
                    HavenLoadingErrorEmpty(
                        state = HavenPlaceholderState.Empty(
                            title = "Sin resultados",
                            message = "No se encontraron videos para esa búsqueda.",
                        ),
                        modifier = Modifier.weight(1f),
                    )
                } else if (state.showHubSections && state.top10Items.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(top = spacing.sm, bottom = spacing.xxl),
                        verticalArrangement = Arrangement.spacedBy(spacing.xl),
                    ) {
                        val hero = state.top10Items.first()
                        item(key = "explore-hero") {
                            ExploreHeroBanner(
                                item = hero,
                                onOpen = { onOpenMedia(hero.id) },
                                modifier = Modifier.padding(horizontal = spacing.gutter),
                            )
                        }

                        if (state.trendingCategories.isNotEmpty()) {
                            item(key = "explore-trending-categories") {
                                ExploreTrendingCategoriesRail(
                                    categories = state.trendingCategories,
                                    selectedCategory = state.selectedRecCategory,
                                    onSelectCategory = { cat ->
                                        onSelectRecommendationCategory(cat)
                                    },
                                    onOpenFullCategory = { cat ->
                                        onSelectCategory(cat)
                                    },
                                )
                            }
                        }

                        item(key = "explore-top10") {
                            ExploreTop10Section(
                                items = state.top10Items,
                                onOpenMedia = onOpenMedia,
                            )
                        }

                        if (state.recommendedItems.isNotEmpty()) {
                            item(key = "explore-recommended") {
                                ExploreHorizontalRowSection(
                                    title = "Recomendado para ti",
                                    subtitle = "Selección destacada multi-fuente en máxima calidad",
                                    items = state.recommendedItems,
                                    onOpenMedia = onOpenMedia,
                                    onSeeAll = { onSelectSortOrder(ExploreSortOrder.BEST) },
                                )
                            }
                        }

                        item(key = "explore-category-recs") {
                            ExploreCategoryRecommendationsSection(
                                selectedCategory = state.selectedRecCategory,
                                items = state.categoryRecItems,
                                isLoading = state.isLoadingCategoryRecs,
                                onSelectRecCategory = onSelectRecommendationCategory,
                                onSeeAllCategory = { onSelectCategory(state.selectedRecCategory) },
                                onOpenMedia = onOpenMedia,
                            )
                        }

                        state.categorySpotlights.forEach { spotlight ->
                            item(key = "explore-spotlight-${spotlight.category}") {
                                ExploreHorizontalRowSection(
                                    title = "Lo más visto en ${spotlight.category}",
                                    subtitle = "${spotlight.badge} · Pornhub, XVideos, Eporner y XNXX",
                                    items = spotlight.items,
                                    onOpenMedia = onOpenMedia,
                                    onSeeAll = { onSelectCategory(spotlight.category) },
                                )
                            }
                        }

                        if (state.topWeekItems.isNotEmpty()) {
                            item(key = "explore-top-week") {
                                ExploreHorizontalRowSection(
                                    title = "Top semanal",
                                    subtitle = "Tendencias más fuertes de la semana",
                                    items = state.topWeekItems,
                                    onOpenMedia = onOpenMedia,
                                    onSeeAll = { onSelectSortOrder(ExploreSortOrder.TOP_WEEK) },
                                )
                            }
                        }

                        if (state.mostViewedItems.isNotEmpty()) {
                            item(key = "explore-most-viewed") {
                                ExploreHorizontalRowSection(
                                    title = "Más vistos",
                                    subtitle = "Los videos más reproducidos ahora",
                                    items = state.mostViewedItems,
                                    onOpenMedia = onOpenMedia,
                                    onSeeAll = { onSelectSortOrder(ExploreSortOrder.MOST_VIEWED) },
                                )
                            }
                        }

                        if (state.bestOfBestItems.isNotEmpty()) {
                            item(key = "explore-best-of-best") {
                                ExploreHorizontalRowSection(
                                    title = "Lo mejor de lo mejor",
                                    subtitle = "Mayor valoración y calidad 4K / HD",
                                    items = state.bestOfBestItems,
                                    onOpenMedia = onOpenMedia,
                                    onSeeAll = { onSelectSortOrder(ExploreSortOrder.BEST) },
                                )
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = if (minCellWidth < 170.dp) 168.dp else 220.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            start = spacing.gutter,
                            end = spacing.gutter,
                            top = spacing.md,
                            bottom = spacing.xxl,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        items(
                            count = state.items.size,
                            key = { index -> state.items[index].id },
                        ) { index ->
                            val item = state.items[index]
                            ExploreVideoCard(
                                item = item,
                                onClick = { onOpenMedia(item.id) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (state.canLoadMore || state.isLoadingMore) {
                            item(
                                key = "explore-load-more",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = spacing.sm),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    HavenButton(
                                        text = if (state.isLoadingMore) "Cargando más..." else "Cargar más",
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
        }
    }
}

@Composable
private fun ExplorePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val focusTokens = HavenTheme.focus
    val spacing = HavenTheme.spacing
    val scale = 1f
    val shape = RoundedCornerShape(100.dp)
    val containerColor = if (selected) HavenColors.AccentPrimary else HavenColors.SurfaceBase
    val contentColor = if (selected) HavenColors.BgPrimary else HavenColors.TextPrimary
    val borderColor = when {
        focused -> HavenColors.AccentBright
        selected -> HavenColors.AccentPrimary
        else -> HavenColors.Border.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor, shape)
            .border(
                width = if (focused) focusTokens.borderWidth else focusTokens.idleBorderWidth,
                color = borderColor,
                shape = shape,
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
            .defaultMinSize(minHeight = 32.dp)
            .padding(horizontal = spacing.md, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExploreSearchingBadge(modifier: Modifier = Modifier) {
    val spacing = HavenTheme.spacing
    val shape = RoundedCornerShape(100.dp)
    Box(
        modifier = modifier
            .background(HavenColors.SurfaceAlt, shape)
            .border(
                width = 1.dp,
                color = HavenColors.AccentPrimary.copy(alpha = 0.55f),
                shape = shape,
            )
            .padding(horizontal = spacing.sm, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Buscando...",
            style = MaterialTheme.typography.labelMedium,
            color = HavenColors.AccentBright,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExploreFilterTab(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (active) HavenColors.AccentBright else HavenColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            painter = painterResource(DesignR.drawable.ic_haven_chevron_down),
            contentDescription = null,
            tint = if (active) HavenColors.AccentBright else HavenColors.TextSecondary,
            modifier = Modifier
                .padding(start = 3.dp)
                .size(14.dp),
        )
    }
}

@Composable
private fun ExploreHeroBanner(
    item: MediaItem,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val shape = RoundedCornerShape(18.dp)
    var previewPlaying by remember(item.id) { mutableStateOf(false) }
    var previewMuted by remember(item.id) { mutableStateOf(true) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(HavenImageDefaults.BackdropAspectRatio)
            .clip(shape)
            .background(HavenColors.SurfaceAlt, shape)
            .border(1.dp, HavenColors.Border.copy(alpha = 0.65f), shape)
            .clickable(onClick = onOpen),
    ) {
        HavenPosterImage(
            url = item.backdropUrl ?: item.posterUrl,
            contentDescription = item.title,
            aspectRatio = HavenImageDefaults.BackdropAspectRatio,
            modifier = Modifier.fillMaxSize(),
        )
        if (!item.previewUrl.isNullOrBlank()) {
            HavenInlineVideoPreview(
                previewUrl = item.previewUrl,
                active = true,
                muted = previewMuted,
                startDelayMs = 800L,
                onPlayingChanged = { previewPlaying = it },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to HavenColors.BgPrimary.copy(alpha = 0.18f),
                        0.45f to Color.Transparent,
                        0.75f to HavenColors.BgPrimary.copy(alpha = 0.76f),
                        1f to HavenColors.BgPrimary.copy(alpha = 0.96f),
                    ),
                ),
        )
        // Badges superiores: TOP #1 + proveedor + audio preview
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "TOP #1 HOY",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = HavenColors.BgPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(HavenColors.AccentBright)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            exploreProviderBadge(item.providerId)?.let { badge ->
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = HavenColors.TextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(HavenColors.BgPrimary.copy(alpha = 0.78f))
                        .border(1.dp, HavenColors.Border.copy(alpha = 0.65f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
        if (previewPlaying) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "VISTA PREVIA",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = HavenColors.AccentBright,
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(HavenColors.BgPrimary.copy(alpha = 0.78f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(HavenColors.BgPrimary.copy(alpha = 0.80f), CircleShape)
                        .border(1.dp, HavenColors.Border, CircleShape)
                        .clickable { previewMuted = !previewMuted },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_audio),
                        contentDescription = if (previewMuted) "Activar sonido" else "Silenciar",
                        tint = if (previewMuted) HavenColors.TextSecondary else HavenColors.AccentBright,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = HavenColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val meta = listOfNotNull(
                    item.overview?.takeIf { it.isNotBlank() },
                    item.rating?.let { "★ ${String.format(java.util.Locale.US, "%.1f", it)}" },
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium,
                        color = HavenColors.AccentBright,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(HavenColors.AccentPrimary)
                        .clickable(onClick = onOpen)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_play),
                        contentDescription = null,
                        tint = HavenColors.BgPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Ver ahora",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = HavenColors.BgPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreTop10Section(
    items: List<MediaItem>,
    onOpenMedia: (String) -> Unit,
) {
    val spacing = HavenTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Column(modifier = Modifier.padding(horizontal = spacing.gutter)) {
            Text(
                text = "Top 10 hoy",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = HavenColors.TextPrimary,
            )
            Text(
                text = "Los 10 títulos más populares del día en todos los proveedores",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(items.take(10), key = { _, it -> "top10-${it.id}" }) { idx, item ->
                val rank = idx + 1
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.width(236.dp),
                ) {
                    Text(
                        text = rank.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = if (rank >= 10) 44.sp else 54.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 52.sp,
                        ),
                        color = if (rank <= 3) HavenColors.AccentBright else HavenColors.Border,
                        modifier = Modifier.padding(end = 6.dp, bottom = 18.dp),
                    )
                    ExploreVideoCard(
                        item = item,
                        onClick = { onOpenMedia(item.id) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreCategoryRecommendationsSection(
    selectedCategory: String,
    items: List<MediaItem>,
    isLoading: Boolean,
    onSelectRecCategory: (String) -> Unit,
    onSeeAllCategory: () -> Unit,
    onOpenMedia: (String) -> Unit,
) {
    val spacing = HavenTheme.spacing
    val featuredCategories = remember {
        listOf("Latina", "4K", "Amateur", "MILF", "POV", "Hentai", "Tríos", "Mexicana", "Colombiana", "Cosplay", "Masajes")
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recomendado por categoría",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = HavenColors.TextPrimary,
                )
                Text(
                    text = "Explora lo mejor de $selectedCategory",
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.TextSecondary,
                )
            }
            Text(
                text = "Ver todo →",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = HavenColors.AccentBright,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSeeAllCategory)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(featuredCategories, key = { "rec-cat-$it" }) { cat ->
                ExplorePill(
                    text = cat,
                    selected = selectedCategory.equals(cat, ignoreCase = true),
                    onClick = { onSelectRecCategory(cat) },
                )
            }
        }

        if (isLoading && items.isEmpty()) {
            Text(
                text = "Buscando lo mejor en $selectedCategory...",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
                modifier = Modifier.padding(horizontal = spacing.gutter, vertical = spacing.sm),
            )
        } else if (items.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.gutter),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { "catrec-${selectedCategory}-${it.id}" }) { item ->
                    ExploreVideoCard(
                        item = item,
                        onClick = { onOpenMedia(item.id) },
                        modifier = Modifier.width(214.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreHorizontalRowSection(
    title: String,
    subtitle: String,
    items: List<MediaItem>,
    onOpenMedia: (String) -> Unit,
    onSeeAll: () -> Unit,
) {
    val spacing = HavenTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = HavenColors.TextPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.TextSecondary,
                )
            }
            Text(
                text = "Ver todo →",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = HavenColors.AccentBright,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { "row-${title}-${it.id}" }) { item ->
                ExploreVideoCard(
                    item = item,
                    onClick = { onOpenMedia(item.id) },
                    modifier = Modifier.width(214.dp),
                )
            }
        }
    }
}

/** Tarjeta 16:9 HD dedicada para Explorar: evita recortes verticales y muestra proveedor, rating y duración. */
@Composable
private fun ExploreVideoCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbShape = RoundedCornerShape(12.dp)
    HavenFocusableCard(
        onClick = onClick,
        shape = thumbShape,
        containerColor = Color.Transparent,
        focusPadding = 2.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(HavenImageDefaults.BackdropAspectRatio)
                    .clip(thumbShape)
                    .background(HavenColors.SurfaceAlt, thumbShape),
            ) {
                HavenPosterImage(
                    url = item.backdropUrl ?: item.posterUrl,
                    contentDescription = item.title,
                    aspectRatio = HavenImageDefaults.BackdropAspectRatio,
                    modifier = Modifier.fillMaxSize(),
                )
                exploreProviderBadge(item.providerId)?.let { badge ->
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = HavenColors.TextPrimary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(HavenColors.BgPrimary.copy(alpha = 0.80f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                item.rating?.let { rating ->
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(HavenColors.BgPrimary.copy(alpha = 0.82f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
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
                item.overview?.takeIf { it.isNotBlank() }?.let { duration ->
                    Text(
                        text = duration,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = HavenColors.TextPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(HavenColors.BgPrimary.copy(alpha = 0.84f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = HavenColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun ExploreTrendingCategoriesRail(
    categories: List<Pair<String, String>>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onOpenFullCategory: (String) -> Unit,
) {
    val spacing = HavenTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Column(modifier = Modifier.padding(horizontal = spacing.gutter)) {
            Text(
                text = "Categorías más vistas y buscadas",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = HavenColors.TextPrimary,
            )
            Text(
                text = "Toca una categoría para ver recomendaciones en alta calidad",
                style = MaterialTheme.typography.bodySmall,
                color = HavenColors.TextSecondary,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(categories, key = { "trend-cat-${it.first}" }) { (cat, badge) ->
                val isSelected = selectedCategory.equals(cat, ignoreCase = true)
                val shape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            if (isSelected) HavenColors.AccentPrimary.copy(alpha = 0.22f) else HavenColors.SurfaceAlt,
                            shape,
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) HavenColors.AccentBright else HavenColors.Border.copy(alpha = 0.6f),
                            shape = shape,
                        )
                        .clickable {
                            if (isSelected) onOpenFullCategory(cat) else onSelectCategory(cat)
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isSelected) HavenColors.AccentBright else HavenColors.TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = HavenColors.TextSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun exploreProviderBadge(providerId: String?): String? = when (providerId) {
    "explore_ph" -> "Pornhub"
    "explore_xv" -> "XVideos"
    "explore_xn" -> "XNXX"
    "explore_ep" -> "Eporner"
    else -> null
}
