package com.akashiverse.core.data

/**
 * Normaliza las etiquetas heterogéneas de categorías y grupos de listas IPTV públicas
 * (español, inglés, mayúsculas/minúsculas, variantes como "Entretenimiento Latino",
 * "Generalistas", etc.) en un conjunto canónico y limpio de 8 categorías principales.
 */
object ChannelCategoryNormalizer {
    const val GENERAL = "General"
    const val NOTICIAS = "Noticias"
    const val DEPORTES = "Deportes"
    const val PELICULAS = "Películas"
    const val SERIES = "Series"
    const val ANIME = "Anime"
    const val INFANTIL = "Infantil"
    const val MUSICA = "Música"

    val CANONICAL_ORDER: List<String> = listOf(
        GENERAL,
        NOTICIAS,
        DEPORTES,
        PELICULAS,
        SERIES,
        ANIME,
        INFANTIL,
        MUSICA,
    )

    fun normalize(rawGroup: String?, channelName: String = ""): String {
        val group = rawGroup?.trim()?.lowercase().orEmpty()
        val name = channelName.trim().lowercase()

        return when {
            // Anime / Animación
            group.contains("anime") || group.contains("animac") || group.contains("animation") ||
                name.contains("anime") -> ANIME

            // Deportes / Sports
            group.contains("deport") || group.contains("sport") || group.contains("futbol") ||
                group.contains("fútbol") || group.contains("fifa") || group.contains("espn") ||
                group.contains("fox sport") || name.contains("deport") || name.contains("sports") -> DEPORTES

            // Noticias / News
            group.contains("noticia") || group.contains("news") || group.contains("informati") ||
                group.contains("cnn") || group.contains("24h") || group.contains("24 horas") ||
                name.contains("noticia") || name.contains("news") || name.contains("cnn") ||
                name.contains("24 horas") || name.contains("24h") -> NOTICIAS

            // Infantil / Kids
            group.contains("infantil") || group.contains("kid") || group.contains("niño") ||
                group.contains("cartoon") || group.contains("disney") || group.contains("junior") ||
                name.contains("kids") || name.contains("cartoon") || name.contains("junior") -> INFANTIL

            // Música / Music
            group.contains("music") || group.contains("músic") || group.contains("radio") ||
                group.contains("mtv") || name.contains("music") || name.contains("música") -> MUSICA

            // Series / Series TV
            group.contains("serie") || group.contains("novela") || group.contains("drama") -> SERIES

            // Películas / Cine / Movies
            group.contains("pelicula") || group.contains("película") || group.contains("cine") ||
                group.contains("movie") || group.contains("cinema") || group.contains("film") -> PELICULAS

            // General / Entretenimiento / Variedades / México / TV abierta
            group.contains("entreten") || group.contains("variedad") || group.contains("general") ||
                group.contains("mexico") || group.contains("méxico") || group.contains("latam") ||
                group.contains("en vivo") || group.isNotBlank() -> GENERAL

            else -> GENERAL
        }
    }
}
