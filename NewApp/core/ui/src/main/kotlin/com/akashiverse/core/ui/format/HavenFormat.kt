package com.akashiverse.core.ui.format

/**
 * Formatos de tiempo compartidos por reproductor, historial y zapping.
 *
 * Se evitan `String.format` y `SimpleDateFormat` para no depender del locale ni crear
 * formateadores en cada recomposición: son cuentas enteras y concatenación.
 */

/** `m:ss` o `h:mm:ss` según la duración. Nunca devuelve negativos. */
fun formatHavenDuration(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1_000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "$hours:${minutes.twoDigits()}:${seconds.twoDigits()}"
    } else {
        "$minutes:${seconds.twoDigits()}"
    }
}

/** Fracción 0..1 del progreso, lista para una barra o un `Slider`. */
fun havenProgressFraction(positionMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    return (positionMs.toDouble() / durationMs.toDouble()).toFloat().coerceIn(0f, 1f)
}

/** Porcentaje entero 0..100 para subtítulos de "Continuar viendo". */
fun havenProgressPercent(positionMs: Long, durationMs: Long): Int =
    (havenProgressFraction(positionMs, durationMs) * 100f).toInt()

private fun Long.twoDigits(): String = toString().padStart(2, '0')
