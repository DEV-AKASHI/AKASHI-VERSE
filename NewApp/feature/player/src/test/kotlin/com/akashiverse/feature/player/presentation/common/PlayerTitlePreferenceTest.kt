package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.TitlePlaybackOverride
import com.akashiverse.core.model.VideoQualityPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerTitlePreferenceTest {
    @Test fun `saving a cropped video never creates a ceiling below its actual height`() {
        assertEquals(VideoQualityPreference.P1080, VideoQualityPreference.fromVideoHeight(800))
        assertEquals(VideoQualityPreference.P720, VideoQualityPreference.fromVideoHeight(540))
        assertEquals(VideoQualityPreference.UHD_4K, VideoQualityPreference.fromVideoHeight(1608))
    }
    @Test
    fun `desactivar subtitulos es una preferencia guardable y prevalece sobre el global`() {
        val override = TitlePlaybackOverride(subtitlesEnabled = false, subtitleLanguage = "en")
        assertEquals(override, TitlePlaybackOverride.decode(override.encode()))
        val resolved = PlaybackPreferences(subtitlesEnabled = true)
            .withTitleOverride(override, MediaType.ANIME)
        assertEquals(false, resolved.subtitlesEnabled)
        assertEquals("en", resolved.preferredSubtitleLanguage)
    }

    @Test
    fun `las preferencias guardadas antes de agregar subtitulos siguen siendo compatibles`() {
        assertEquals(
            TitlePlaybackOverride(audioLanguage = "ja", preferredQuality = VideoQualityPreference.P1080),
            TitlePlaybackOverride.decode("P1080|ja"),
        )
    }

    @Test
    fun `el override del titulo manda sobre las preferencias globales`() {
        val global = PlaybackPreferences(
            preferredQuality = VideoQualityPreference.P1080,
            movieAudioLanguage = "es",
            seriesAudioLanguage = "es",
            animeAudioLanguage = "ja",
        )
        val override = TitlePlaybackOverride(
            audioLanguage = "en",
            preferredQuality = VideoQualityPreference.UHD_4K,
        )

        val resolved = global.withTitleOverride(override, MediaType.SERIES)

        assertEquals("en", resolved.preferredAudioLanguage)
        assertEquals(VideoQualityPreference.UHD_4K, resolved.preferredQuality)
    }

    @Test
    fun `sin override se usa el idioma global por tipo de contenido`() {
        val global = PlaybackPreferences(
            preferredQuality = VideoQualityPreference.P720,
            animeAudioLanguage = "ja",
        )

        val anime = global.withTitleOverride(null, MediaType.ANIME)

        assertEquals("ja", anime.preferredAudioLanguage)
        assertEquals(VideoQualityPreference.P720, anime.preferredQuality)
    }

    @Test
    fun `un override parcial conserva la calidad global`() {
        val global = PlaybackPreferences(preferredQuality = VideoQualityPreference.P480)

        val resolved = global.withTitleOverride(
            TitlePlaybackOverride(audioLanguage = "pt"),
            MediaType.MOVIE,
        )

        assertEquals("pt", resolved.preferredAudioLanguage)
        assertEquals(VideoQualityPreference.P480, resolved.preferredQuality)
    }

    @Test
    fun `el override se codifica y decodifica sin perder datos`() {
        val original = TitlePlaybackOverride(
            audioLanguage = "ja",
            preferredQuality = VideoQualityPreference.UHD_4K,
        )

        assertEquals(original, TitlePlaybackOverride.decode(original.encode()))
    }

    @Test
    fun `un override vacio o corrupto no se restaura`() {
        assertNull(TitlePlaybackOverride.decode(null))
        assertNull(TitlePlaybackOverride.decode(""))
        assertNull(TitlePlaybackOverride.decode("|"))
        assertEquals(
            TitlePlaybackOverride(audioLanguage = "xx", preferredQuality = null),
            TitlePlaybackOverride.decode("calidad-invalida|xx"),
        )
    }

    @Test
    fun `la altura real del stream se traduce a la preferencia persistible`() {
        assertEquals(VideoQualityPreference.UHD_4K, VideoQualityPreference.fromVideoHeight(2160))
        assertEquals(VideoQualityPreference.QHD_1440, VideoQualityPreference.fromVideoHeight(1440))
        assertEquals(VideoQualityPreference.P1080, VideoQualityPreference.fromVideoHeight(1080))
        assertEquals(VideoQualityPreference.P720, VideoQualityPreference.fromVideoHeight(720))
        assertEquals(VideoQualityPreference.P480, VideoQualityPreference.fromVideoHeight(480))
        assertNull(VideoQualityPreference.fromVideoHeight(null))
        assertNull(VideoQualityPreference.fromVideoHeight(0))
    }

    @Test
    fun `el alcance del override se adapta al tipo de contenido`() {
        assertEquals("esta película", PlayerViewModel.configurationScopeLabel(MediaType.MOVIE))
        assertEquals("toda la serie", PlayerViewModel.configurationScopeLabel(MediaType.SERIES))
        assertEquals("todo el anime", PlayerViewModel.configurationScopeLabel(MediaType.ANIME))
        assertEquals("este contenido", PlayerViewModel.configurationScopeLabel(null))
    }
}
