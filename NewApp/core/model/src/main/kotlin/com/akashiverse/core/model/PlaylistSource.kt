package com.akashiverse.core.model

/** Configuración de una fuente de lista M3U/M3U8 aportada por el usuario. */
data class PlaylistSource(
    val id: String,
    val name: String,
    val kind: PlaylistSourceKind,
    val url: String? = null,
    val filePath: String? = null,
    val rawText: String? = null,
    val isEnabled: Boolean = true,
    val lastUpdatedMs: Long? = null,
)
