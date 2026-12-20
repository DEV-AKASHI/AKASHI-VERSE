package com.akashiverse.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenTheme

/**
 * Interruptor de ajustes: título, descripción y un switch plano dibujado a mano.
 *
 * Se evita `Switch` de Material porque trae elevación y animación de color; aquí el
 * estado se comunica con dos superficies sólidas y el foco con el borde de acento que
 * ya garantiza [HavenFocusableCard]. Toda la fila es el objetivo de foco, así que en TV
 * basta con un D-Pad central para alternar.
 */
@Composable
fun HavenToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val spacing = HavenTheme.spacing

    HavenFocusableCard(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        containerColor = HavenColors.SurfaceBase,
        glassStyle = HavenGlassStyle.Panel,
        selected = checked,
        role = Role.Switch,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) HavenColors.TextPrimary else HavenColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = spacing.xxs),
                    )
                }
            }
            HavenSwitchGraphic(checked = checked, enabled = enabled)
        }
    }
}

/** Switch estático de 44 x 24 dp: pista y perilla, sin animación ni sombra. */
@Composable
private fun HavenSwitchGraphic(checked: Boolean, enabled: Boolean) {
    val trackShape = RoundedCornerShape(12.dp)
    val trackColor = when {
        !enabled -> HavenColors.SurfaceBase
        checked -> HavenColors.AccentPrimary
        else -> HavenColors.SurfaceHigh
    }
    val knobColor = when {
        !enabled -> HavenColors.Border
        checked -> HavenColors.BgPrimary
        else -> HavenColors.TextSecondary
    }

    Box(
        modifier = Modifier
            .width(44.dp)
            .height(24.dp)
            .clip(trackShape)
            .background(trackColor)
            .border(1.dp, HavenColors.Border, trackShape),
    ) {
        Box(
            modifier = Modifier
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(3.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(knobColor),
        )
    }
}
