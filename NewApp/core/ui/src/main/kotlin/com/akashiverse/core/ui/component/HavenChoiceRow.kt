package com.akashiverse.core.ui.component

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenTheme

/** A complete choice list with current value and focus restored to its trigger on TV. */
@Composable
fun HavenChoiceRow(
    title: String,
    value: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    var wasOpened by remember { mutableStateOf(false) }
    val triggerFocus = remember { FocusRequester() }
    val optionFocus = remember { FocusRequester() }
    val tv = HavenTheme.spacing.gutter >= 40.dp
    val inputModeManager = LocalInputModeManager.current
    LaunchedEffect(open) {
        if (!open && wasOpened && tv) {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            withFrameNanos { }
            runCatching { triggerFocus.requestFocus() }
        }
    }
    HavenListRow(
        title = title, subtitle = value,
        onClick = {
            if (tv) inputModeManager.requestInputMode(InputMode.Keyboard)
            wasOpened = true
            open = true
        },
        modifier = modifier.fillMaxWidth().focusRequester(triggerFocus).semantics { stateDescription = value },
        trailing = { Icon(painterResource(DesignR.drawable.ic_haven_chevron_right), null,
            tint = HavenColors.TextSecondary, modifier = Modifier.size(20.dp)) },
    )
    if (open) {
        val initialIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = (initialIndex - 2).coerceAtLeast(0))
        AlertDialog(
            onDismissRequest = { open = false },
            modifier = Modifier.havenGlass(
                shape = MaterialTheme.shapes.extraLarge,
                tint = HavenColors.SurfaceBase,
                style = HavenGlassStyle.Overlay,
            ),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            tonalElevation = 0.dp,
            titleContentColor = HavenColors.TextPrimary,
            title = { Text(title, style = MaterialTheme.typography.titleLarge) },
            text = {
                val dialogInputMode = LocalInputModeManager.current
                LaunchedEffect(Unit) {
                    if (tv && options.isNotEmpty()) {
                        dialogInputMode.requestInputMode(InputMode.Keyboard)
                        withFrameNanos { }
                        runCatching { optionFocus.requestFocus() }
                    }
                }
                LazyColumn(state = listState, modifier = Modifier.heightIn(max = 360.dp).focusGroup(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(options.size) { index ->
                        val active = index == selectedIndex
                        HavenFocusableCard(
                            onClick = { onSelect(index); open = false }, role = Role.RadioButton,
                            modifier = Modifier.fillMaxWidth().semantics { selected = active }
                                .then(if (index == initialIndex) Modifier.focusRequester(optionFocus) else Modifier),
                            containerColor = if (active) HavenColors.SurfaceHigh else androidx.compose.ui.graphics.Color.Transparent,
                            glassStyle = HavenGlassStyle.Control,
                            selected = active,
                            focusPadding = 2.dp,
                        ) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Canvas(Modifier.size(22.dp)) {
                                    val tint = if (active) HavenColors.AccentBright else HavenColors.TextSecondary
                                    drawCircle(tint, radius = size.minDimension / 2 - 2.dp.toPx(), style = Stroke(2.dp.toPx()))
                                    if (active) drawCircle(tint, radius = size.minDimension / 4)
                                }
                                Text(options[index], color = if (active) HavenColors.TextPrimary else HavenColors.TextPrimary.copy(alpha = 0.90f),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = { HavenButton("Cerrar", { open = false }, variant = HavenButtonVariant.Ghost) },
        )
    }
}
