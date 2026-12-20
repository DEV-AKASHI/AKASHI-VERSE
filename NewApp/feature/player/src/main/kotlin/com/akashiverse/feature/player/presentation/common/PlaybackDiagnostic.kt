package com.akashiverse.feature.player.presentation.common

/** Deliberately excludes stream URLs, request headers, profile names and raw exception messages. */
internal fun playbackDiagnostic(state: PlayerUiState): String = buildString {
    val safeTitle = state.title.orEmpty().replace(Regex("https?://\\S+", RegexOption.IGNORE_CASE), "[enlace omitido]")
        .filterNot(Char::isISOControl).take(120)
    appendLine("HAVEN · Diagnóstico de reproducción")
    appendLine("Contenido: ${safeTitle.ifBlank { "Sin título" }}")
    appendLine("Tipo: ${state.detail?.type?.name ?: "VOD"}")
    appendLine("Posición: ${state.player.positionMs / 1000}s / ${state.player.durationMs / 1000}s")
    appendLine("Video actual: ${state.player.videoHeightPx.takeIf { it > 0 }?.let { "${it}p" } ?: "sin detectar"}")
    appendLine("Máxima detectada: ${state.player.maxVideoHeightPx.takeIf { it > 0 }?.let { "${it}p" } ?: "sin detectar"}")
    val sourceLine = if (state.sources.isEmpty()) {
        "0 de 0"
    } else {
        "${(state.selectedIndex + 1).coerceIn(1, state.sources.size)} de ${state.sources.size}"
    }
    appendLine("Fuente: $sourceLine")
    appendLine("Audio: ${state.player.audioTracks.firstOrNull { it.selected }?.languageTag?.takeIf { it.matches(Regex("[a-zA-Z0-9-]{2,16}")) } ?: "sin identificar"}")
    appendLine("Subtítulos: ${if (state.player.subtitlesEnabled) "activados" else "desactivados"}")
    append("Estado: " + when {
        state.error != null || state.player.error != null -> "error de reproducción"
        state.player.isSwitchingPlayback -> "aplicando cambio"
        state.isLoading || state.player.isBuffering -> "cargando"
        state.player.isPlaying -> "reproduciendo"
        else -> "pausado"
    })
}
