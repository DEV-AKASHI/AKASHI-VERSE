package com.akashiverse.core.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens

/** Shared glass card: one focus target, an immediate cyan border and no scaling. */
@Composable
fun HavenFocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = HavenGlassTokens.ControlShape,
    containerColor: Color = HavenColors.SurfaceBase,
    focusPadding: Dp = 4.dp,
    role: Role = Role.Button,
    glassStyle: HavenGlassStyle = HavenGlassStyle.Panel,
    selected: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale = rememberHavenFocusScale(interactionSource)

    Box(
        modifier = modifier
            .padding(focusPadding)
            .havenFocusScale(scale)
            .alpha(if (enabled) 1f else 0.45f)
            .havenGlass(
                shape = shape,
                tint = containerColor,
                focused = focused,
                style = glassStyle,
                selected = selected,
            )
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .semantics { this.role = role },
        content = content,
    )
}
