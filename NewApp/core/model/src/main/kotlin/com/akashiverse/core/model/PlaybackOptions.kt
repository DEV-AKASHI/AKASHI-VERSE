package com.akashiverse.core.model

enum class PlaybackNetwork { WIFI, MOBILE, TV, OTHER, OFFLINE }
enum class StreamingQualityMode(val label: String) {
    MAXIMUM("Máxima disponible"), BALANCED("Equilibrada"), DATA_SAVER("Ahorro de datos")
}
enum class SubtitleTextColor(val label: String) { WHITE("Blanco"), YELLOW("Amarillo"), CYAN("Cian") }
enum class SubtitlePosition(val label: String, val bottomPadding: Float) {
    BOTTOM("Abajo", 0.08f), RAISED("Elevados", 0.20f), TOP("Arriba", 0.80f)
}
enum class PlaybackSettingsSection { PLAYBACK, AUDIO_SUBTITLES, APPEARANCE, CONNECTION }

/** Resets only the selected public section; it never touches sources, PIN or libraries. */
fun PlaybackPreferences.resetSection(section: PlaybackSettingsSection): PlaybackPreferences {
    val defaults = PlaybackPreferences(preferredQuality = VideoQualityPreference.AUTO)
    return when (section) {
        PlaybackSettingsSection.PLAYBACK -> copy(preferredQuality = defaults.preferredQuality,
            autoPlayNextEpisode = true, postPlaybackRecommendations = true, defaultPlaybackSpeed = 1f,
            seekIncrementSeconds = 10, rememberPlaybackPosition = true, skipIntroButtonEnabled = true,
            autoNextCountdownSeconds = 15, controlsTimeoutSeconds = 5, doubleTapSeekEnabled = true)
        PlaybackSettingsSection.AUDIO_SUBTITLES -> copy(preferredAudioLanguage = "es", movieAudioLanguage = "es",
            seriesAudioLanguage = "es", animeAudioLanguage = "ja", audioLanguagePriorities = emptyMap(),
            effectiveAudioLanguages = emptyList(), subtitlesOnAudioFallback = false, subtitlesEnabled = false,
            preferredSubtitleLanguage = "es", subtitleFontScale = 1f,
            subtitleBackground = SubtitleBackgroundStyle.SEMI_TRANSPARENT, subtitleTextColor = SubtitleTextColor.WHITE,
            subtitlePosition = SubtitlePosition.BOTTOM, subtitleOffsetMs = 0)
        PlaybackSettingsSection.APPEARANCE -> copy(interfaceTextScale = 1f, reduceMotion = false)
        PlaybackSettingsSection.CONNECTION -> copy(wifiQualityMode = StreamingQualityMode.MAXIMUM,
            mobileQualityMode = StreamingQualityMode.MAXIMUM, tvQualityMode = StreamingQualityMode.MAXIMUM,
            wifiOnlyHighQuality = false, warnOnMobileData = false)
    }
}

fun PlaybackPreferences.qualityFor(network: PlaybackNetwork): VideoQualityPreference {
    val mode = when (network) {
        PlaybackNetwork.TV -> tvQualityMode
        PlaybackNetwork.MOBILE -> mobileQualityMode
        else -> wifiQualityMode
    }
    val cap = when (mode) {
        StreamingQualityMode.MAXIMUM -> if (network == PlaybackNetwork.MOBILE && wifiOnlyHighQuality) VideoQualityPreference.P720 else preferredQuality
        StreamingQualityMode.BALANCED -> if (network == PlaybackNetwork.MOBILE) VideoQualityPreference.P720 else VideoQualityPreference.P1080
        StreamingQualityMode.DATA_SAVER -> VideoQualityPreference.P480
    }
    return if ((preferredQuality.maxHeightPx ?: Int.MAX_VALUE) < (cap.maxHeightPx ?: Int.MAX_VALUE)) preferredQuality else cap
}

fun PlaybackPreferences.audioPriorityFor(type: MediaType?): List<String> {
    val legacy = when (type) {
        MediaType.MOVIE -> movieAudioLanguage
        MediaType.SERIES -> seriesAudioLanguage
        MediaType.ANIME -> animeAudioLanguage
        else -> preferredAudioLanguage
    }
    return audioLanguagePriorities[type].orEmpty().ifEmpty { listOfNotNull(legacy) }.distinct().take(5)
}

fun PlaybackPreferences.withNetworkPolicy(network: PlaybackNetwork): PlaybackPreferences {
    val mode = when (network) {
        PlaybackNetwork.TV -> tvQualityMode
        PlaybackNetwork.MOBILE -> mobileQualityMode
        else -> wifiQualityMode
    }
    return copy(preferredQuality = qualityFor(network), strictQualityLimit = mode != StreamingQualityMode.MAXIMUM ||
        (network == PlaybackNetwork.MOBILE && wifiOnlyHighQuality))
}

/** An original/default track is a terminal fallback, never a guessed spoken language. */
fun PlaybackPreferences.nativeAudioPriority(): List<String> = effectiveAudioLanguages
    .ifEmpty { listOfNotNull(preferredAudioLanguage) }.takeWhile { it != "original" }
    .mapNotNull(::audioLanguageCode).distinct()
