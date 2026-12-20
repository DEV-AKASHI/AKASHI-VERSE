package com.akashiverse.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * Ritmo de espaciado. `app-tv` lo sustituye por [Tv]: 48 dp de margen lateral
 * absorben el overscan del televisor y el riel de navegación se dibuja encima.
 */
@Immutable
data class HavenSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 48.dp,
    /** Margen lateral del contenido contra el borde de pantalla. */
    val gutter: Dp = 16.dp,
) {
    companion object {
        /**
         * Escala de 10 pies: 48 dp de margen lateral absorben el overscan del
         * televisor. El riel de navegación es overlay, así que no reserva ancho
         * de forma permanente; si se expande, se dibuja encima del contenido.
         */
        val Tv = HavenSpacing(xl = 28.dp, xxl = 40.dp, gutter = 48.dp)
    }
}

/** Instant D-Pad border. Legacy scale/duration tokens default to static values. */
@Immutable
data class HavenFocusTokens(
    /** Borde de foco: acento sólido de 2 dp. */
    val borderWidth: Dp = 2.dp,
    /** Borde en reposo, solo para que la tarjeta no "salte" al enfocarse. */
    val idleBorderWidth: Dp = 1.dp,
    /** Compatibility token: no scale by default. */
    val focusedScale: Float = 1f,
    /** Duración del único movimiento permitido en foco. */
    val durationMillis: Int = 0,
)

private val LocalHavenSpacing = staticCompositionLocalOf { HavenSpacing() }
private val LocalHavenFocus = staticCompositionLocalOf { HavenFocusTokens() }
private val LocalHavenReduceMotion = staticCompositionLocalOf { true }
val LocalHavenMinimalistTv = staticCompositionLocalOf { false }

/**
 * Formas compartidas: esquinas discretas en controles y radios más amplios en
 * tarjetas y paneles para mantener la identidad cinematográfica.
 */
private val HavenShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * Material 3 en oscuro, mapeado uno a uno desde [HavenColors].
 *
 * `onPrimary` es [HavenColors.BgPrimary] a propósito: texto claro sobre el
 * acento cian daría 2.4:1, mientras que el fondo oscuro llega a 7.3:1.
 */
private val HavenColorScheme = darkColorScheme(
    primary = HavenColors.AccentPrimary,
    onPrimary = HavenColors.BgPrimary,
    primaryContainer = HavenColors.SurfaceHigh,
    onPrimaryContainer = HavenColors.AccentBright,
    secondary = HavenColors.TextSecondary,
    onSecondary = HavenColors.BgPrimary,
    secondaryContainer = HavenColors.SurfaceHigh,
    onSecondaryContainer = HavenColors.TextPrimary,
    tertiary = HavenColors.AccentBright,
    onTertiary = HavenColors.BgPrimary,
    tertiaryContainer = HavenColors.SurfaceAlt,
    onTertiaryContainer = HavenColors.TextPrimary,
    background = HavenColors.BgPrimary,
    onBackground = HavenColors.TextPrimary,
    surface = HavenColors.SurfaceBase,
    onSurface = HavenColors.TextPrimary,
    surfaceVariant = HavenColors.SurfaceAlt,
    onSurfaceVariant = HavenColors.TextSecondary,
    surfaceTint = HavenColors.AccentPrimary,
    surfaceBright = HavenColors.SurfaceHigh,
    surfaceDim = HavenColors.BgPrimary,
    surfaceContainerLowest = HavenColors.BgPrimary,
    surfaceContainerLow = HavenColors.SurfaceBase,
    surfaceContainer = HavenColors.SurfaceBase,
    surfaceContainerHigh = HavenColors.SurfaceAlt,
    surfaceContainerHighest = HavenColors.SurfaceHigh,
    outline = HavenColors.Border,
    outlineVariant = HavenColors.SurfaceHigh,
    error = HavenColors.StatusError,
    onError = HavenColors.BgPrimary,
    errorContainer = HavenColors.SurfaceHigh,
    onErrorContainer = HavenColors.StatusError,
    scrim = HavenColors.BgPrimary,
    inverseSurface = HavenColors.TextPrimary,
    inverseOnSurface = HavenColors.BgPrimary,
    inversePrimary = HavenColors.AccentBright,
)

/**
 * Tema raiz de HAVEN.
 *
 * `app-mobile` usa los valores por defecto; `app-tv` pasa [HavenSpacing.Tv] y
 * ambos comparten tipografía y color.
 * [interfaceTextScale] multiplies Android's text scaling without changing dp density
 * or touch targets; platform nonlinear sp conversion is preserved. The app multiplier
 * is limited to 1–1.3 (non-finite input falls back to 1); Android's scale is not capped.
 * [staticVisuals] defaults to true; effective reduced motion is staticVisuals || reduceMotion.
 * Existing profile preferences remain unchanged.
 */
@Composable
fun HavenTheme(
    spacing: HavenSpacing = HavenSpacing(),
    focus: HavenFocusTokens = HavenFocusTokens(),
    typography: Typography = HavenTypography,
    interfaceTextScale: Float = 1f,
    reduceMotion: Boolean = false,
    staticVisuals: Boolean = true,
    minimalistTv: Boolean = LocalHavenMinimalistTv.current,
    content: @Composable () -> Unit,
) {
    val effectiveReduceMotion = staticVisuals || reduceMotion
    val systemDensity = LocalDensity.current
    val textScale = if (interfaceTextScale.isFinite()) interfaceTextScale.coerceIn(1f, 1.3f) else 1f
    val density = remember(systemDensity, textScale) {
        object : Density {
            override val density = systemDensity.density
            override val fontScale = systemDensity.fontScale * textScale

            override fun TextUnit.toDp(): Dp = with(systemDensity) {
                this@toDp.toDp() * textScale
            }

            override fun Dp.toSp(): TextUnit = with(systemDensity) {
                (this@toSp / textScale).toSp()
            }
        }
    }
    CompositionLocalProvider(
        LocalDensity provides density,
        LocalHavenSpacing provides spacing,
        LocalHavenFocus provides if (effectiveReduceMotion) focus.copy(focusedScale = 1f, durationMillis = 0) else focus,
        LocalHavenReduceMotion provides effectiveReduceMotion,
        LocalHavenMinimalistTv provides minimalistTv,
    ) {
        MaterialTheme(
            colorScheme = HavenColorScheme,
            typography = typography,
            shapes = HavenShapes,
            content = content,
        )
    }
}

/** Accesos a los tokens propios del tema, al estilo de `MaterialTheme`. */
object HavenTheme {
    val reduceMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalHavenReduceMotion.current

    val spacing: HavenSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalHavenSpacing.current

    val focus: HavenFocusTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalHavenFocus.current

    val minimalistTv: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalHavenMinimalistTv.current
}
