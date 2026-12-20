package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.VideoQualityPreference
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSourceOrderTest {
    private fun source(quality: String?, language: String? = "Latino") =
        StreamSource(url = "https://example.test/$quality.mp4", quality = quality, language = language, format = StreamFormat.MP4)

    @Test fun `elige 4K antes de una fuente rapida HD y de calidad desconocida`() {
        val sources = listOf(source("720p"), source(null), source("2160p"), source("1080p"))
        assertEquals("2160p", prioritizePlaybackSources(sources, PlaybackPreferences()).first().quality)
    }

    @Test fun `un limite por titulo prioriza la mejor resolucion que cabe`() {
        val sources = listOf(source("2160p"), source("480p"), source("720p"), source("1080p"))
        val prefs = PlaybackPreferences(preferredQuality = VideoQualityPreference.P720)
        assertEquals("720p", prioritizePlaybackSources(sources, prefs).first().quality)
    }

    @Test fun `idioma original preferido se resuelve antes de la calidad`() {
        val sources = listOf(source("2160p"), source("1080p", "Japonés"), source("720p", "Subtitulado"))
        val prefs = PlaybackPreferences(preferredAudioLanguage = "ja")
        assertEquals("Japonés", prioritizePlaybackSources(sources, prefs).first().language)
    }

    @Test fun `BCP47 y nuevos idiomas se respetan sin asumir que subtitulado significa ingles`() {
        val sources = listOf(source("2160p", "Subtitulado"), source("1080p", "pt-BR"), source("1080p", "en"))
        assertEquals("pt-BR", prioritizePlaybackSources(sources, PlaybackPreferences(preferredAudioLanguage = "pt-BR")).first().language)
        assertEquals("en", prioritizePlaybackSources(sources, PlaybackPreferences(preferredAudioLanguage = "eng")).first().language)
    }
}
