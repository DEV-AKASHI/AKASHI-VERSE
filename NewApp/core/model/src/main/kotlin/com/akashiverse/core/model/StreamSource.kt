package com.akashiverse.core.model

/** Subtítulo externo (`.vtt` o `.srt`) asociado a un stream. */
data class SubtitleSpec(
    val url: String,
    val language: String? = null,
    val label: String? = null,
)

/** URL directa reproducible por Media3. Sin WebView ni páginas intermedias. */
data class StreamSource(
    val url: String,
    val quality: String? = null,
    val format: StreamFormat,
    val language: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleSpec> = emptyList(),
)
