package com.akashiverse.providers.explore

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.ExploreFeed
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.ProviderInfo
import com.akashiverse.core.model.StreamSource
import com.akashiverse.providers.api.ContentProvider
import com.akashiverse.providers.api.ProviderErrorCode
import com.akashiverse.providers.api.ProviderException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Proveedor multi-fuente aislado para la sección opcional «Explorar» (XVideos, XNXX y Eporner).
 * No se registra en `ProviderRegistry` para evitar que su catálogo aparezca en Inicio o Buscar.
 */
@Singleton
class ExploreProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
) : ContentProvider {

    override val info: ProviderInfo = ProviderInfo(
        id = PROVIDER_ID,
        name = "Explorar",
        isEnabled = true,
    )

    override suspend fun getHomeCatalog(): Result<List<CatalogSection>> =
        getCatalog(feed = ExploreFeed.BEST, page = 1, providerId = null)

    suspend fun getCatalog(
        feed: ExploreFeed = ExploreFeed.BEST,
        page: Int = 1,
        providerId: String? = null,
    ): Result<List<CatalogSection>> = runCatching {
        val sources = resolveTargetSources(providerId, feed)
        val perSource = supervisorScope {
            sources.map { source ->
                async {
                    runCatching { fetchSourceCatalog(source, feed, page) }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrDefault(emptyList())
                }
            }.awaitAll()
        }
        val combined = interleaveUnique(perSource)
        if (combined.isEmpty()) {
            throw ProviderException(
                "No se pudo cargar Explorar en este momento.",
                ProviderErrorCode.NETWORK,
            )
        }
        val sectionTitle = when (feed) {
            ExploreFeed.TOP_DAY -> "Top del día"
            ExploreFeed.UHD_4K -> "4K UHD"
            ExploreFeed.TOP_WEEK -> "Top semanal"
            ExploreFeed.MOST_VIEWED -> "Más vistos"
            ExploreFeed.BEST -> "Lo mejor de lo mejor"
            ExploreFeed.RECENT -> "Más recientes"
        }
        listOf(
            CatalogSection(
                id = "explore-${feed.name.lowercase()}",
                title = sectionTitle,
                items = combined,
            ),
        )
    }

    override suspend fun search(query: String, page: Int): Result<List<MediaItem>> =
        search(query = query, page = page, feed = ExploreFeed.BEST, providerId = null)

    suspend fun search(
        query: String,
        page: Int = 1,
        feed: ExploreFeed = ExploreFeed.BEST,
        providerId: String? = null,
    ): Result<List<MediaItem>> = runCatching {
        val clean = query.trim()
        if (clean.isEmpty()) return@runCatching emptyList()
        val sources = resolveTargetSources(providerId, feed)
        val perSourceResults = supervisorScope {
            sources.map { source ->
                async {
                    runCatching { fetchSourceSearch(source, clean, page, feed) }
                        .onFailure { if (it is CancellationException) throw it }
                }
            }.awaitAll()
        }
        val anySuccess = perSourceResults.any { it.isSuccess }
        if (!anySuccess) {
            throw perSourceResults.firstNotNullOfOrNull { it.exceptionOrNull() }
                ?: ProviderException(
                    "No se pudo completar la búsqueda en Explorar.",
                    ProviderErrorCode.NETWORK,
                )
        }
        interleaveUnique(perSourceResults.mapNotNull { it.getOrNull() })
    }

    override suspend fun getDetail(mediaId: String): Result<MediaDetail> = runCatching {
        val parsed = ExploreIds.decode(mediaId)
            ?: throw ProviderException("El elemento solicitado no es válido.", ProviderErrorCode.NOT_FOUND)
        when (parsed.source) {
            ExploreSource.PORNHUB -> {
                val url = ExploreHtmlParser.detailUrl(parsed.payload, PORNHUB_BASE_URL)
                val (_, html) = fetchTextWithCookies(url, referer = "$PORNHUB_BASE_URL/", cookie = PORNHUB_COOKIE)
                ExploreHtmlParser.parsePornhubDetail(mediaId, html)
            }
            ExploreSource.XVIDEOS -> {
                val (_, html) = fetchFromMirrors(parsed.payload, XVIDEOS_URLS)
                ExploreHtmlParser.parseDetail(mediaId, html, ExploreSource.XVIDEOS)
            }
            ExploreSource.XNXX -> {
                val url = ExploreHtmlParser.detailUrl(parsed.payload, XNXX_BASE_URL)
                val html = fetchText(url)
                ExploreHtmlParser.parseDetail(mediaId, html, ExploreSource.XNXX)
            }
            ExploreSource.JAV_ES -> {
                val url = ExploreHtmlParser.detailUrl(parsed.payload, JAV_ES_BASE_URL)
                val html = fetchText(url, referer = "$JAV_ES_BASE_URL/")
                ExploreHtmlParser.parseJavEsDetail(mediaId, html, pageUrl = url)
            }
            ExploreSource.EPORNER -> {
                val parts = parsed.payload.split('|', limit = 2)
                val videoId = parts[0].trim()
                val jsonText = fetchText("$EPORNER_API_BASE/video/id/?id=$videoId&thumbsize=big&format=json")
                val detail = ExploreHtmlParser.parseEpornerDetailJson(mediaId, jsonText)
                    ?: throw ProviderException("No se pudo leer el detalle en Eporner.", ProviderErrorCode.INVALID_RESPONSE)
                val pageUrl = parts.getOrNull(1)?.trim()?.takeIf { it.startsWith("http") }
                    ?: ExploreHtmlParser.parseEpornerUrlFromDetailJson(jsonText)
                val previewUrl = pageUrl?.let { url ->
                    runCatching {
                        val html = fetchText(url, referer = "$EPORNER_BASE_URL/")
                        ExploreHtmlParser.parseEpornerStreams(html, refererUrl = url)
                            .lastOrNull { !it.quality.orEmpty().contains("AV1", ignoreCase = true) }
                            ?.url
                    }.getOrNull()
                }
                if (!previewUrl.isNullOrBlank()) detail.copy(trailerUrl = previewUrl) else detail
            }
        }
    }

    override suspend fun getStreamSources(episodeIdOrMediaId: String): Result<List<StreamSource>> = runCatching {
        val parsed = ExploreIds.decode(episodeIdOrMediaId)
            ?: throw ProviderException("El elemento solicitado no es válido.", ProviderErrorCode.NOT_FOUND)
        when (parsed.source) {
            ExploreSource.PORNHUB -> {
                val pageUrl = ExploreHtmlParser.detailUrl(parsed.payload, PORNHUB_BASE_URL)
                val (respCookies, html) = fetchTextWithCookies(
                    url = pageUrl,
                    referer = "$PORNHUB_BASE_URL/",
                    cookie = PORNHUB_COOKIE,
                )
                val combinedCookie = buildList {
                    add(PORNHUB_COOKIE)
                    addAll(respCookies)
                }.joinToString("; ")
                val directFromHtml = ExploreHtmlParser.parsePornhubStreams(html, refererUrl = pageUrl)
                val remoteUrls = ExploreHtmlParser.parsePornhubGetMediaUrls(html)
                val fromRemote = remoteUrls.flatMap { mediaUrl ->
                    runCatching {
                        val (_, jsonText) = fetchTextWithCookies(
                            url = mediaUrl,
                            referer = pageUrl,
                            cookie = combinedCookie,
                        )
                        ExploreHtmlParser.parsePornhubGetMediaJson(jsonText, refererUrl = pageUrl)
                    }.getOrDefault(emptyList())
                }
                val merged = (directFromHtml + fromRemote)
                    .distinctBy { it.url }
                    .sortedWith(
                        compareByDescending<StreamSource> { extractQualityHeight(it.quality) }
                            .thenBy { if (it.format == com.akashiverse.core.model.StreamFormat.HLS) 0 else 1 },
                    )
                if (merged.isEmpty()) {
                    throw ProviderException(
                        "No se encontraron streams directos reproducibles en Pornhub.",
                        ProviderErrorCode.NOT_FOUND,
                    )
                }
                merged
            }
            ExploreSource.XVIDEOS -> {
                resolveHtmlStreams(parsed.payload, XVIDEOS_URLS)
            }
            ExploreSource.XNXX -> {
                resolveHtmlStreams(parsed.payload, listOf(XNXX_BASE_URL))
            }
            ExploreSource.JAV_ES -> {
                val pageUrl = ExploreHtmlParser.detailUrl(parsed.payload, JAV_ES_BASE_URL)
                val html = fetchText(pageUrl, referer = "$JAV_ES_BASE_URL/")
                val streams = ExploreHtmlParser.parseJavEsStreams(html, refererUrl = pageUrl)
                    .ifEmpty { ExploreHtmlParser.parseStreams(html, refererUrl = pageUrl) }
                if (streams.isEmpty()) {
                    throw ProviderException(
                        "No se encontraron streams directos reproducibles en JAV Español.",
                        ProviderErrorCode.NOT_FOUND,
                    )
                }
                streams
            }
            ExploreSource.EPORNER -> {
                val parts = parsed.payload.split('|', limit = 2)
                val videoId = parts[0].trim()
                val rawUrl = parts.getOrNull(1)?.trim().orEmpty()
                val pageUrl = rawUrl.takeIf { it.startsWith("http") } ?: run {
                    val jsonText = fetchText("$EPORNER_API_BASE/video/id/?id=$videoId&thumbsize=big&format=json")
                    ExploreHtmlParser.parseEpornerUrlFromDetailJson(jsonText)
                        ?: throw ProviderException("Video no disponible en Eporner.", ProviderErrorCode.NOT_FOUND)
                }
                val html = fetchText(pageUrl, referer = "$EPORNER_BASE_URL/")
                val streams = ExploreHtmlParser.parseEpornerStreams(html, refererUrl = pageUrl)
                    .ifEmpty { ExploreHtmlParser.parseStreams(html, refererUrl = pageUrl) }
                if (streams.isEmpty()) {
                    throw ProviderException(
                        "No se encontraron streams directos reproducibles.",
                        ProviderErrorCode.NOT_FOUND,
                    )
                }
                streams
            }
        }
    }

    suspend fun getRecommendations(
        mediaId: String,
        genres: List<String>,
        title: String,
        limit: Int = 16,
    ): Result<List<MediaItem>> = runCatching {
        val parsed = ExploreIds.decode(mediaId)
        val cleanGenres = genres.map(String::trim)
            .filter { it.length >= 3 && !STOPWORDS.contains(it.lowercase()) }
            .distinct()
        val similarityQuery = cleanGenres.take(2).joinToString(" ")
            .ifBlank { extractTitleKeywords(title) }

        val (directRelated, crossProviderLists) = supervisorScope {
            val relatedDeferred = async {
                runCatching {
                    when (parsed?.source) {
                        ExploreSource.PORNHUB -> {
                            val url = ExploreHtmlParser.detailUrl(parsed.payload, PORNHUB_BASE_URL)
                            val (_, html) = fetchTextWithCookies(url, referer = "$PORNHUB_BASE_URL/", cookie = PORNHUB_COOKIE)
                            ExploreHtmlParser.parsePornhubListing(html)
                        }
                        ExploreSource.XVIDEOS -> {
                            val (_, html) = fetchFromMirrors(parsed.payload, XVIDEOS_URLS)
                            ExploreHtmlParser.parseRelatedFromHtml(html, ExploreSource.XVIDEOS)
                        }
                        ExploreSource.XNXX -> {
                            val url = ExploreHtmlParser.detailUrl(parsed.payload, XNXX_BASE_URL)
                            ExploreHtmlParser.parseRelatedFromHtml(fetchText(url), ExploreSource.XNXX)
                        }
                        ExploreSource.JAV_ES -> {
                            if (similarityQuery.isBlank()) fetchSourceCatalog(ExploreSource.JAV_ES, ExploreFeed.RECENT, 1)
                            else fetchSourceSearch(ExploreSource.JAV_ES, similarityQuery, page = 1, feed = ExploreFeed.BEST)
                        }
                        ExploreSource.EPORNER -> {
                            if (similarityQuery.isBlank()) emptyList()
                            else fetchSourceSearch(ExploreSource.EPORNER, similarityQuery, page = 1, feed = ExploreFeed.BEST)
                        }
                        null -> emptyList()
                    }
                }.getOrDefault(emptyList())
            }

            val crossDeferred = if (similarityQuery.isNotBlank()) {
                AVAILABLE_SOURCES
                    .filter { it != parsed?.source }
                    .map { source ->
                        async {
                            runCatching {
                                fetchSourceSearch(source, similarityQuery, page = 1, feed = ExploreFeed.BEST)
                            }.getOrDefault(emptyList())
                        }
                    }
            } else {
                emptyList()
            }

            relatedDeferred.await() to crossDeferred.awaitAll()
        }

        val targetGenreTokens = cleanGenres.map { it.lowercase() }.toSet()
        val rankedLists = (listOf(directRelated) + crossProviderLists).map { list ->
            list.filter { it.id != mediaId }
                .sortedWith(
                    compareByDescending<MediaItem> { item ->
                        val itemLower = "${item.title} ${item.overview.orEmpty()}".lowercase()
                        targetGenreTokens.count { token -> itemLower.contains(token) }
                    }.thenByDescending { it.rating ?: 0.0 },
                )
        }
        val seenIds = HashSet<String>()
        val seenTitles = HashSet<String>()
        interleaveUnique(rankedLists)
            .filter { item ->
                seenIds.add(item.id) && seenTitles.add(item.title.lowercase().trim())
            }
            .take(limit)
    }

    private suspend fun fetchSourceCatalog(
        source: ExploreSource,
        feed: ExploreFeed,
        page: Int,
    ): List<MediaItem> = when (source) {
        ExploreSource.PORNHUB -> {
            val safePage = page.coerceAtLeast(1)
            val url = if (feed == ExploreFeed.UHD_4K) {
                "$PORNHUB_BASE_URL/video/search?search=4k&hd=1&o=tr&page=$safePage"
            } else {
                val query = when (feed) {
                    ExploreFeed.TOP_DAY -> "o=ht&t=t&hd=1&page=$safePage"
                    ExploreFeed.TOP_WEEK -> "o=mv&t=w&hd=1&page=$safePage"
                    ExploreFeed.MOST_VIEWED -> "o=mv&t=m&hd=1&page=$safePage"
                    ExploreFeed.BEST -> "o=tr&hd=1&page=$safePage"
                    ExploreFeed.RECENT -> "o=cm&hd=1&page=$safePage"
                    ExploreFeed.UHD_4K -> "o=tr&hd=1&page=$safePage"
                }
                "$PORNHUB_BASE_URL/video?$query"
            }
            val (_, html) = fetchTextWithCookies(
                url = url,
                referer = "$PORNHUB_BASE_URL/",
                cookie = PORNHUB_COOKIE,
            )
            ExploreHtmlParser.parsePornhubListing(html)
        }
        ExploreSource.XVIDEOS -> {
            val zeroPage = (page - 1).coerceAtLeast(0)
            val suffix = when (feed) {
                ExploreFeed.TOP_DAY -> if (page <= 1) "/best" else "/new/$zeroPage"
                ExploreFeed.TOP_WEEK -> if (page <= 1) "/verified/videos" else "/?k=verified&sort=views&p=$zeroPage"
                ExploreFeed.MOST_VIEWED -> "/?k=hd&sort=views&p=$zeroPage"
                ExploreFeed.BEST, ExploreFeed.UHD_4K -> "/?k=4k+uhd&sort=rating&p=$zeroPage"
                ExploreFeed.RECENT -> if (page <= 1) "/new/1" else "/new/$page"
            }
            fetchXVideosListingFromMirrors(suffix)
        }
        ExploreSource.XNXX -> {
            val zeroPage = (page - 1).coerceAtLeast(0)
            val path = when (feed) {
                ExploreFeed.TOP_DAY -> if (page <= 1) "/todays-selection" else "/hits/$zeroPage"
                ExploreFeed.TOP_WEEK -> if (page <= 1) "/hits" else "/hits/$zeroPage"
                ExploreFeed.MOST_VIEWED -> "/search/views/hd/$zeroPage"
                ExploreFeed.UHD_4K -> "/search/rating/4k/$zeroPage"
                ExploreFeed.BEST -> if (page <= 1) "/best" else "/search/rating/hd/$zeroPage"
                ExploreFeed.RECENT -> if (page <= 1) "/search/date/hd/0" else "/hits/$page"
            }
            ExploreHtmlParser.parseListing(fetchText("$XNXX_BASE_URL$path"), ExploreSource.XNXX)
        }
        ExploreSource.JAV_ES -> {
            val safePage = page.coerceAtLeast(1)
            val orderBy = when (feed) {
                ExploreFeed.TOP_WEEK, ExploreFeed.MOST_VIEWED -> "modified"
                else -> "date"
            }
            val url = "$JAV_ES_BASE_URL/wp-json/wp/v2/posts?_embed&per_page=24&page=$safePage&orderby=$orderBy"
            ExploreHtmlParser.parseJavEsListingJson(fetchText(url, referer = "$JAV_ES_BASE_URL/"))
        }
        ExploreSource.EPORNER -> {
            val effectivePage = page.coerceAtLeast(1)
            val (queryTerm, order) = when (feed) {
                ExploreFeed.UHD_4K -> "4k" to "top-weekly"
                ExploreFeed.TOP_DAY -> "all" to "top-weekly"
                ExploreFeed.TOP_WEEK -> "all" to "top-monthly"
                ExploreFeed.MOST_VIEWED -> "all" to "most-popular"
                ExploreFeed.BEST -> "all" to "top-rated"
                ExploreFeed.RECENT -> "all" to "latest"
            }
            val url = "$EPORNER_API_BASE/video/search/?query=$queryTerm&per_page=24&page=$effectivePage&thumbsize=big&order=$order&gay=0&lq=0&format=json"
            ExploreHtmlParser.parseEpornerListingJson(fetchText(url))
        }
    }

    private suspend fun fetchSourceSearch(
        source: ExploreSource,
        query: String,
        page: Int,
        feed: ExploreFeed,
    ): List<MediaItem> {
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val zeroPage = (page - 1).coerceAtLeast(0)
        return when (source) {
            ExploreSource.PORNHUB -> {
                val safePage = page.coerceAtLeast(1)
                val order = when (feed) {
                    ExploreFeed.RECENT -> "mr"
                    ExploreFeed.MOST_VIEWED -> "mv"
                    ExploreFeed.TOP_DAY, ExploreFeed.TOP_WEEK -> "ht"
                    ExploreFeed.BEST, ExploreFeed.UHD_4K -> "tr"
                }
                val (_, html) = fetchTextWithCookies(
                    url = "$PORNHUB_BASE_URL/video/search?search=$encoded&hd=1&o=$order&page=$safePage",
                    referer = "$PORNHUB_BASE_URL/",
                    cookie = PORNHUB_COOKIE,
                )
                ExploreHtmlParser.parsePornhubListing(html)
            }
            ExploreSource.XVIDEOS -> {
                val sort = when (feed) {
                    ExploreFeed.RECENT -> "uploaddate"
                    ExploreFeed.MOST_VIEWED -> "views"
                    else -> "rating"
                }
                fetchXVideosListingFromMirrors("/?k=$encoded&p=$zeroPage&sort=$sort")
            }
            ExploreSource.XNXX -> {
                val sortSeg = when (feed) {
                    ExploreFeed.RECENT -> "date"
                    ExploreFeed.MOST_VIEWED -> "views"
                    else -> "rating"
                }
                val url = "$XNXX_BASE_URL/search/$sortSeg/$encoded/$zeroPage"
                ExploreHtmlParser.parseListing(fetchText(url), ExploreSource.XNXX)
            }
            ExploreSource.JAV_ES -> {
                val safePage = page.coerceAtLeast(1)
                val url = "$JAV_ES_BASE_URL/wp-json/wp/v2/posts?_embed&per_page=24&page=$safePage&search=$encoded"
                ExploreHtmlParser.parseJavEsListingJson(fetchText(url, referer = "$JAV_ES_BASE_URL/"))
            }
            ExploreSource.EPORNER -> {
                val order = when (feed) {
                    ExploreFeed.RECENT -> "latest"
                    ExploreFeed.MOST_VIEWED -> "most-popular"
                    ExploreFeed.TOP_WEEK, ExploreFeed.TOP_DAY, ExploreFeed.UHD_4K -> "top-weekly"
                    ExploreFeed.BEST -> "top-rated"
                }
                val searchTerm = if (feed == ExploreFeed.UHD_4K && !query.contains("4k", ignoreCase = true)) {
                    URLEncoder.encode("$query 4k", StandardCharsets.UTF_8.name())
                } else {
                    encoded
                }
                val url = "$EPORNER_API_BASE/video/search/?query=$searchTerm&per_page=24&page=${page.coerceAtLeast(1)}&thumbsize=big&order=$order&gay=0&lq=0&format=json"
                ExploreHtmlParser.parseEpornerListingJson(fetchText(url))
            }
        }
    }

    private suspend fun fetchXVideosListingFromMirrors(suffix: String): List<MediaItem> {
        var anySuccess = false
        var lastError: ProviderException? = null
        for (base in XVIDEOS_URLS) {
            try {
                val items = ExploreHtmlParser.parseListing(fetchText("$base$suffix"), ExploreSource.XVIDEOS)
                anySuccess = true
                if (items.isNotEmpty()) return items
            } catch (e: CancellationException) {
                throw e
            } catch (e: ProviderException) {
                lastError = e
            }
        }
        if (anySuccess) return emptyList()
        throw lastError ?: ProviderException(
            "No se pudo cargar Explorar en este momento.",
            ProviderErrorCode.NETWORK,
        )
    }

    private suspend fun resolveHtmlStreams(
        path: String,
        mirrors: List<String>,
    ): List<StreamSource> {
        var lastError: ProviderException? = null
        val urls = if (path.startsWith("http", ignoreCase = true)) {
            listOf(path)
        } else {
            mirrors.map { baseUrl -> ExploreHtmlParser.detailUrl(path, baseUrl) }
        }
        for (url in urls) {
            try {
                val html = fetchText(url)
                val sources = ExploreHtmlParser.parseStreams(html, refererUrl = url)
                if (sources.isNotEmpty()) return sources
            } catch (e: CancellationException) {
                throw e
            } catch (e: ProviderException) {
                lastError = e
            }
        }
        throw lastError ?: ProviderException(
            "No se encontraron streams directos reproducibles.",
            ProviderErrorCode.NOT_FOUND,
        )
    }

    private suspend fun fetchFromMirrors(
        path: String,
        mirrors: List<String>,
    ): Pair<String, String> {
        val urls = if (path.startsWith("http", ignoreCase = true)) {
            listOf(path)
        } else {
            mirrors.map { baseUrl -> ExploreHtmlParser.detailUrl(path, baseUrl) }
        }
        var lastError: ProviderException? = null
        for (url in urls) {
            try {
                return url to fetchText(url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ProviderException) {
                lastError = e
            }
        }
        throw lastError ?: ProviderException(
            "No se pudo cargar la ficha en Explorar.",
            ProviderErrorCode.NETWORK,
        )
    }

    private suspend fun fetchText(url: String, referer: String? = null): String =
        fetchTextWithCookies(url, referer = referer, cookie = null).second

    private suspend fun fetchTextWithCookies(
        url: String,
        referer: String? = null,
        cookie: String? = null,
    ): Pair<List<String>, String> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "es-MX,es;q=0.9,en;q=0.8")
            .apply {
                if (!referer.isNullOrBlank()) header("Referer", referer)
                if (!cookie.isNullOrBlank()) header("Cookie", cookie)
            }
            .build()
        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val code = if (response.code == 404) {
                        ProviderErrorCode.NOT_FOUND
                    } else {
                        ProviderErrorCode.NETWORK
                    }
                    throw ProviderException(
                        "No se pudo obtener respuesta de Explorar (código ${response.code}).",
                        code,
                    )
                }
                val respCookies = response.headers("Set-Cookie")
                    .mapNotNull { it.substringBefore(';').trim().takeIf(String::isNotEmpty) }
                respCookies to response.body?.string().orEmpty()
            }
        } catch (e: IOException) {
            throw ProviderException(
                "No se pudo conectar con Explorar. Verifica tu conexión e intenta de nuevo.",
                ProviderErrorCode.NETWORK,
                e,
            )
        }
    }

    private fun extractQualityHeight(quality: String?): Int {
        val text = quality?.lowercase().orEmpty()
        return when {
            "2160" in text || "4k" in text -> 2160
            "1440" in text || "2k" in text -> 1440
            "1080" in text -> 1080
            "720" in text -> 720
            "480" in text -> 480
            "360" in text -> 360
            "240" in text -> 240
            else -> 720
        }
    }

    private fun resolveTargetSources(providerId: String?, feed: ExploreFeed = ExploreFeed.BEST): List<ExploreSource> {
        val clean = providerId?.trim()?.takeIf { it.isNotEmpty() }
        if (clean != null) {
            return AVAILABLE_SOURCES.filter { it.providerId == clean }.ifEmpty { AVAILABLE_SOURCES }
        }
        // En el feed exclusivo 4K UHD consultamos solo fuentes con entrega real 2160p (Eporner 4K + Pornhub 4K).
        if (feed == ExploreFeed.UHD_4K) {
            return listOf(ExploreSource.EPORNER, ExploreSource.PORNHUB)
        }
        return AVAILABLE_SOURCES
    }

    private fun interleaveUnique(lists: List<List<MediaItem>>): List<MediaItem> {
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        if (maxLen == 0) return emptyList()
        val seen = HashSet<String>()
        val result = ArrayList<MediaItem>(lists.sumOf { it.size })
        val indices = IntArray(lists.size)
        var progressed = true
        while (progressed) {
            progressed = false
            for (listIdx in lists.indices) {
                val list = lists[listIdx]
                // Prioridad 2:1 para la fuente principal (Pornhub) cuando encabeza los resultados
                val weight = if (listIdx == 0 && list.firstOrNull()?.providerId == PORNHUB_PROVIDER_ID) 2 else 1
                repeat(weight) {
                    val cur = indices[listIdx]
                    if (cur < list.size) {
                        indices[listIdx] = cur + 1
                        progressed = true
                        val item = list[cur]
                        if (seen.add(item.id)) {
                            result += item
                        }
                    }
                }
            }
        }
        return result
    }

    private fun extractTitleKeywords(title: String): String =
        title.lowercase()
            .replace(Regex("[^a-z0-9áéíóúñ\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 4 && !STOPWORDS.contains(it) }
            .distinct()
            .take(3)
            .joinToString(" ")

    companion object {
        const val PORNHUB_PROVIDER_ID = "explore_ph"
        const val PROVIDER_ID = "explore_xv"
        const val XNXX_PROVIDER_ID = "explore_xn"
        const val EPORNER_PROVIDER_ID = "explore_ep"
        const val JAV_ES_PROVIDER_ID = "explore_je"
        val AVAILABLE_SOURCES: List<ExploreSource> = ExploreSource.entries

        private const val PORNHUB_BASE_URL = "https://es.pornhub.com"
        private const val PORNHUB_COOKIE = "accessAgeDisclaimerPH=1; age_verified=1"
        private val XVIDEOS_URLS = listOf("https://www.xvideos.es", "https://www.xvideos.com")
        private const val XNXX_BASE_URL = "https://www.xnxx.com"
        private const val EPORNER_BASE_URL = "https://www.eporner.com"
        private const val EPORNER_API_BASE = "https://www.eporner.com/api/v2"
        private const val JAV_ES_BASE_URL = "https://javenspanish.com"

        internal const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

        private val STOPWORDS = setOf(
            "para", "como", "esta", "este", "con", "del", "las", "los", "una", "por",
            "with", "from", "that", "this", "porn", "video", "free", "full", "hard",
        )
    }
}
