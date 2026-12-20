package com.akashiverse.core.player

import com.akashiverse.core.model.*
import org.junit.Assert.*
import org.junit.Test

class PublicPlaybackPolicyTest {
    @Test fun `mobile savings cannot raise a lower user limit and TV stays independent`() {
        val p = PlaybackPreferences(preferredQuality = VideoQualityPreference.AUTO,
            mobileQualityMode = StreamingQualityMode.DATA_SAVER, tvQualityMode = StreamingQualityMode.MAXIMUM)
        assertEquals(VideoQualityPreference.P480, p.withNetworkPolicy(PlaybackNetwork.MOBILE).preferredQuality)
        assertTrue(p.withNetworkPolicy(PlaybackNetwork.MOBILE).strictQualityLimit)
        assertEquals(VideoQualityPreference.AUTO, p.withNetworkPolicy(PlaybackNetwork.TV).preferredQuality)
        assertFalse(p.withNetworkPolicy(PlaybackNetwork.TV).strictQualityLimit)
        assertEquals(VideoQualityPreference.P360, p.copy(preferredQuality = VideoQualityPreference.P360).qualityFor(PlaybackNetwork.MOBILE))
    }

    @Test fun `ordered fallback languages stop at original without inventing a language`() {
        val p = PlaybackPreferences(audioLanguagePriorities = mapOf(MediaType.ANIME to listOf("es-419", "es-ES", "original")))
            .withTitleOverride(null, MediaType.ANIME)
        assertEquals(listOf("es-419", "es-ES"), p.nativeAudioPriority())
        val original = p.copy(audioLanguagePriorities = mapOf(MediaType.ANIME to listOf("original")))
            .withTitleOverride(null, MediaType.ANIME)
        assertNull(original.preferredAudioLanguage)
        assertTrue(original.nativeAudioPriority().isEmpty())
        val manual = p.withTitleOverride(TitlePlaybackOverride(audioLanguage = "ja"), MediaType.ANIME)
        assertEquals("ja", manual.nativeAudioPriority().first())
    }

    @Test fun `reset audio leaves network appearance and episode preferences intact`() {
        val p = PlaybackPreferences(preferredQuality = VideoQualityPreference.P1080, subtitleOffsetMs = 1500,
            subtitleTextColor = SubtitleTextColor.YELLOW, interfaceTextScale = 1.3f,
            mobileQualityMode = StreamingQualityMode.DATA_SAVER, autoPlayNextEpisode = false)
        val reset = p.resetSection(PlaybackSettingsSection.AUDIO_SUBTITLES)
        assertEquals(0, reset.subtitleOffsetMs)
        assertEquals(SubtitleTextColor.WHITE, reset.subtitleTextColor)
        assertEquals(1.3f, reset.interfaceTextScale)
        assertEquals(p.mobileQualityMode, reset.mobileQualityMode)
        assertEquals(p.preferredQuality, reset.preferredQuality)
        assertFalse(reset.autoPlayNextEpisode)
    }

    @Test fun `title subtitle correction round trips without losing legacy decoding`() {
        val style = TitlePlaybackOverride(subtitleOffsetMs = -1500, subtitleTextColor = SubtitleTextColor.YELLOW,
            subtitlePosition = SubtitlePosition.RAISED, subtitleFontScale = 1.25f)
        assertEquals(style, TitlePlaybackOverride.decode(style.encode()))
        assertEquals(VideoQualityPreference.P720, TitlePlaybackOverride.decode("P720|ja")?.preferredQuality)
        assertNull(TitlePlaybackOverride.decode("P720|ja")?.subtitleOffsetMs)
    }
}
