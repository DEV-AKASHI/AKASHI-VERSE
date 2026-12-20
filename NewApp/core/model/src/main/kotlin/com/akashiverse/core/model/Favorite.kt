package com.akashiverse.core.model

/** Entrada unificada de favoritos (VOD o canal IPTV). */
data class Favorite(
    val id: String,
    val kind: FavoriteKind,
    val title: String,
    val imageUrl: String? = null,
    val targetUrl: String? = null,
    val group: String? = null,
)
