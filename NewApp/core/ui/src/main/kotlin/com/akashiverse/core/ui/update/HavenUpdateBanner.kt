package com.akashiverse.core.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.havenGlass

/**
 * Aviso discreto de actualización disponible desde GitHub Releases.
 * Cristal estático, cero animaciones y objetivos accesibles para tacto y D-Pad.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HavenUpdateBanner(
    versionName: String,
    onOpenUpdates: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .havenGlass(
                shape = HavenGlassTokens.PanelShape,
                tint = HavenColors.SurfaceBase,
                selected = true,
                style = HavenGlassStyle.Overlay,
            )
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Nueva versión disponible · v$versionName",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = HavenColors.AccentBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Actualiza desde GitHub Releases conservando tus datos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = HavenColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            HavenButton(
                text = "Actualizar",
                onClick = onOpenUpdates,
                variant = HavenButtonVariant.Primary,
            )
            HavenButton(
                text = "Más tarde",
                onClick = onDismiss,
                variant = HavenButtonVariant.Ghost,
            )
        }
    }
}
