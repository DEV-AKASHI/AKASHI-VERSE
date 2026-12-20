package com.akashiverse.core.player

import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.audioLanguageCode
import com.akashiverse.core.model.nativeAudioPriority

/** Only declared spoken languages are evidence. Unknown/original is never Japanese or English. */
internal object AudioSubtitlePolicy {
    fun subtitlesRequested(preferences: PlaybackPreferences, userChoice: Boolean?, selectedLanguage: String?): Boolean =
        userChoice ?: (preferences.subtitlesEnabled || shouldEnableFallback(preferences, selectedLanguage))

    fun shouldEnableFallback(preferences: PlaybackPreferences, selectedLanguage: String?): Boolean {
        if (!preferences.subtitlesOnAudioFallback) return false
        val preferred = preferences.nativeAudioPriority().firstOrNull() ?: return false
        val selected = audioLanguageCode(selectedLanguage) ?: return false
        // Regional variants are the same spoken language for the automatic CC decision.
        return !preferred.substringBefore('-').equals(selected.substringBefore('-'), ignoreCase = true)
    }
}
