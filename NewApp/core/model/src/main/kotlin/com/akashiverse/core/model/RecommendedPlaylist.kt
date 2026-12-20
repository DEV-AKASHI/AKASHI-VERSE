package com.akashiverse.core.model

/** Temática de una lista pública sugerida por la app. */
enum class RecommendedPlaylistCategory(val label: String) {
    MEXICO("México"),
    NEWS("Noticias"),
    SPORTS("Deportes"),
    ENTERTAINMENT("Entretenimiento"),
    GENERAL("General"),
}

/**
 * Lista M3U pública que la app sugiere en Ajustes.
 *
 * Solo se agrega cuando el usuario lo pide: la app nunca importa estas listas de forma
 * silenciosa. [id] es estable y sirve como id de [PlaylistSource], de modo que una lista
 * recomendada se puede refrescar o quitar como cualquier otra.
 */
data class RecommendedPlaylist(
    val id: String,
    val name: String,
    val provider: String,
    val category: RecommendedPlaylistCategory,
    val description: String,
    val url: String,
    val repositoryUrl: String,
) {
    /** Convierte la sugerencia en una fuente remota lista para guardar. */
    fun toPlaylistSource(): PlaylistSource = PlaylistSource(
        id = id,
        name = name,
        kind = PlaylistSourceKind.REMOTE_URL,
        url = url,
    )
}

/**
 * Catálogo curado de listas IPTV abiertas (noviembre 2026).
 *
 * Se prefieren listas verificadas y de tamaño contenido. La lista completa de `iptv-org`
 * se incluye aparte porque tarda más en descargar y guardar; no se activa sola.
 */
object RecommendedPlaylists {
    private const val IPTV_ORG_REPO = "https://github.com/iptv-org/iptv"
    private const val FREECASTHUB_REPO = "https://github.com/freecasthub/public-iptv"
    private const val NEXONIC_REPO = "https://github.com/Shahrukhalid/nexonic-iptv"
    private const val LEGALSTREAM_REPO = "https://github.com/notanewbie/LegalStream"

    private const val IPTV_ORG_BASE = "https://iptv-org.github.io/iptv"
    private const val FREECASTHUB_BASE =
        "https://raw.githubusercontent.com/freecasthub/public-iptv/main"
    private const val NEXONIC_BASE =
        "https://raw.githubusercontent.com/Shahrukhalid/nexonic-iptv/main/playlists"
    private const val LEGALSTREAM_BASE =
        "https://raw.githubusercontent.com/notanewbie/LegalStream/master/packages"

    /** Orden deliberado: primero México y lo esencial, al final los catálogos completos. */
    val all: List<RecommendedPlaylist> = listOf(
        RecommendedPlaylist(
            id = "iptv-org:mx",
            name = "iptv-org · México",
            provider = "iptv-org",
            category = RecommendedPlaylistCategory.MEXICO,
            description = "Canales abiertos mexicanos del proyecto comunitario iptv-org.",
            url = "$IPTV_ORG_BASE/countries/mx.m3u",
            repositoryUrl = IPTV_ORG_REPO,
        ),
        RecommendedPlaylist(
            id = "iptv-org:sports",
            name = "iptv-org · Deportes",
            provider = "iptv-org",
            category = RecommendedPlaylistCategory.SPORTS,
            description = "Señales deportivas internacionales disponibles en abierto.",
            url = "$IPTV_ORG_BASE/categories/sports.m3u",
            repositoryUrl = IPTV_ORG_REPO,
        ),
        RecommendedPlaylist(
            id = "iptv-org:news",
            name = "iptv-org · Noticias",
            provider = "iptv-org",
            category = RecommendedPlaylistCategory.NEWS,
            description = "Cadenas de noticias internacionales en directo.",
            url = "$IPTV_ORG_BASE/categories/news.m3u",
            repositoryUrl = IPTV_ORG_REPO,
        ),
        RecommendedPlaylist(
            id = "freecasthub:all",
            name = "FreeCastHub · Canales públicos",
            provider = "FreeCastHub",
            category = RecommendedPlaylistCategory.GENERAL,
            description = "Selección curada de canales FAST gratuitos y oficiales.",
            url = "$FREECASTHUB_BASE/playlist.m3u",
            repositoryUrl = FREECASTHUB_REPO,
        ),
        RecommendedPlaylist(
            id = "freecasthub:news",
            name = "FreeCastHub · Noticias",
            provider = "FreeCastHub",
            category = RecommendedPlaylistCategory.NEWS,
            description = "Noticias 24/7 de fuentes públicas.",
            url = "$FREECASTHUB_BASE/news.m3u",
            repositoryUrl = FREECASTHUB_REPO,
        ),
        RecommendedPlaylist(
            id = "freecasthub:sports",
            name = "FreeCastHub · Deportes",
            provider = "FreeCastHub",
            category = RecommendedPlaylistCategory.SPORTS,
            description = "Deporte gratuito de federaciones y marcas oficiales.",
            url = "$FREECASTHUB_BASE/sports.m3u",
            repositoryUrl = FREECASTHUB_REPO,
        ),
        RecommendedPlaylist(
            id = "nexonic:verified",
            name = "Nexonic · Verificados",
            provider = "Nexonic",
            category = RecommendedPlaylistCategory.GENERAL,
            description = "Canales comprobados por Nexonic en las últimas 48 horas.",
            url = "$NEXONIC_BASE/verified.m3u",
            repositoryUrl = NEXONIC_REPO,
        ),
        RecommendedPlaylist(
            id = "nexonic:mx",
            name = "Nexonic · México",
            provider = "Nexonic",
            category = RecommendedPlaylistCategory.MEXICO,
            description = "Canales mexicanos verificados por país.",
            url = "$NEXONIC_BASE/countries/mx.m3u",
            repositoryUrl = NEXONIC_REPO,
        ),
        RecommendedPlaylist(
            id = "nexonic:news",
            name = "Nexonic · Noticias",
            provider = "Nexonic",
            category = RecommendedPlaylistCategory.NEWS,
            description = "Informativos internacionales con verificación automática.",
            url = "$NEXONIC_BASE/categories/news.m3u",
            repositoryUrl = NEXONIC_REPO,
        ),
        RecommendedPlaylist(
            id = "legalstream:news",
            name = "LegalStream · Noticias",
            provider = "LegalStream",
            category = RecommendedPlaylistCategory.NEWS,
            description = "Canales de noticias legales y gratuitos de LegalStream.",
            url = "$LEGALSTREAM_BASE/news/live.m3u8",
            repositoryUrl = LEGALSTREAM_REPO,
        ),
        RecommendedPlaylist(
            id = "legalstream:sports",
            name = "LegalStream · Deportes",
            provider = "LegalStream",
            category = RecommendedPlaylistCategory.SPORTS,
            description = "Eventos y canales deportivos de emisión libre.",
            url = "$LEGALSTREAM_BASE/sports/live.m3u8",
            repositoryUrl = LEGALSTREAM_REPO,
        ),
        RecommendedPlaylist(
            id = "legalstream:entertainment",
            name = "LegalStream · Entretenimiento",
            provider = "LegalStream",
            category = RecommendedPlaylistCategory.ENTERTAINMENT,
            description = "Cine, series, música y estilo de vida en abierto.",
            url = "$LEGALSTREAM_BASE/entertainment/general.m3u8",
            repositoryUrl = LEGALSTREAM_REPO,
        ),
        RecommendedPlaylist(
            id = "nexonic:all",
            name = "Nexonic · Catálogo completo",
            provider = "Nexonic",
            category = RecommendedPlaylistCategory.GENERAL,
            description = "Todos los países y temáticas; la primera carga tarda más.",
            url = "$NEXONIC_BASE/all.m3u",
            repositoryUrl = NEXONIC_REPO,
        ),
        RecommendedPlaylist(
            id = "iptv-org:all",
            name = "iptv-org · Catálogo completo",
            provider = "iptv-org",
            category = RecommendedPlaylistCategory.GENERAL,
            description = "Miles de canales de todo el mundo; descarga y guardado lentos.",
            url = "$IPTV_ORG_BASE/index.m3u",
            repositoryUrl = IPTV_ORG_REPO,
        ),
    )

    fun byId(id: String): RecommendedPlaylist? = all.firstOrNull { it.id == id }
}
