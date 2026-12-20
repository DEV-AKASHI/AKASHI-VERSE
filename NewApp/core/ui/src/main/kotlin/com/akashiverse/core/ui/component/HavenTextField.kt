package com.akashiverse.core.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme

/**
 * Campo de texto plano de HAVEN.
 *
 * No usa `OutlinedTextField` de Material para mantener el mismo lenguaje que el resto de la app:
 * superficie sólida, borde de 1 dp en reposo y 2 dp de acento al enfocar. Funciona igual con
 * teclado en pantalla (móvil) y con el IME del televisor: el foco D-Pad cambia el borde, no la
 * elevación.
 */
@Composable
fun HavenTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    minHeight: Int = 48,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val spacing = HavenTheme.spacing
    val shape = HavenGlassTokens.ControlShape

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = minHeight.coerceAtLeast(48).dp)
            .havenGlass(
                shape = shape,
                tint = HavenColors.SurfaceBase,
                focused = focused,
                style = HavenGlassStyle.Control,
            )
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        enabled = enabled,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = HavenColors.TextPrimary),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(HavenColors.AccentPrimary),
        decorationBox = { innerTextField ->
            Column {
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = HavenColors.TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = HavenColors.TextSecondary,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                    if (trailing != null) {
                        Spacer(modifier = Modifier.height(0.dp))
                        trailing()
                    }
                }
            }
        },
    )
}
