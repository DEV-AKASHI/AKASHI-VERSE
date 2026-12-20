package com.akashiverse.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenTheme

/**
 * Fila de lista: imagen o icono opcional, título, subtítulo y contenido de cierre.
 *
 * Se usa en Mi lista, historial, episodios y canales de TV en vivo. El foco lo pone
 * [HavenFocusableCard]; `selected` marca el elemento activo (por ejemplo el canal en
 * emisión) con una superficie más alta y el título en acento, nunca con sombra.
 *
 * [trailing] es solo presentación: no debe contener botones enfocables. Las acciones
 * de fila van fuera de esta tarjeta para que el D-Pad no anide dos focos.
 */
@Composable
fun HavenListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val spacing = HavenTheme.spacing

    HavenFocusableCard(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        containerColor = if (selected) HavenColors.SurfaceHigh else HavenColors.SurfaceBase,
        glassStyle = HavenGlassStyle.Panel,
        selected = selected,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            if (leading != null) {
                leading()
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) HavenColors.AccentPrimary else HavenColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = spacing.xxs),
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
    }
}
