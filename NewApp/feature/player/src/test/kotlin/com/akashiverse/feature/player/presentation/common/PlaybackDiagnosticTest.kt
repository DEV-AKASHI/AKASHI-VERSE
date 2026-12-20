package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.player.PlayerState
import org.junit.Assert.*
import org.junit.Test

class PlaybackDiagnosticTest {
    @Test fun `diagnostic contains useful playback state without signed URLs headers or raw errors`() {
        val source = StreamSource("https://cdn.test/movie.mp4?token=SECRET", format = StreamFormat.MP4,
            headers = mapOf("Authorization" to "Bearer SECRET"))
        val state = PlayerUiState(title = "Una película https://other.test?token=SECRET", sources = listOf(source),
            player = PlayerState(positionMs = 300_000L, durationMs = 900_000L, videoHeightPx = 1080,
                error = "Authorization=SECRET at https://bad.test"))
        val report = playbackDiagnostic(state)
        assertTrue(report.contains("1080p"))
        assertTrue(report.contains("300s / 900s"))
        assertFalse(report.contains("SECRET"))
        assertFalse(report.contains("https://"))
        assertFalse(report.contains("Authorization"))
    }

    @Test fun `diagnostic reports 0 de 0 when no stream sources were resolved`() {
        val state = PlayerUiState(
            title = "A Returner's Magic Should Be Special · T1 · Cap. 2",
            sources = emptyList(),
            selectedIndex = 0,
            error = "Contenido no disponible",
        )
        val report = playbackDiagnostic(state)
        assertTrue(report.contains("Fuente: 0 de 0"))
        assertFalse(report.contains("Fuente: 1 de 0"))
    }
}
