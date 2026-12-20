package com.akashiverse.core.model

/** Preferencia de resolución máxima para el reproductor nativo (incluyendo 4K). */
enum class VideoQualityPreference(val label: String, val maxHeightPx: Int?) {
    AUTO("Máxima (Auto)", null),
    UHD_4K("4K (2160p)", 2160),
    QHD_1440("2K (1440p)", 1440),
    P1080("1080p", 1080),
    P720("720p", 720),
    P480("480p", 480),
    P360("360p", 360),
    ;

    companion object {
        /**
         * Elige un techo persistible que incluya la altura real, también en video sin barras.
         * Se usa cuando el usuario elige una pista concreta del manifiesto.
         */
        fun fromVideoHeight(heightPx: Int?): VideoQualityPreference? = when {
            heightPx == null || heightPx <= 0 -> null
            heightPx > 1440 -> UHD_4K
            heightPx > 1080 -> QHD_1440
            heightPx > 720 -> P1080
            heightPx > 480 -> P720
            heightPx > 360 -> P480
            else -> P360
        }
    }
}

/** Estilo de fondo para los subtítulos renderizados en pantalla. */
enum class SubtitleBackgroundStyle(val label: String, val alpha: Float) {
    NONE("Sin fondo", 0f),
    SEMI_TRANSPARENT("Semitransparente", 0.72f),
    HIGH_CONTRAST("Alto contraste", 0.94f),
}

/** Realce adaptativo de nitidez por GPU (estilo CAS/FSR) para video <= 1080p. */
enum class ImageEnhancementMode(val label: String, val sharpness: Float) {
    OFF("Desactivado", 0f),
    BALANCED("Suave", 0.42f),
    HIGH("Alto", 0.78f),
}

/** Pantalla inicial al abrir la aplicación. */
enum class StartDestinationPreference(val label: String, val routeKey: String) {
    HOME("Inicio", "home"),
    MOVIES("Películas", "movies"),
    SERIES("Series", "series"),
    ANIME("Animes", "anime"),
    LIVE_TV("TV en vivo", "livetv"),
    SPORTS("Deportes", "sports"),
}

/** Región preferida para priorizar canales y estrenos del catálogo. */
enum class CatalogRegionPreference(val label: String) {
    LATAM("Latino"),
    SPAIN("Castellano (España)"),
    GLOBAL("Global"),
}

/** Preferencias persistentes de reproducción y subtítulos por dispositivo. */
data class PlaybackPreferences(
    val preferredQuality: VideoQualityPreference = VideoQualityPreference.UHD_4K,
    val preferredAudioLanguage: String? = "es",
    val movieAudioLanguage: String? = "es",
    val seriesAudioLanguage: String? = "es",
    val animeAudioLanguage: String? = "ja",
    val subtitlesEnabled: Boolean = false,
    val preferredSubtitleLanguage: String? = "es",
    val subtitleFontScale: Float = 1.0f,
    val subtitleBackground: SubtitleBackgroundStyle = SubtitleBackgroundStyle.SEMI_TRANSPARENT,
    val autoPlayNextEpisode: Boolean = true,
    val postPlaybackRecommendations: Boolean = true,
    val wifiOnlyHighQuality: Boolean = false,
    val warnOnMobileData: Boolean = false,
    val startDestination: StartDestinationPreference = StartDestinationPreference.HOME,
    val catalogRegion: CatalogRegionPreference = CatalogRegionPreference.LATAM,
    val defaultPlaybackSpeed: Float = 1.0f,
    val seekIncrementSeconds: Int = 10,
    val rememberPlaybackPosition: Boolean = true,
    val skipIntroButtonEnabled: Boolean = true,
    val autoNextCountdownSeconds: Int = 15,
    val audioLanguagePriorities: Map<MediaType, List<String>> = emptyMap(),
    val effectiveAudioLanguages: List<String> = emptyList(),
    val subtitlesOnAudioFallback: Boolean = false,
    val subtitleTextColor: SubtitleTextColor = SubtitleTextColor.WHITE,
    val subtitlePosition: SubtitlePosition = SubtitlePosition.BOTTOM,
    val subtitleOffsetMs: Int = 0,
    val wifiQualityMode: StreamingQualityMode = StreamingQualityMode.MAXIMUM,
    val mobileQualityMode: StreamingQualityMode = StreamingQualityMode.MAXIMUM,
    val tvQualityMode: StreamingQualityMode = StreamingQualityMode.MAXIMUM,
    val interfaceTextScale: Float = 1f,
    val reduceMotion: Boolean = false,
    val controlsTimeoutSeconds: Int = 5,
    val doubleTapSeekEnabled: Boolean = true,
    val imageEnhancement: ImageEnhancementMode = ImageEnhancementMode.OFF,
    /** Runtime-only policy: never persisted or applied to legacy/adult playback. */
    val strictQualityLimit: Boolean = false,
) {
    fun audioLanguageFor(type: MediaType?): String? = audioPriorityFor(type).firstOrNull()?.takeUnless { it == "original" }

    /**
     * Resuelve la configuración efectiva de un título: parte del idioma global por tipo
     * (película/serie/anime) y luego aplica lo que el usuario fijó para ese título.
     */
    fun withTitleOverride(
        titleOverride: TitlePlaybackOverride?,
        type: MediaType?,
    ): PlaybackPreferences {
        val base = copy(preferredAudioLanguage = audioLanguageFor(type), effectiveAudioLanguages = audioPriorityFor(type))
        if (titleOverride == null) return base
        return base.copy(
            preferredQuality = titleOverride.preferredQuality ?: base.preferredQuality,
            preferredAudioLanguage = titleOverride.audioLanguage ?: base.preferredAudioLanguage,
            subtitlesEnabled = titleOverride.subtitlesEnabled ?: base.subtitlesEnabled,
            preferredSubtitleLanguage = titleOverride.subtitleLanguage ?: base.preferredSubtitleLanguage,
            effectiveAudioLanguages = titleOverride.audioLanguage?.let { listOf(it) + base.effectiveAudioLanguages.filterNot { code -> code == it } }
                ?: base.effectiveAudioLanguages,
            subtitleFontScale = titleOverride.subtitleFontScale ?: base.subtitleFontScale,
            subtitleBackground = titleOverride.subtitleBackground ?: base.subtitleBackground,
            subtitleTextColor = titleOverride.subtitleTextColor ?: base.subtitleTextColor,
            subtitlePosition = titleOverride.subtitlePosition ?: base.subtitlePosition,
            subtitleOffsetMs = titleOverride.subtitleOffsetMs ?: base.subtitleOffsetMs,
        )
    }
}
