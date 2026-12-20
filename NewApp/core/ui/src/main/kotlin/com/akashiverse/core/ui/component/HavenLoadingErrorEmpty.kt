package com.akashiverse.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.designsystem.R as DesignR

/** Estado de una superficie que aún no tiene contenido que pintar. */
sealed interface HavenPlaceholderState {
    /** Cargando. `message` es opcional: el indicador ya comunica. */
    data class Loading(val message: String? = null) : HavenPlaceholderState

    /** Sin resultados. El llamador aporta los textos: el módulo no hardcodea copy. */
    data class Empty(
        val title: String,
        val message: String? = null,
        val actionLabel: String? = null,
    ) : HavenPlaceholderState

    /** Fallo recuperable, normalmente de red o de proveedor. */
    data class Error(
        val message: String,
        val retryLabel: String,
    ) : HavenPlaceholderState
}

/**
 * Cargando / vacío / error en una sola pieza, para que las ocho pantallas no
 * inventen cada una su propio estado.
 *
 * Minimalismo: indicador de 2 dp, regla de acento de 2 dp y copy limitado a 480 dp
 * de ancho. Sin ilustraciones ni animaciones de entrada.
 */
@Composable
fun HavenLoadingErrorEmpty(
    state: HavenPlaceholderState,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onAction: (() -> Unit)? = null,
) {
    val spacing = HavenTheme.spacing

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.gutter, vertical = spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (state) {
            is HavenPlaceholderState.Loading -> {
                Icon(
                    painterResource(DesignR.drawable.ic_haven_logo),
                    contentDescription = "Cargando",
                    tint = HavenColors.AccentBright,
                    modifier = Modifier.size(36.dp),
                )
                if (state.message != null) {
                    PlaceholderText(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HavenColors.TextSecondary,
                        modifier = Modifier.padding(top = spacing.lg),
                    )
                }
            }

            is HavenPlaceholderState.Empty -> {
                PlaceholderIcon(HavenColors.AccentBright)
                PlaceholderText(
                    text = state.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = HavenColors.TextPrimary,
                    modifier = Modifier.padding(top = spacing.lg),
                )
                if (state.message != null) {
                    PlaceholderText(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HavenColors.TextSecondary,
                        modifier = Modifier.padding(top = spacing.sm),
                    )
                }
                if (state.actionLabel != null && onAction != null) {
                    HavenButton(
                        text = state.actionLabel,
                        onClick = onAction,
                        variant = HavenButtonVariant.Secondary,
                        modifier = Modifier.padding(top = spacing.lg),
                    )
                }
            }

            is HavenPlaceholderState.Error -> {
                // El texto va en secundario (7.0:1) y el rojo solo marca el estado:
                // el rojo llega justo a 4.7:1, poco margen para líneas largas.
                PlaceholderIcon(HavenColors.StatusError)
                PlaceholderText(text = state.message, style = MaterialTheme.typography.bodyLarge,
                    color = HavenColors.TextSecondary, modifier = Modifier.padding(top = spacing.lg))
                HavenButton(
                    text = state.retryLabel,
                    onClick = onRetry ?: {},
                    variant = HavenButtonVariant.Secondary,
                    enabled = onRetry != null,
                    modifier = Modifier.padding(top = spacing.lg),
                )
            }
        }
    }
}

@Composable
private fun PlaceholderText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = style,
        color = color,
        textAlign = TextAlign.Center,
        modifier = modifier.widthIn(max = 480.dp),
    )
}

@Composable
private fun PlaceholderIcon(tint: Color) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .havenGlass(
                shape = androidx.compose.foundation.shape.CircleShape,
                tint = HavenColors.SurfaceAlt,
                style = com.akashiverse.core.designsystem.theme.HavenGlassStyle.Chrome,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(DesignR.drawable.ic_haven_info), contentDescription = null,
            tint = tint, modifier = Modifier.size(28.dp))
    }
}
