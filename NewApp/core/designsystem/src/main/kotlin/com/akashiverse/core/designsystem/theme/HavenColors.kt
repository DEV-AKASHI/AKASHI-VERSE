package com.akashiverse.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Tokens de color de HAVEN.
 *
 * Es la única fuente de verdad para color: ninguna pantalla, componente o
 * recurso debe declarar un literal. `res/values/haven_colors.xml` es el espejo
 * en XML que consumen los `VectorDrawable`; ambos archivos se mantienen a mano.
 *
 * Contraste sobre [BgPrimary]: [TextPrimary] 17.0:1, [TextSecondary] 7.0:1 y
 * [AccentPrimary] 7.3:1. [Border] queda en 2.35:1, por eso se usa solo para
 * bordes y divisores, nunca para texto.
 */
object HavenColors {
    /** Fondo principal cinemático obsidiana profundo (estilo Netflix / HBO Max). */
    val BgPrimary = Color(0xFF080C14)

    /** Superficie base en capas: barra inferior, riel lateral, paneles. */
    val SurfaceBase = Color(0xFF101726)

    /** Superficie elevada de tarjetas, pósters y hubs (estilo Disney+ / Max). */
    val SurfaceAlt = Color(0xFF172136)

    /** Superficie alta para pills interactivos, controles y estados activos. */
    val SurfaceHigh = Color(0xFF22304A)

    /** Bordes sutiles atmosféricos y divisores (no usar para texto). */
    val Border = Color(0xFF2D3F5E)

    /** Acento principal cian eléctrico HAVEN: CTAs, foco y marca. */
    val AccentPrimary = Color(0xFF06B6D4)

    /** Variación neón de alta luminancia para foco D-Pad, badges e íconos activos. */
    val AccentBright = Color(0xFF00E5FF)

    /** Texto principal blanco cine. */
    val TextPrimary = Color(0xFFF8FAFC)
    /** Alternative caption foreground, bright enough on dark subtitle backgrounds. */
    val SubtitleYellow = Color(0xFFFFEB8A)

    /** Texto secundario plata fría para metadatos. */
    val TextSecondary = Color(0xFF94A3B8)

    /** Estado de éxito / en vivo. */
    val StatusSuccess = Color(0xFF10B981)

    /** Estado de error. */
    val StatusError = Color(0xFFEF4444)

    /** Estado de advertencia / estrellas de rating. */
    val StatusWarning = Color(0xFFF59E0B)

    /** Tintes atmosféricos estáticos del lienzo y reflejos del cristal líquido (sin blur). */
    val GlassAmbientCyan = Color(0xFF0A4D68)
    val GlassAmbientSapphire = Color(0xFF152A4E)
    val GlassAmbientTeal = Color(0xFF083A52)
    val GlassHighlight = Color(0xFFE6F8FF)
    /** Original profile artwork palette; kept here with the rest of the brand tokens. */
    val AvatarViolet = Color(0xFFA78BFA)
    val AvatarRose = Color(0xFFFB7185)
    val AvatarIce = Color(0xFFBAE6FD)
    val QrPaper = Color(0xFFFFFFFF)
}
