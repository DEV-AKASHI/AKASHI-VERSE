package com.akashiverse.feature.favorites.presentation.common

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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.FavoriteKind
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenChoiceRow
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenListRow
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterImage

/**
 * «Mi lista» compartida: filas con póster, filtros en pills compactas compatibles con D-Pad
 * y acción de quitar fuera de la tarjeta enfocable, para no anidar focos en TV.
 */
@Composable
fun FavoritesContent(
    state: FavoritesUiState,
    onOpen: (Favorite) -> Unit,
    onRemove: (String) -> Unit,
    onAssignCollection: (Favorite, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing

    when {
        state.isLoading -> HavenLoadingErrorEmpty(
            state = HavenPlaceholderState.Loading(),
            modifier = modifier,
        )

        state.isEmpty -> HavenLoadingErrorEmpty(
            state = HavenPlaceholderState.Empty(
                title = "Mi lista está vacía",
                message = "Guarda películas, series o canales desde su detalle.",
            ),
            modifier = modifier,
        )

        else -> {
            var selectedType by rememberSaveable { mutableStateOf<MediaType?>(null) }
            var selectedCollection by rememberSaveable { mutableStateOf<String?>(null) }
            val filteredFavorites = remember(state.favorites, selectedType, selectedCollection) {
                state.favorites.filter { fav ->
                    val kindOk = selectedType == null || fav.libraryType() == selectedType
                    val colOk = selectedCollection == null ||
                        (fav.group?.takeIf { it.isNotBlank() } ?: "Favoritos").equals(selectedCollection, ignoreCase = true)
                    kindOk && colOk
                }
            }

            Column(modifier = modifier.fillMaxSize()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item(key = "kind-all") {
                        FilterPill(
                            label = "Todos (${state.favorites.size})",
                            isSelected = selectedType == null,
                            onClick = { selectedType = null },
                        )
                    }
                    items(listOf(MediaType.MOVIE to "Películas", MediaType.SERIES to "Series",
                        MediaType.ANIME to "Anime", MediaType.LIVE to "Canales"), key = { it.first.name }) { (type, label) ->
                        FilterPill(label, isSelected = selectedType == type,
                            onClick = { selectedType = if (selectedType == type) null else type })
                    }
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xxs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item(key = "col-all") {
                        FilterPill(
                            label = "Todas las colecciones",
                            isSelected = selectedCollection == null,
                            onClick = { selectedCollection = null },
                        )
                    }
                    items(FavoritesViewModel.PERSONAL_COLLECTIONS, key = { "col-$it" }) { col ->
                        FilterPill(
                            label = col,
                            isSelected = selectedCollection == col,
                            onClick = { selectedCollection = if (selectedCollection == col) null else col },
                        )
                    }
                }

                if (filteredFavorites.isEmpty()) {
                    HavenLoadingErrorEmpty(
                        state = HavenPlaceholderState.Empty(
                            title = "Sin elementos en este filtro",
                            message = "Prueba otra categoría o limpia los filtros activos.",
                            actionLabel = "Ver todos",
                        ),
                        onAction = {
                            selectedType = null
                            selectedCollection = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            start = spacing.gutter,
                            end = spacing.gutter,
                            top = spacing.sm,
                            bottom = spacing.xxl,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        items(filteredFavorites, key = { it.id }) { favorite ->
                            val currentCol = favorite.group?.takeIf { it.isNotBlank() } ?: "Favoritos"
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                HavenListRow(
                                    title = favorite.title,
                                    subtitle = "${when (favorite.libraryType()) {
                                        MediaType.MOVIE -> "Película"; MediaType.SERIES -> "Serie"; MediaType.ANIME -> "Anime"
                                        MediaType.LIVE -> "Canal"; else -> "Contenido" }} · $currentCol",
                                    onClick = { onOpen(favorite) },
                                    modifier = Modifier.fillMaxWidth(),
                                    leading = {
                                        HavenPosterImage(
                                            url = favorite.imageUrl,
                                            contentDescription = favorite.title,
                                            modifier = Modifier.width(if (spacing.gutter >= 40.dp) 80.dp else 64.dp),
                                        )
                                    },
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically) {
                                HavenChoiceRow("Colección", currentCol, FavoritesViewModel.PERSONAL_COLLECTIONS,
                                    FavoritesViewModel.PERSONAL_COLLECTIONS.indexOf(currentCol),
                                    onSelect = { onAssignCollection(favorite, FavoritesViewModel.PERSONAL_COLLECTIONS[it]) },
                                    modifier = Modifier.weight(1f))
                                HavenButton(
                                    text = "Quitar",
                                    onClick = { onRemove(favorite.id) },
                                    variant = HavenButtonVariant.Ghost,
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
private fun FilterPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val pillShape = HavenGlassTokens.PillShape
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val containerColor = if (isSelected) HavenColors.SurfaceHigh else HavenColors.SurfaceBase
    val textColor = if (isSelected) HavenColors.AccentBright else HavenColors.TextPrimary

    Box(
        modifier = modifier
            .padding(vertical = spacing.xxs)
            .havenGlass(
                shape = pillShape,
                tint = containerColor,
                focused = focused,
                style = HavenGlassStyle.Control,
                selected = isSelected,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                selected = isSelected
            }
            .padding(horizontal = spacing.md, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
