package com.akashiverse.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenTheme

/**
 * Cuadrícula vertical de catálogo, con las mismas garantías de foco que [HavenContentRow]:
 * cada celda va dentro de [HavenFocusableCard], así que el D-Pad no necesita lógica extra.
 *
 * `GridCells.Adaptive` mantiene el póster legible tanto en un teléfono como en un televisor,
 * sin clases de tamaño ni ramas por dispositivo.
 */
@Composable
fun <T> HavenContentGrid(
    items: List<T>,
    onItemClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = 132.dp,
    itemKey: ((T) -> Any)? = null,
    contentPadding: PaddingValues? = null,
    itemContent: @Composable (T) -> Unit,
) {
    val spacing = HavenTheme.spacing

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = minCellWidth),
        modifier = modifier,
        contentPadding = contentPadding ?: PaddingValues(
            start = spacing.gutter,
            end = spacing.gutter,
            top = spacing.md,
            bottom = spacing.xxl,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        items(
            count = items.size,
            key = { index -> itemKey?.invoke(items[index]) ?: index },
        ) { index ->
            val item = items[index]
            HavenFocusableCard(onClick = { onItemClick(item) }) {
                itemContent(item)
            }
        }
    }
}
