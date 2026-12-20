package com.akashiverse.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.akashiverse.core.designsystem.R

/**
 * Atkinson Hyperlegible (Braille Institute, licencia OFL) empaquetada en la app.
 *
 * Solo existen dos pesos reales: Regular (400) y Bold (700). Toda la escala usa
 * esos dos: pedir Medium o SemiBold haría que el sistema sintetizara el peso y
 * ensuciaría el trazo, justo lo que la fuente evita.
 */
val HavenFontFamily = FontFamily(
    Font(R.font.atkinson_hyperlegible_regular, FontWeight.Normal),
    Font(R.font.atkinson_hyperlegible_bold, FontWeight.Bold),
)

private fun havenTextStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    letterSpacing: Double = 0.0,
) = TextStyle(
    fontFamily = HavenFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
)

/**
 * Escala tipográfica única para móvil y TV.
 *
 * Las pantallas de TV viven en un lienzo de ~960 x 540 dp (densidad xhdpi a
 * 1080p), así que un mismo `sp` ya ocupa casi el doble del alto de pantalla que
 * en un teléfono: la escala no necesita duplicarse. En TV se promueven los roles
 * (título en lugar de cuerpo) en vez de agrandar los tamaños.
 *
 * Suelo: 12 sp para metadatos; 16-18 sp para texto de lectura en TV.
 */
val HavenTypography = Typography(
    displayLarge = havenTextStyle(57, 64, FontWeight.Bold),
    displayMedium = havenTextStyle(45, 52, FontWeight.Bold),
    displaySmall = havenTextStyle(36, 44, FontWeight.Bold),
    headlineLarge = havenTextStyle(32, 40, FontWeight.Bold),
    headlineMedium = havenTextStyle(28, 36, FontWeight.Bold),
    headlineSmall = havenTextStyle(24, 32, FontWeight.Bold),
    titleLarge = havenTextStyle(22, 28, FontWeight.Bold),
    titleMedium = havenTextStyle(18, 24, FontWeight.Bold),
    titleSmall = havenTextStyle(16, 22, FontWeight.Bold),
    bodyLarge = havenTextStyle(16, 24, FontWeight.Normal),
    bodyMedium = havenTextStyle(14, 20, FontWeight.Normal),
    bodySmall = havenTextStyle(12, 16, FontWeight.Normal),
    labelLarge = havenTextStyle(14, 20, FontWeight.Bold),
    labelMedium = havenTextStyle(12, 16, FontWeight.Bold),
    labelSmall = havenTextStyle(12, 16, FontWeight.Bold, letterSpacing = 0.5),
)

/** Same family and weights, with readable secondary controls at television distance. */
val HavenTvTypography = HavenTypography.copy(
    titleSmall = havenTextStyle(18, 24, FontWeight.Bold),
    bodyMedium = havenTextStyle(16, 24, FontWeight.Normal),
    bodySmall = havenTextStyle(14, 20, FontWeight.Normal),
    labelLarge = havenTextStyle(16, 22, FontWeight.Bold),
    labelMedium = havenTextStyle(14, 20, FontWeight.Bold),
    labelSmall = havenTextStyle(14, 20, FontWeight.Bold),
)
