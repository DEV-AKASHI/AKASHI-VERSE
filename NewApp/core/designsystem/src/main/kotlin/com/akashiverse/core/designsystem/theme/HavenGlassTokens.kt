package com.akashiverse.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Semantic tiers for HAVEN's static liquid glass material. */
enum class HavenGlassStyle {
    /** Floating navigation chrome: top capsule, bottom dock, TV rail, player bar. */
    Chrome,
    /** Bento tiles, grouped content surfaces, list items, and featured cards. */
    Panel,
    /** Interactive pills, filter chips, buttons, and text fields. */
    Control,
    /** High-contrast translucent dialogs, sheets, and player settings modals. */
    Overlay,
}

/**
 * Static liquid glass tokens: translucent tinted layers, soft top specular sheen,
 * bottom internal cyan bounce, and directional beveled glass rims.
 * Zero live blur, zero RenderEffect, zero animated sheen.
 */
object HavenGlassTokens {
    val HeroShape = RoundedCornerShape(24.dp)
    val ChromeShape = RoundedCornerShape(26.dp)
    val PanelShape = RoundedCornerShape(20.dp)
    val ControlShape = RoundedCornerShape(14.dp)
    val PillShape = RoundedCornerShape(50)

    val EdgeWidth = 1.25.dp
    val FocusWidth = 2.dp

    // Translucent tinted body alphas per tier (calibrated for >= 10:1 primary text contrast).
    const val ChromeTopAlpha = 0.72f
    const val ChromeBottomAlpha = 0.58f
    const val PanelTopAlpha = 0.66f
    const val PanelBottomAlpha = 0.50f
    const val ControlTopAlpha = 0.74f
    const val ControlBottomAlpha = 0.58f
    const val OverlayTopAlpha = 0.88f
    const val OverlayBottomAlpha = 0.80f

    // Specular reflection strengths (upper glass highlight & catchlight).
    const val ChromeSpecularTop = 0.18f
    const val PanelSpecularTop = 0.14f
    const val ControlSpecularTop = 0.15f
    const val OverlaySpecularTop = 0.14f

    // Directional beveled rim colors (top-left bright ice -> cyan refraction -> deep edge -> subtle bottom-right glint).
    val EdgeLightChrome = HavenColors.GlassHighlight.copy(alpha = 0.50f)
    val EdgeLight = HavenColors.GlassHighlight.copy(alpha = 0.38f)
    val EdgeMiddle = HavenColors.AccentBright.copy(alpha = 0.24f)
    val EdgeShadow = HavenColors.Border.copy(alpha = 0.34f)
    val EdgeDark = HavenColors.GlassHighlight.copy(alpha = 0.14f)

    // Selected/active liquid cyan rim & fill tint.
    val SelectedEdgeLight = HavenColors.AccentBright.copy(alpha = 0.72f)
    val SelectedEdgeMid = HavenColors.AccentPrimary.copy(alpha = 0.38f)
    val SelectedEdgeDark = HavenColors.GlassHighlight.copy(alpha = 0.22f)
    val SelectedTint = HavenColors.AccentPrimary.copy(alpha = 0.20f)
    val FocusTopGlow = HavenColors.AccentBright.copy(alpha = 0.16f)

    // Static ambient backdrop light pools (drawn once behind translucent glass).
    val BackdropCyan = HavenColors.GlassAmbientCyan.copy(alpha = 0.34f)
    val BackdropCyanMid = HavenColors.GlassAmbientCyan.copy(alpha = 0.12f)
    val BackdropSapphire = HavenColors.GlassAmbientSapphire.copy(alpha = 0.42f)
    val BackdropSapphireMid = HavenColors.GlassAmbientSapphire.copy(alpha = 0.16f)
    val BackdropTeal = HavenColors.GlassAmbientTeal.copy(alpha = 0.28f)
}
