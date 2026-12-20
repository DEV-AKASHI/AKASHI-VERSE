package com.akashiverse.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme

/**
 * Fila horizontal de catálogo: título de sección con indicador "Ver más" + `LazyRow`.
 *
 * Estilo inspirado en Netflix: el título de sección es prominente y acompañado de
 * una flecha sutil que sugiere navegación. Cada elemento se envuelve en [HavenFocusableCard],
 * así que el foco de D-Pad (borde de acento + escala) es idéntico en toda la app.
 *
 * La separación entre filas la decide quien compone (por ejemplo
 * `Arrangement.spacedBy(HavenTheme.spacing.xl)`), no la fila.
 */
@Composable
fun <T> HavenContentRow(
    title: String?,
    items: List<T>,
    modifier: Modifier = Modifier,
    itemKey: ((T) -> Any)? = null,
    onItemClick: (T) -> Unit,
    onSeeAll: (() -> Unit)? = null,
    onItemFocused: ((T) -> Unit)? = null,
    itemContent: @Composable (T) -> Unit,
) {
    val spacing = HavenTheme.spacing
    val isTv = spacing.gutter >= 40.dp

    Column(modifier = modifier) {
        if (title != null) {
            Row(
                modifier = Modifier.padding(
                    start = spacing.gutter,
                    end = spacing.gutter,
                    bottom = spacing.sm,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = title,
                    style = if (isTv) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    color = HavenColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                // En TV «Ver más» va al final de la fila para que Arriba/Abajo salte siempre limpio entre filas de pósters.
                if (!isTv && onSeeAll != null && items.size > 3) {
                    HavenButton(
                        text = "Ver más",
                        onClick = onSeeAll,
                        variant = HavenButtonVariant.Ghost,
                    )
                }
            }
        }
        LazyRow(
            modifier = Modifier.focusRestorer().focusGroup(),
            contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            items(
                count = items.size,
                key = { index -> itemKey?.invoke(items[index]) ?: index },
            ) { index ->
                val item = items[index]
                HavenFocusableCard(onClick = { onItemClick(item) },
                    modifier = Modifier.onFocusChanged { if (it.isFocused) onItemFocused?.invoke(item) }) {
                    itemContent(item)
                }
            }
            if (isTv && onSeeAll != null && items.size > 3) {
                item(key = "see-all-${title.orEmpty()}") {
                    HavenFocusableCard(
                        onClick = onSeeAll,
                        modifier = Modifier.width(136.dp).height(112.dp),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(112.dp).padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Ver más ›",
                                style = MaterialTheme.typography.titleSmall,
                                color = HavenColors.AccentBright,
                            )
                        }
                    }
                }
            }
        }
    }
}
