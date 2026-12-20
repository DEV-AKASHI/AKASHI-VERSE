package com.akashiverse.core.model

/**
 * Preferencias guardadas para la película, serie o anime completo.
 * Se aplican a todos sus episodios, después de los ajustes generales.
 */
data class TitlePlaybackOverride(
    val audioLanguage: String? = null,
    val preferredQuality: VideoQualityPreference? = null,
    val subtitlesEnabled: Boolean? = null,
    val subtitleLanguage: String? = null,
    val subtitleFontScale: Float? = null,
    val subtitleBackground: SubtitleBackgroundStyle? = null,
    val subtitleTextColor: SubtitleTextColor? = null,
    val subtitlePosition: SubtitlePosition? = null,
    val subtitleOffsetMs: Int? = null,
) {
    val isEmpty: Boolean
        get() = audioLanguage.isNullOrBlank() && preferredQuality == null &&
            subtitlesEnabled == null && subtitleLanguage.isNullOrBlank() && subtitleFontScale == null &&
            subtitleBackground == null && subtitleTextColor == null && subtitlePosition == null && subtitleOffsetMs == null

    /** Formato ampliable: calidad|audio|subtítulos activados|idioma de subtítulos. */
    fun encode(): String = listOf(
        preferredQuality?.name.orEmpty(),
        audioLanguage.orEmpty(),
        subtitlesEnabled?.toString().orEmpty(),
        subtitleLanguage.orEmpty(),
        subtitleFontScale?.toString().orEmpty(),
        subtitleBackground?.name.orEmpty(),
        subtitleTextColor?.name.orEmpty(),
        subtitlePosition?.name.orEmpty(),
        subtitleOffsetMs?.toString().orEmpty(),
    ).joinToString(SEPARATOR)

    companion object {
        private const val SEPARATOR = "|"

        /** También acepta el formato anterior de dos campos. */
        fun decode(raw: String?): TitlePlaybackOverride? {
            val value = raw?.trim().orEmpty()
            if (value.isEmpty()) return null
            val parts = value.split(SEPARATOR)
            val quality = parts.getOrNull(0)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { runCatching { VideoQualityPreference.valueOf(it) }.getOrNull() }
            val audio = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
            return TitlePlaybackOverride(
                audioLanguage = audio,
                preferredQuality = quality,
                subtitlesEnabled = parts.getOrNull(2)?.toBooleanStrictOrNull(),
                subtitleLanguage = parts.getOrNull(3)?.trim()?.takeIf { it.isNotEmpty() },
                subtitleFontScale = parts.getOrNull(4)?.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(0.75f, 1.75f),
                subtitleBackground = parts.getOrNull(5)?.let { runCatching { SubtitleBackgroundStyle.valueOf(it) }.getOrNull() },
                subtitleTextColor = parts.getOrNull(6)?.let { runCatching { SubtitleTextColor.valueOf(it) }.getOrNull() },
                subtitlePosition = parts.getOrNull(7)?.let { runCatching { SubtitlePosition.valueOf(it) }.getOrNull() },
                subtitleOffsetMs = parts.getOrNull(8)?.toIntOrNull()?.coerceIn(-10_000, 10_000),
            )
                .takeUnless { it.isEmpty }
        }
    }
}
