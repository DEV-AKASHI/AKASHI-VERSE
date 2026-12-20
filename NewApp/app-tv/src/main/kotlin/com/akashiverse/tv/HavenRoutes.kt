package com.akashiverse.tv

import android.net.Uri

/**
 * Rutas de navegación de la app de TV. Mismo contrato que móvil: identificadores
 * `tipo:slug` codificados en la ruta y argumentos opcionales del reproductor que se
 * omiten cuando no tienen valor.
 */
object HavenRoutes {
    const val HOME = "home"
    const val MOVIES = "movies"
    const val SERIES = "series"
    const val ANIME = "anime"
    const val UHD_4K = "uhd4k"
    const val SEARCH = "search"
    const val LIVE_TV = "livetv"
    const val SPORTS = "sports"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val EXPLORE = "explore"

    const val MEDIA_ID = "mediaId"
    const val EPISODE_ID = "episodeId"
    const val TITLE = "title"
    const val SECTION_KEY = "sectionKey"

    const val DETAIL_PATTERN = "detail/{$MEDIA_ID}"
    const val PREVIEW_PATTERN = "preview/{$MEDIA_ID}"
    const val SECTION_PATTERN = "section/{$SECTION_KEY}"
    const val PLAYER_PATTERN = "player/{$MEDIA_ID}?$EPISODE_ID={$EPISODE_ID}&$TITLE={$TITLE}"

    fun detail(mediaId: String): String = "detail/${Uri.encode(mediaId)}"
    fun preview(mediaId: String): String = "preview/${Uri.encode(mediaId)}"

    fun section(sectionKey: String): String = "section/${Uri.encode(sectionKey)}"

    fun player(mediaId: String, episodeId: String?, title: String?): String {
        val params = buildList {
            if (!episodeId.isNullOrBlank()) add("$EPISODE_ID=${Uri.encode(episodeId)}")
            if (!title.isNullOrBlank()) add("$TITLE=${Uri.encode(title)}")
        }
        val suffix = if (params.isEmpty()) "" else "?" + params.joinToString("&")
        return "player/${Uri.encode(mediaId)}$suffix"
    }
}
