package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.*
import com.akashiverse.core.player.MediaTrackOption
import org.junit.Assert.*
import org.junit.Test

class AudioChoicesTest {
    private fun source(language: String?, url: String = language.orEmpty()) =
        StreamSource(url, format = StreamFormat.HLS, language = language)

    @Test fun `subtitles and original do not invent English or Japanese audio`() {
        listOf("Subtitulado", "Sub español", "Original", "Sin identificar", null).forEach {
            assertNull(audioLanguageCode(it))
        }
        assertEquals("es-419", audioLanguageCode("Latino"))
        assertEquals("es-ES", audioLanguageCode("Castellano"))
        assertEquals("ja", audioLanguageCode("jpn"))
    }
    @Test fun `alternatives remain visible with a single native track`() {
        val sources = listOf(source("Inglés"), source("Latino"), source("Latino", "mirror"), source("Subtitulado"))
        val tracks = listOf(MediaTrackOption("0:0", "Inglés", true, "en"))
        assertEquals(listOf(1), alternateAudioSources(sources, 0, tracks).map { it.index })
    }
    @Test fun `embedded languages and same url are not offered as alternate servers`() {
        val sources = listOf(source("Inglés", "one"), source("Latino", "one"), source("Japonés", "two"))
        val tracks = listOf(MediaTrackOption("0:0", "Japonés", true, "ja"))
        assertTrue(alternateAudioSources(sources, 0, tracks).isEmpty())
    }
}
