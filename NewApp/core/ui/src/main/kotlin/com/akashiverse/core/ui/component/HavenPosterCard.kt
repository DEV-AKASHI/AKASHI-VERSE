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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors

/**
 * Contenido visual de una tarjeta de catálogo: póster + overlays + título + metadato.
 *
 * Estilo inspirado en Netflix/HBO Max: el póster es la superficie principal sin
 * contenedor visible. Los badges (rating, tipo) flotan sobre la imagen con un
 * gradiente inferior sutil para legibilidad. El título y subtítulo aparecen debajo
 * con jerarquía clara.
 *
 * Es la parte no enfocable, pensada para ir dentro de [HavenContentRow] o
 * [HavenContentGrid], que ya envuelven cada celda en [HavenFocusableCard]. Si se
 * necesita la tarjeta con foco propio (por ejemplo en una `LazyColumn` suelta), usar
 * [HavenPosterCard].
 *
 * Recibe cadenas, no `MediaItem`, para que `core:ui` siga sin depender del modelo de
 * dominio: la feature decide qué texto mostrar.
 */
@Composable
fun HavenPosterContent(
    title: String,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    aspectRatio: Float = HavenImageDefaults.PosterAspectRatio,
    badge: String? = null,
    rating: Double? = null,
) {
    val posterShape = MaterialTheme.shapes.large
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .clip(posterShape),
        ) {
            HavenPosterImage(
                url = posterUrl,
                contentDescription = title,
                aspectRatio = aspectRatio,
            )

            // Gradiente inferior sutil para legibilidad de overlays
            if (badge != null || rating != null) Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                HavenColors.BgPrimary.copy(alpha = 0.35f),
                            ),
                        ),
                    ),
            )

            // Badge superior izquierdo (ranking #1..#10, año, "Nuevo", etc.)
            if (badge != null) {
                val isRank = badge.startsWith("#")
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isRank) HavenColors.BgPrimary else HavenColors.TextPrimary,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (isRank) HavenColors.AccentBright else HavenColors.SurfaceBase.copy(alpha = 0.88f))
                        .border(
                            width = 1.dp,
                            color = if (isRank) HavenColors.AccentBright else HavenColors.AccentPrimary.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(5.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            // Rating en la esquina superior derecha
            if (rating != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(HavenColors.BgPrimary.copy(alpha = 0.85f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_star),
                        contentDescription = null,
                        tint = HavenColors.StatusWarning,
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = String.format("%.1f", rating),
                        style = MaterialTheme.typography.labelSmall,
                        color = HavenColors.StatusWarning,
                    )
                }
            }
        }

        // Título con mejor jerarquía (siempre reserva 2 líneas para uniformidad de tamaño)
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = HavenColors.TextPrimary,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp),
        )

        // Subtítulo (siempre reserva 1 línea para igualdad de alturas en filas y cuadrículas)
        Text(
            text = subtitle.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = HavenColors.TextSecondary,
            minLines = 1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 4.dp),
        )
    }
}

/**
 * Tarjeta de catálogo con foco propio: [HavenPosterContent] dentro de [HavenFocusableCard].
 *
 * El foco, el recorte y la reserva de escala los pone el contenedor compartido, así que
 * el D-Pad se comporta igual en toda la app.
 */
@Composable
fun HavenPosterCard(
    title: String,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    aspectRatio: Float = HavenImageDefaults.PosterAspectRatio,
    badge: String? = null,
    rating: Double? = null,
    enabled: Boolean = true,
) {
    HavenFocusableCard(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    ) {
        HavenPosterContent(
            title = title,
            posterUrl = posterUrl,
            subtitle = subtitle,
            aspectRatio = aspectRatio,
            badge = badge,
            rating = rating,
        )
    }
}
