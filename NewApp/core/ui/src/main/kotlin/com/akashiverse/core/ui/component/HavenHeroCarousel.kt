package com.akashiverse.core.ui.component

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme

/** Manual hero selector. Legacy timing parameters remain source compatible and are ignored. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun <T> HavenHeroCarousel(
    items: List<T>,
    modifier: Modifier = Modifier,
    maxItems: Int = 5,
    autoAdvanceMillis: Long = 7_000L,
    transitionMillis: Int = 600,
    showIndicator: Boolean = true,
    onClick: ((T) -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    val slides = remember(items, maxItems) { items.take(maxItems) }
    if (slides.isEmpty()) return

    val spacing = HavenTheme.spacing
    var page by rememberSaveable { mutableIntStateOf(0) }
    val current = page.coerceIn(0, slides.lastIndex)

    Box(modifier = modifier.focusGroup()) {
        val index = current
        val item = slides[index]
        androidx.compose.runtime.key(index, item) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (onClick != null) Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onClick(item) },
                        ) else Modifier),
                ) {
                    content(item)
                }
        }

        if (showIndicator && slides.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.gutter),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                slides.indices.forEach { index ->
                    val active = index == current
                    val dotInteraction = remember { MutableInteractionSource() }
                    val dotFocused by dotInteraction.collectIsFocusedAsState()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .border(if (dotFocused) HavenTheme.focus.borderWidth else 0.dp,
                                if (dotFocused) HavenColors.AccentBright else androidx.compose.ui.graphics.Color.Transparent,
                                RoundedCornerShape(12.dp))
                            .semantics {
                                contentDescription = "Destacado ${index + 1} de ${slides.size}"
                                selected = active
                            }
                            .clickable(interactionSource = dotInteraction, indication = null, role = Role.Tab) { page = index },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier
                            .width(if (active) 24.dp else 6.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (active) HavenColors.AccentBright else HavenColors.TextSecondary.copy(alpha = 0.4f)))
                    }
                }
            }
        }
    }
}
