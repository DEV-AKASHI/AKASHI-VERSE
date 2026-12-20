package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.audioLanguageCode
import com.akashiverse.core.model.nativeAudioPriority
import java.util.Locale

/** Reapply the title/session preferences after the repository's global ordering. */
internal fun prioritizePlaybackSources(sources: List<StreamSource>, preferences: PlaybackPreferences): List<StreamSource> {
    val codes = preferences.nativeAudioPriority().map { it.lowercase(Locale.ROOT) }
    fun languageRank(source: StreamSource): Int {
        if (codes.isEmpty()) return 0
        val lang = audioLanguageCode(source.language)?.lowercase(Locale.ROOT) ?: return codes.size * 2
        val exact = codes.indexOfFirst { it == lang || (!it.contains('-') && it == lang.substringBefore('-')) }
        if (exact >= 0) return exact
        val family = codes.indexOfFirst { it.substringBefore('-') == lang.substringBefore('-') }
        return if (family >= 0) codes.size + family else codes.size * 2 + 1
    }
    fun qualityRank(source: StreamSource): Int {
        val quality = source.quality.orEmpty().lowercase(Locale.ROOT)
        val height = when {
            "2160" in quality || "4k" in quality || "uhd" in quality -> 2160
            "1440" in quality || "2k" in quality -> 1440
            "1080" in quality || "fhd" in quality -> 1080
            "720" in quality || Regex("\\bhd\\b").containsMatchIn(quality) -> 720
            "480" in quality -> 480
            "360" in quality -> 360
            else -> return 0
        }
        val ceiling = preferences.preferredQuality.maxHeightPx ?: Int.MAX_VALUE
        return if (height <= ceiling) 10_000 + height else -height
    }
    return sources.sortedWith(compareBy<StreamSource> { languageRank(it) }.thenByDescending { qualityRank(it) })
}
