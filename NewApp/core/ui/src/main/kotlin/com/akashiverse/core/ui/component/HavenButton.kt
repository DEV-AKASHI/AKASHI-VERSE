package com.akashiverse.core.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens

/** Jerarquía de botones. Primario para la acción principal, secundario para el resto. */
enum class HavenButtonVariant {
    /** Cian sólido con texto oscuro: la acción principal. */
    Primary,

    /** Superficie alta, texto claro. */
    Secondary,

    /** Sin relleno: solo borde, para acciones terciarias. */
    Ghost,
}

/**
 * Botón plano de HAVEN, con foco de D-Pad propio (borde de acento est?tico).
 *
 * No usa `Button` de Material 3 porque su indicación de foco es una elevación
 * tenue, prohibida por las reglas de rendimiento de TV. Aquí el foco es borde
 * sólido, igual que en las tarjetas, para que toda la app se sienta igual.
 *
 * Texto claro sobre el acento daría 2.4:1; por eso el contenido del primario es
 * [HavenColors.BgPrimary] (7.3:1).
 */
@Composable
fun HavenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: HavenButtonVariant = HavenButtonVariant.Primary,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale = rememberHavenFocusScale(interactionSource)
    val shape = HavenGlassTokens.ControlShape

    val container = when (variant) {
        HavenButtonVariant.Primary -> HavenColors.AccentPrimary
        HavenButtonVariant.Secondary -> HavenColors.SurfaceHigh
        HavenButtonVariant.Ghost -> HavenColors.SurfaceBase.copy(alpha = 0.52f)
    }.let { if (enabled) it else it.copy(alpha = 0.38f) }
    val content = when (variant) {
        HavenButtonVariant.Primary -> HavenColors.BgPrimary
        HavenButtonVariant.Secondary -> HavenColors.TextPrimary
        HavenButtonVariant.Ghost -> HavenColors.TextPrimary.copy(alpha = 0.88f)
    }

    Row(
        modifier = modifier
            .havenFocusScale(scale)
            .havenGlass(
                shape = shape,
                tint = container,
                focused = focused,
                style = HavenGlassStyle.Control,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .semantics { role = Role.Button }
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) content else content.copy(alpha = 0.38f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
