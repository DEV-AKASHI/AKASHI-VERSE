package com.akashiverse.core.model

/** Modelo de dominio de un canal IPTV, independiente del formato M3U. */
data class Channel(
    val id: String,
    val name: String,
    val url: String,
    val tvgId: String? = null,
    val tvgName: String? = null,
    val logoUrl: String? = null,
    val group: String? = null,
    /** Headers requeridos por algunas fuentes HLS (por ejemplo Referer/User-Agent). */
    val headers: Map<String, String> = emptyMap(),
)
