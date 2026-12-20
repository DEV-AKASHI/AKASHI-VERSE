package com.akashiverse.core.data

import com.akashiverse.core.model.CatalogRegionPreference
import com.akashiverse.core.model.ImageEnhancementMode
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StartDestinationPreference
import com.akashiverse.core.model.StreamingQualityMode
import com.akashiverse.core.model.SubtitleBackgroundStyle
import com.akashiverse.core.model.SubtitlePosition
import com.akashiverse.core.model.SubtitleTextColor
import com.akashiverse.core.model.TitlePlaybackOverride
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.audioLanguageCode
import kotlinx.serialization.json.*

/** Public storage only. Do not use this codec for the device-wide legacy/adult settings. */
internal object PublicPlaybackPreferencesCodec {
    val defaults = PlaybackPreferences(preferredQuality = VideoQualityPreference.AUTO)

    fun normalize(value: PlaybackPreferences): PlaybackPreferences = value.copy(
        preferredAudioLanguage = language(value.preferredAudioLanguage),
        movieAudioLanguage = language(value.movieAudioLanguage),
        seriesAudioLanguage = language(value.seriesAudioLanguage),
        animeAudioLanguage = language(value.animeAudioLanguage),
        preferredSubtitleLanguage = audioLanguageCode(value.preferredSubtitleLanguage),
        audioLanguagePriorities = value.audioLanguagePriorities.mapValues { (_, codes) ->
            codes.mapNotNull(::language).distinct().take(5)
        }.filterValues { it.isNotEmpty() },
        // Effective languages belong to a playback session, never to a profile.
        effectiveAudioLanguages = emptyList(),
        strictQualityLimit = false,
        subtitleFontScale = value.subtitleFontScale.finiteIn(0.75f, 1.75f, 1f),
        subtitleOffsetMs = value.subtitleOffsetMs.coerceIn(-10_000, 10_000),
        defaultPlaybackSpeed = value.defaultPlaybackSpeed.finiteIn(0.5f, 2f, 1f),
        seekIncrementSeconds = value.seekIncrementSeconds.coerceIn(5, 30),
        autoNextCountdownSeconds = value.autoNextCountdownSeconds.coerceIn(3, 30),
        interfaceTextScale = value.interfaceTextScale.finiteIn(0.85f, 1.5f, 1f),
        // Zero is the public UI's "keep visible" choice.
        controlsTimeoutSeconds = value.controlsTimeoutSeconds.coerceIn(0, 15),
    )

    fun normalizeTitle(value: TitlePlaybackOverride?): TitlePlaybackOverride? = value?.copy(
        audioLanguage = language(value.audioLanguage),
        subtitleLanguage = audioLanguageCode(value.subtitleLanguage),
        subtitleFontScale = value.subtitleFontScale?.takeIf { it.isFinite() }?.coerceIn(0.75f, 1.75f),
        subtitleOffsetMs = value.subtitleOffsetMs?.coerceIn(-10_000, 10_000),
    )?.takeUnless { it.isEmpty }

    fun isPublicMediaId(mediaId: String): Boolean = mediaId.isNotBlank() &&
        !mediaId.trimStart().startsWith("explore:", ignoreCase = true)

    fun encode(value: PlaybackPreferences): String {
        val p = normalize(value)
        return buildJsonObject {
            put("preferredQuality", p.preferredQuality.name)
            put("preferredAudioLanguage", p.preferredAudioLanguage)
            put("movieAudioLanguage", p.movieAudioLanguage)
            put("seriesAudioLanguage", p.seriesAudioLanguage)
            put("animeAudioLanguage", p.animeAudioLanguage)
            put("subtitlesEnabled", p.subtitlesEnabled)
            put("preferredSubtitleLanguage", p.preferredSubtitleLanguage)
            put("subtitleFontScale", p.subtitleFontScale)
            put("subtitleBackground", p.subtitleBackground.name)
            put("autoPlayNextEpisode", p.autoPlayNextEpisode)
            put("postPlaybackRecommendations", p.postPlaybackRecommendations)
            put("wifiOnlyHighQuality", p.wifiOnlyHighQuality)
            put("warnOnMobileData", p.warnOnMobileData)
            put("startDestination", p.startDestination.name)
            put("catalogRegion", p.catalogRegion.name)
            put("defaultPlaybackSpeed", p.defaultPlaybackSpeed)
            put("seekIncrementSeconds", p.seekIncrementSeconds)
            put("rememberPlaybackPosition", p.rememberPlaybackPosition)
            put("skipIntroButtonEnabled", p.skipIntroButtonEnabled)
            put("autoNextCountdownSeconds", p.autoNextCountdownSeconds)
            putJsonObject("audioLanguagePriorities") {
                p.audioLanguagePriorities.forEach { (type, codes) ->
                    putJsonArray(type.name) { codes.forEach { add(it) } }
                }
            }
            put("subtitlesOnAudioFallback", p.subtitlesOnAudioFallback)
            put("subtitleTextColor", p.subtitleTextColor.name)
            put("subtitlePosition", p.subtitlePosition.name)
            put("subtitleOffsetMs", p.subtitleOffsetMs)
            put("wifiQualityMode", p.wifiQualityMode.name)
            put("mobileQualityMode", p.mobileQualityMode.name)
            put("tvQualityMode", p.tvQualityMode.name)
            put("interfaceTextScale", p.interfaceTextScale)
            put("reduceMotion", p.reduceMotion)
            put("controlsTimeoutSeconds", p.controlsTimeoutSeconds)
            put("doubleTapSeekEnabled", p.doubleTapSeekEnabled)
            put("imageEnhancement", p.imageEnhancement.name)
        }.toString()
    }

    /** Unknown enums and wrong field types fall back independently, preserving valid siblings. */
    fun decode(raw: String?): PlaybackPreferences {
        val o = raw?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
            ?: return defaults
        val d = defaults
        val priorities = (o["audioLanguagePriorities"] as? JsonObject).orEmpty().mapNotNull { (key, value) ->
            val type = enumValues<MediaType>().firstOrNull { it.name == key } ?: return@mapNotNull null
            val codes = (value as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.stringValue() }
                ?: return@mapNotNull null
            type to codes
        }.toMap()
        return normalize(PlaybackPreferences(
            preferredQuality = o.enum("preferredQuality", d.preferredQuality),
            preferredAudioLanguage = o.language("preferredAudioLanguage", d.preferredAudioLanguage),
            movieAudioLanguage = o.language("movieAudioLanguage", d.movieAudioLanguage),
            seriesAudioLanguage = o.language("seriesAudioLanguage", d.seriesAudioLanguage),
            animeAudioLanguage = o.language("animeAudioLanguage", d.animeAudioLanguage),
            subtitlesEnabled = o.bool("subtitlesEnabled", d.subtitlesEnabled),
            preferredSubtitleLanguage = o.language("preferredSubtitleLanguage", d.preferredSubtitleLanguage),
            subtitleFontScale = o.float("subtitleFontScale", d.subtitleFontScale),
            subtitleBackground = o.enum("subtitleBackground", SubtitleBackgroundStyle.SEMI_TRANSPARENT),
            autoPlayNextEpisode = o.bool("autoPlayNextEpisode", d.autoPlayNextEpisode),
            postPlaybackRecommendations = o.bool("postPlaybackRecommendations", d.postPlaybackRecommendations),
            wifiOnlyHighQuality = o.bool("wifiOnlyHighQuality", d.wifiOnlyHighQuality),
            warnOnMobileData = o.bool("warnOnMobileData", d.warnOnMobileData),
            startDestination = o.enum("startDestination", StartDestinationPreference.HOME),
            catalogRegion = o.enum("catalogRegion", CatalogRegionPreference.LATAM),
            defaultPlaybackSpeed = o.float("defaultPlaybackSpeed", d.defaultPlaybackSpeed),
            seekIncrementSeconds = o.int("seekIncrementSeconds", d.seekIncrementSeconds),
            rememberPlaybackPosition = o.bool("rememberPlaybackPosition", d.rememberPlaybackPosition),
            skipIntroButtonEnabled = o.bool("skipIntroButtonEnabled", d.skipIntroButtonEnabled),
            autoNextCountdownSeconds = o.int("autoNextCountdownSeconds", d.autoNextCountdownSeconds),
            audioLanguagePriorities = priorities,
            subtitlesOnAudioFallback = o.bool("subtitlesOnAudioFallback", d.subtitlesOnAudioFallback),
            subtitleTextColor = o.enum("subtitleTextColor", SubtitleTextColor.WHITE),
            subtitlePosition = o.enum("subtitlePosition", SubtitlePosition.BOTTOM),
            subtitleOffsetMs = o.int("subtitleOffsetMs", d.subtitleOffsetMs),
            wifiQualityMode = o.enum("wifiQualityMode", StreamingQualityMode.MAXIMUM),
            mobileQualityMode = o.enum("mobileQualityMode", StreamingQualityMode.MAXIMUM),
            tvQualityMode = o.enum("tvQualityMode", StreamingQualityMode.MAXIMUM),
            interfaceTextScale = o.float("interfaceTextScale", d.interfaceTextScale),
            reduceMotion = o.bool("reduceMotion", d.reduceMotion),
            controlsTimeoutSeconds = o.int("controlsTimeoutSeconds", d.controlsTimeoutSeconds),
            doubleTapSeekEnabled = o.bool("doubleTapSeekEnabled", d.doubleTapSeekEnabled),
            imageEnhancement = o.enum("imageEnhancement", ImageEnhancementMode.OFF),
        ))
    }

    private fun language(value: String?): String? =
        if (value?.trim().equals("original", ignoreCase = true)) "original" else audioLanguageCode(value)

    private fun Float.finiteIn(min: Float, max: Float, fallback: Float): Float =
        if (isFinite()) coerceIn(min, max) else fallback

    private fun JsonPrimitive.stringValue(): String? = if (isString) content else null
    private fun JsonObject.primitive(key: String): JsonPrimitive? = this[key] as? JsonPrimitive
    private fun JsonObject.bool(key: String, fallback: Boolean) = primitive(key)?.booleanOrNull ?: fallback
    private fun JsonObject.float(key: String, fallback: Float) = primitive(key)?.floatOrNull ?: fallback
    private fun JsonObject.int(key: String, fallback: Int) = primitive(key)?.intOrNull ?: fallback
    private fun JsonObject.language(key: String, fallback: String?): String? = when (val raw = this[key]) {
        null -> fallback
        JsonNull -> null
        else -> (raw as? JsonPrimitive)?.stringValue()?.let { language(it) } ?: fallback
    }
    private inline fun <reified T : Enum<T>> JsonObject.enum(key: String, fallback: T): T =
        primitive(key)?.stringValue()?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: fallback
}
