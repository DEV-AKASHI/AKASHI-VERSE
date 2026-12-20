package com.akashiverse.providers.peliapi

import com.akashiverse.core.model.MediaType

/**
 * Identificadores compuestos: `tipo:slug`, `tipo@provider:slug` y `...:sX:eY` para episodios.
 * Conservar el proveedor dentro del id permite que Favoritos e Historial consulten el
 * extractor correcto sin depender de caché en memoria.
 */
internal object PeliapiIds {
    private const val SEPARATOR = ":"
    private const val PROVIDER_SEPARATOR = "@"

    data class Parsed(
        val type: MediaType,
        val slug: String,
        val provider: String? = null,
        val season: Int? = null,
        val episode: Int? = null,
    )

    fun media(type: MediaType, slug: String, provider: String? = null): String {
        val cleanSlug = slug.trim().trimStart('/')
        val cleanProvider = provider?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val prefix = if (cleanProvider != null) {
            "${type.name.lowercase()}$PROVIDER_SEPARATOR$cleanProvider"
        } else {
            type.name.lowercase()
        }
        return "$prefix$SEPARATOR$cleanSlug"
    }

    fun episode(
        type: MediaType,
        slug: String,
        season: Int,
        episode: Int,
        provider: String? = null,
    ): String = "${media(type, slug, provider)}${SEPARATOR}s$season${SEPARATOR}e$episode"

    fun parse(id: String): Parsed? {
        val cleanId = id.substringBefore('#')
        val sepIndex = cleanId.indexOf(SEPARATOR)
        if (sepIndex <= 0 || sepIndex == cleanId.lastIndex) return null

        val head = cleanId.substring(0, sepIndex)
        val tail = cleanId.substring(sepIndex + 1)
        if (tail.isBlank()) return null

        val typePart = head.substringBefore(PROVIDER_SEPARATOR)
        val provider = head.substringAfter(PROVIDER_SEPARATOR, "").takeIf { it.isNotBlank() }
        val type = typePart.toMediaTypeOrNull() ?: return null

        val tailParts = tail.split(SEPARATOR)
        if (tailParts.size >= 3) {
            val season = tailParts[tailParts.size - 2].removePrefix("s").toIntOrNull()
            val episode = tailParts[tailParts.size - 1].removePrefix("e").toIntOrNull()
            if (season != null && episode != null) {
                val slug = tailParts.dropLast(2).joinToString(SEPARATOR)
                if (slug.isNotBlank()) {
                    return Parsed(
                        type = type,
                        slug = slug,
                        provider = provider,
                        season = season,
                        episode = episode,
                    )
                }
            }
        }

        return Parsed(type = type, slug = tail, provider = provider)
    }
}

internal fun String?.toMediaType(): MediaType = when (this?.lowercase()) {
    "series", "serie" -> MediaType.SERIES
    "anime" -> MediaType.ANIME
    "live", "tv" -> MediaType.LIVE
    else -> MediaType.MOVIE
}

internal fun String?.toMediaTypeOrNull(): MediaType? = when (this?.lowercase()) {
    "movie", "pelicula" -> MediaType.MOVIE
    "series", "serie" -> MediaType.SERIES
    "anime" -> MediaType.ANIME
    "live", "tv" -> MediaType.LIVE
    else -> null
}

internal val MediaType.apiValue: String
    get() = when (this) {
        MediaType.MOVIE -> "movie"
        MediaType.SERIES -> "series"
        MediaType.ANIME -> "anime"
        MediaType.LIVE -> "live"
    }
