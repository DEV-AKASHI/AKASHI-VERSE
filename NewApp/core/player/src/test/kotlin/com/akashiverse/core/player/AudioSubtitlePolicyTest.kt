package com.akashiverse.core.player

import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.nativeAudioPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSubtitlePolicyTest {
    @Test
    fun `explicit CC off wins over both persistent enablement and audio fallback`() {
        val prefs = PlaybackPreferences(subtitlesEnabled = true, subtitlesOnAudioFallback = true)
        assertFalse(AudioSubtitlePolicy.subtitlesRequested(prefs, false, "ja"))
        assertTrue(AudioSubtitlePolicy.subtitlesRequested(prefs.copy(subtitlesEnabled = false), true, "es"))
        assertTrue(AudioSubtitlePolicy.subtitlesRequested(prefs.copy(subtitlesEnabled = false), null, "ja"))
        assertFalse(AudioSubtitlePolicy.subtitlesRequested(prefs.copy(subtitlesEnabled = false), null, "es"))
    }

    @Test
    fun `original terminates ordered native languages without inventing one`() {
        assertEquals(listOf("es", "fr"), PlaybackPreferences(
            effectiveAudioLanguages = listOf("es", "fr", "original", "ja", "en"),
        ).nativeAudioPriority())
        assertEquals(emptyList<String>(), PlaybackPreferences(effectiveAudioLanguages = listOf("original")).nativeAudioPriority())
    }

    @Test
    fun `fallback requires opt in and known different spoken language`() {
        val prefs = PlaybackPreferences(effectiveAudioLanguages = listOf("es-419", "fr", "original"))
        assertFalse(AudioSubtitlePolicy.shouldEnableFallback(prefs, "fr"))
        val enabled = prefs.copy(subtitlesOnAudioFallback = true)
        assertTrue(AudioSubtitlePolicy.shouldEnableFallback(enabled, "fra"))
        assertFalse(AudioSubtitlePolicy.shouldEnableFallback(enabled, "es-ES"))
        for (unknown in listOf(null, "und", "original", "subtitulado")) {
            assertFalse(AudioSubtitlePolicy.shouldEnableFallback(enabled, unknown))
        }
        assertFalse(AudioSubtitlePolicy.shouldEnableFallback(enabled.copy(effectiveAudioLanguages = listOf("original")), "en"))
    }
}
