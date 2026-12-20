package com.akashiverse.providers.peliapi

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.ProviderCapabilities
import com.akashiverse.core.model.ProviderInfo
import com.akashiverse.core.model.StreamSource
import com.akashiverse.providers.api.ContentProvider
import com.akashiverse.providers.api.ProviderErrorCode
import com.akashiverse.providers.api.ProviderException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import retrofit2.HttpException
import java.io.IOException

/** Proveedor de pruebas sobre la API local peliapi. Nunca devuelve HTML ni WebView. */
class PeliapiProvider(
    private val api: PeliapiApi,
    override val info: ProviderInfo = DEFAULT_INFO,
) : ContentProvider {

    override suspend fun getHomeCatalog(): Result<List<CatalogSection>> = safeCall {
        val types = listOf(MediaType.MOVIE, MediaType.SERIES, MediaType.ANIME)
        supervisorScope {
            val updates = async { fetchEpisodeUpdates() }
            val uhd4k = async { fetchUhd4kSection() }
            val sections = types.map { type -> async { fetchSection(type) } }
                .awaitAll()
                .filterNotNull()
            val combined = updates.await() + listOfNotNull(uhd4k.await()) + sections
            if (combined.isEmpty()) {
                throw ProviderException(
                    "Estamos teniendo dificultades con la conexión del servidor. Intenta de nuevo en unos momentos.",
                    ProviderErrorCode.INVALID_RESPONSE,
                )
            }
            combined
        }
    }

    override suspend fun search(query: String, page: Int): Result<List<MediaItem>> = safeCall {
        if (query.isBlank()) {
            throw ProviderException("Consulta de búsqueda vacía", ProviderErrorCode.INVALID_RESPONSE)
        }
        val response = api.search(query.trim(), page)
        requireSuccess(response)
        val rawItems = response.data.orEmpty().mapNotNull(PeliapiMapper::mediaItem)
        deduplicateMediaItems(rawItems)
    }

    override suspend fun discover(
        type: MediaType?,
        genre: String?,
        year: Int?,
        sort: String?,
        page: Int,
    ): Result<List<MediaItem>> = safeCall {
        val genreSlug = genre?.trim()?.takeIf { it.isNotEmpty() }?.let(::toGenreSlug)
        val response = api.catalog(
            type = type?.apiValue ?: "all",
            genre = genreSlug,
            page = page,
            year = year,
            sort = sort,
        )
        requireSuccess(response)
        val rawItems = response.data?.items.orEmpty().mapNotNull(PeliapiMapper::mediaItem)
        deduplicateMediaItems(rawItems)
    }

    override suspend fun getDetail(mediaId: String): Result<MediaDetail> = safeCall {
        val parsed = PeliapiIds.parse(mediaId)
            ?: throw ProviderException("Id de contenido no válido", ProviderErrorCode.UNSUPPORTED)
        val response = fetchInfoCached(parsed.slug, parsed.type.apiValue, parsed.provider)
        requireSuccess(response)
        val detail = PeliapiMapper.detail(
            dto = response.data
                ?: throw ProviderException("Detalle vacío", ProviderErrorCode.INVALID_RESPONSE),
            fallbackProvider = parsed.provider ?: response.source,
        ) ?: throw ProviderException("Detalle sin título", ProviderErrorCode.INVALID_RESPONSE)

        if (detail.posterUrl.isNullOrBlank()) {
            val fallbackPoster = attempt {
                api.search(detail.title, 1).data.orEmpty()
                    .firstOrNull {
                        !it.poster.isNullOrBlank() && normalizeTitle(PeliapiMapper.cleanTitle(it.title)) == normalizeTitle(detail.title) &&
                            it.type.toMediaTypeOrNull() == detail.type && (it.year == null || detail.year == null || it.year == detail.year)
                    }
                    ?.poster
            }.getOrNull()
            if (!fallbackPoster.isNullOrBlank()) {
                return@safeCall detail.copy(
                    posterUrl = fallbackPoster,
                    backdropUrl = detail.backdropUrl ?: fallbackPoster,
                )
            }
        }
        detail
    }

    private data class CachedInfo(val response: ApiEnvelope<InfoDto>, val cachedAtMs: Long)
    private val infoCache = java.util.concurrent.ConcurrentHashMap<String, CachedInfo>()
    private val previewCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    private suspend fun fetchInfoCached(slug: String, type: String, provider: String?): ApiEnvelope<InfoDto> {
        val key = "${provider.orEmpty()}:$type:$slug"
        val now = System.currentTimeMillis()
        infoCache[key]?.takeIf { now - it.cachedAtMs < INFO_CACHE_TTL_MS }?.let { return it.response }
        val response = api.info(slug, type, provider)
        if (response.success && response.data != null) {
            if (infoCache.size >= 100) infoCache.clear()
            infoCache[key] = CachedInfo(response, now)
        }
        return response
    }

    override suspend fun resolvePreviewUrl(
        title: String,
        type: MediaType,
        year: Int?,
    ): String? {
        val clean = title.trim()
        if (clean.length < 2) return null
        val cacheKey = "${type.apiValue}:${clean.lowercase()}:${year ?: ""}"
        previewCache[cacheKey]?.let { cached ->
            return cached.takeIf { it.isNotEmpty() }
        }
        val resolved = attempt {
            api.preview(title = clean, type = type.apiValue, year = year)
                .data
                ?.previewUrl
                ?.trim()
                ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        }.getOrNull()
        previewCache[cacheKey] = resolved.orEmpty()
        return resolved
    }

    override suspend fun getStreamSources(episodeIdOrMediaId: String): Result<List<StreamSource>> = safeCall {
        val rawParsed = PeliapiIds.parse(episodeIdOrMediaId)
            ?: throw ProviderException("Id de contenido no válido", ProviderErrorCode.UNSUPPORTED)
        val parsed = if (
            (rawParsed.type == MediaType.SERIES || rawParsed.type == MediaType.ANIME) &&
            (rawParsed.episode == null || rawParsed.episode <= 0)
        ) {
            val firstEp = attempt {
                val info = fetchInfoCached(rawParsed.slug, rawParsed.type.apiValue, rawParsed.provider)
                val detail = info.data?.let { PeliapiMapper.detail(it, rawParsed.provider ?: info.source) }
                val targetSeason = rawParsed.season
                val matchingSeason = detail?.seasons?.firstOrNull { targetSeason == null || it.number == targetSeason }
                    ?: detail?.seasons?.firstOrNull()
                matchingSeason?.episodes?.firstOrNull()?.let { ep ->
                    ep.season to ep.number
                }
            }.getOrNull()
            rawParsed.copy(
                season = firstEp?.first ?: rawParsed.season ?: 1,
                episode = firstEp?.second ?: 1,
            )
        } else {
            rawParsed
        }

        val expectedIdentity = attempt { fetchInfoCached(parsed.slug, parsed.type.apiValue, parsed.provider).data }.getOrNull()

        // 1. Preflight en el proveedor primario
        var resolutionHandled = false
        val preflightStreams = attempt {
            val preflight = api.preflight(
                PreflightRequestDto(
                    slug = parsed.slug,
                    type = parsed.type.apiValue,
                    season = parsed.season,
                    episode = parsed.episode,
                    provider = parsed.provider,
                    title = expectedIdentity?.title,
                    year = expectedIdentity?.year,
                ),
            )
            if (preflight.success) {
                resolutionHandled = preflight.data?.resolutionHandled == true
                PeliapiMapper.streams(preflight.data ?: PreflightDto(), parsed.type)
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())
        if (preflightStreams.isNotEmpty()) return@safeCall preflightStreams
        // The current API already checks verified alternatives within its resolution budget.
        // Repeating the same cascade here turns a known unavailable episode into a timeout.
        if (resolutionHandled) return@safeCall emptyList()

        // 2. Resolución directa de embeds del proveedor primario
        val directFallback = attempt { fallbackStreams(parsed, expectedIdentity) }.getOrDefault(emptyList())
        if (directFallback.isNotEmpty()) return@safeCall directFallback

        // 3. Búsqueda cruzada multi-proveedor en peliapi (RepelisHD, Poseidon, SeriesFlix, Cuevana3, AnimeYT, PelisPlus)
        crossProviderFallbackStreams(parsed, expectedIdentity)
    }

    /** Canales en vivo directos (`.m3u8` / `.mp4`) y opcionalmente canales híbridos (`embed`). */
    suspend fun getLiveChannels(includeHybrid: Boolean = false): Result<List<Channel>> = safeCall {
        val response = api.tvChannels(includeHybrid = if (includeHybrid) 1 else 0)
        requireSuccess(response)
        response.data.orEmpty().mapNotNull { dto ->
            val streamUrl = dto.url?.trim().orEmpty()
            val streamPath = streamUrl.substringBefore('?').lowercase()
            val isEmbed = includeHybrid && dto.type.equals("embed", ignoreCase = true) &&
                streamUrl.startsWith("https://")
            val isDirect = dto.type.equals("m3u8", ignoreCase = true) ||
                streamPath.endsWith(".m3u8") ||
                streamPath.endsWith(".mp4")
            if ((!isDirect && !isEmbed) || (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://"))) {
                return@mapNotNull null
            }
            val name = dto.name.trim()
            if (name.isEmpty()) return@mapNotNull null
            val headers = if (isEmbed) {
                dto.headers + ("X-Haven-Playback" to "embed")
            } else {
                dto.headers
            }
            Channel(
                id = dto.id.ifBlank { "peliapi-tv-${name.hashCode()}" },
                name = name,
                url = streamUrl,
                logoUrl = dto.logo?.takeIf { it.isNotBlank() },
                group = dto.category?.takeIf { it.isNotBlank() } ?: "General",
                headers = headers,
            )
        }.distinctBy { it.url }
    }

    /** Catálogo exclusivo 4K UHD (verificado >= 2160p, incluyendo Real-Debrid 4K si el token está conectado). */
    suspend fun getUhd4kItems(query: String? = null): Result<List<MediaItem>> = safeCall {
        val response = api.uhd4k(query = query?.trim()?.takeIf { it.isNotEmpty() })
        requireSuccess(response)
        deduplicateMediaItems(response.data?.items.orEmpty().mapNotNull(PeliapiMapper::mediaItem))
    }

    /** Eventos y canales deportivos en vivo directos (`.m3u8` / `.mp4`) desde `/api/v1/sports/events`. */
    suspend fun getSportsChannels(): Result<List<Channel>> = safeCall {
        val response = api.sportsEvents()
        requireSuccess(response)
        response.data.orEmpty().flatMap { dto ->
            val title = dto.title.trim()
            if (title.isEmpty()) return@flatMap emptyList()
            val timePrefix = dto.time?.takeIf { it.isNotBlank() && it != "24/7" }
            val eventHeader = listOfNotNull(timePrefix, title).joinToString(" · ")
            val rawOptions = dto.options.ifEmpty {
                listOf(
                    SportsOptionDto(
                        id = "op-1",
                        label = dto.league?.takeIf { it.isNotBlank() } ?: "Señal en vivo",
                        streamUrl = dto.streamUrl,
                    ),
                )
            }
            rawOptions.mapNotNull { opt ->
                val streamUrl = opt.streamUrl?.trim().orEmpty()
                val isDirect = streamUrl.contains(".m3u8", ignoreCase = true) ||
                    streamUrl.endsWith(".mp4", ignoreCase = true)
                if (!isDirect || (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://"))) {
                    return@mapNotNull null
                }
                val optLabel = opt.label.trim().ifBlank { "Señal en vivo" }
                Channel(
                    id = "${dto.id.ifBlank { "haven-sports-${title.hashCode()}" }}::${opt.id.ifBlank { optLabel.hashCode() }}",
                    name = "$eventHeader :: $optLabel",
                    url = streamUrl,
                    logoUrl = dto.logo?.takeIf { it.isNotBlank() },
                    group = "Deportes",
                )
            }
        }
    }

    private suspend fun fetchEpisodeUpdates(): List<CatalogSection> = attempt {
        val response = api.latestEpisodes()
        requireSuccess(response)
        val items = response.data?.items.orEmpty().mapNotNull(PeliapiMapper::episodeUpdate).distinctBy { it.id }
        listOf(MediaType.SERIES, MediaType.ANIME).mapNotNull { type ->
            val releases = items.filter { it.type == type }
            if (releases.isEmpty()) null else CatalogSection(
                id = "$PROVIDER_ID:episodes:${type.apiValue}",
                title = if (type == MediaType.SERIES) "Nuevos capítulos · Series" else "Nuevos capítulos · Anime",
                items = releases,
            )
        }
    }.getOrDefault(emptyList())

    private suspend fun fetchUhd4kSection(): CatalogSection? = attempt {
        val response = api.uhd4k()
        requireSuccess(response)
        val items = deduplicateMediaItems(response.data?.items.orEmpty().mapNotNull(PeliapiMapper::mediaItem))
        if (items.isEmpty()) null else CatalogSection(
            id = "$PROVIDER_ID:uhd4k",
            title = "4K UHD",
            items = items,
        )
    }.getOrNull()

    private suspend fun fetchSection(type: MediaType): CatalogSection? = try {
        val recentRes = api.recent(type.apiValue, page = 1)
        val rawItems = recentRes.data?.items.orEmpty().ifEmpty {
            api.catalog(type.apiValue, page = 1, sort = "recent").data?.items.orEmpty()
        }
        val combined = rawItems.mapNotNull(PeliapiMapper::mediaItem)
        val deduplicated = deduplicateMediaItems(combined)
        if (deduplicated.isEmpty()) null else PeliapiMapper.section(type, deduplicated)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Throwable) {
        null
    }

    /** Verify the provider's detail again before submitting its embeds for native playback. */
    private suspend fun fallbackStreams(parsed: PeliapiIds.Parsed, expectedIdentity: InfoDto?): List<StreamSource> {
        val expected = expectedIdentity ?: return emptyList()
        val detailResponse = api.info(parsed.slug, parsed.type.apiValue, parsed.provider)
        requireSuccess(detailResponse)
        val detail = detailResponse.data ?: return emptyList()
        if (!samePlaybackIdentity(expected, detail, parsed.type)) return emptyList()
        val servers = if (parsed.season != null && parsed.episode != null) {
            val response = api.servers(
                slug = parsed.slug,
                season = parsed.season,
                episode = parsed.episode,
                provider = parsed.provider,
            )
            requireSuccess(response)
            response.data?.servers.orEmpty()
        } else {
            detail.servers.orEmpty()
        }

        if (servers.isEmpty()) return emptyList()
        val verified = api.preflight(PreflightRequestDto(
            slug = parsed.slug, type = parsed.type.apiValue, season = parsed.season, episode = parsed.episode,
            provider = parsed.provider, title = expected.title, year = expected.year,
            servers = servers.take(MAX_RESOLVE_ATTEMPTS),
        ))
        return if (verified.success) PeliapiMapper.streams(verified.data ?: PreflightDto(), parsed.type) else emptyList()
    }

    /**
     * Tercera vía: cuando el proveedor original no tiene streams activos, busca el mismo título
     * en los demás proveedores de `peliapi` con coincidencia ESTRICTA de tipo y título normalizado
     * para evitar reproducir películas o series equivocadas.
     */
    private suspend fun crossProviderFallbackStreams(parsed: PeliapiIds.Parsed, expectedIdentity: InfoDto?): List<StreamSource> {
        val queryInfo = expectedIdentity ?: return emptyList()
        val queryTitle = queryInfo.title.let(PeliapiMapper::cleanTitle).takeIf { it.isNotBlank() } ?: return emptyList()

        if (queryTitle.isBlank()) return emptyList()

        val targetTitleNorm = normalizeTitle(queryTitle)

        val candidates = attempt {
            api.search(queryTitle, 1).data.orEmpty()
        }.getOrDefault(emptyList())
            .filter { dto ->
                val dtoSlug = dto.slug.ifBlank { dto.id }
                if (dtoSlug.isBlank() || (dto.provider == parsed.provider && dtoSlug == parsed.slug)) {
                    return@filter false
                }
                // Coincidencia estricta de tipo
                val candType = (dto.type ?: "movie").lowercase()
                val typeMatches = when (parsed.type) {
                    MediaType.SERIES -> candType.contains("serie")
                    MediaType.ANIME -> candType == "anime"
                    MediaType.MOVIE -> candType.contains("movie") || candType.contains("pelicula")
                    MediaType.LIVE -> false
                }
                if (!typeMatches) return@filter false
                val year = queryInfo.year?.toIntOrNull()
                if (year != null && dto.year != null && year != dto.year) return@filter false

                // Coincidencia estricta de título normalizado
                val candTitleNorm = normalizeTitle(PeliapiMapper.cleanTitle(dto.title))
                candTitleNorm == targetTitleNorm ||
                    candTitleNorm == "${targetTitleNorm}latino" ||
                    candTitleNorm == "${targetTitleNorm}castellano"
            }
            .take(3)

        val collected = mutableListOf<StreamSource>()
        for (candidate in candidates) {
            val candSlug = candidate.slug.ifBlank { candidate.id }
            val candProvider = candidate.provider
            val preflight = attempt {
                api.preflight(
                    PreflightRequestDto(
                        slug = candSlug,
                        type = parsed.type.apiValue,
                        season = parsed.season,
                        episode = parsed.episode,
                        provider = candProvider,
                        title = queryTitle,
                        year = queryInfo.year,
                    ),
                )
            }.getOrNull()
            if (preflight?.success == true) {
                collected += PeliapiMapper.streams(preflight.data ?: PreflightDto(), parsed.type)
            }
            if (collected.isEmpty()) {
                val candParsed = parsed.copy(slug = candSlug, provider = candProvider)
                collected += attempt { fallbackStreams(candParsed, queryInfo) }.getOrDefault(emptyList())
            }
            if (collected.isNotEmpty()) break
        }
        return collected.distinctBy { it.url }
    }

    private fun samePlaybackIdentity(expected: InfoDto, candidate: InfoDto, type: MediaType): Boolean {
        val title = normalizeTitle(PeliapiMapper.cleanTitle(expected.title))
        if (title.isBlank() || title != normalizeTitle(PeliapiMapper.cleanTitle(candidate.title))) return false
        if (candidate.type.toMediaTypeOrNull() != type) return false
        val year = expected.year?.toIntOrNull()
        val candidateYear = candidate.year?.toIntOrNull()
        return year == null || candidateYear == null || year == candidateYear
    }

    private fun deduplicateMediaItems(items: List<MediaItem>): List<MediaItem> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<MediaItem>()
        for (item in items) {
            val norm = normalizeTitle(item.title)
            val key = "${item.type}:$norm"
            if (seen.add(key)) {
                result.add(item)
            }
        }
        return result
    }

    private fun toGenreSlug(raw: String): String =
        java.text.Normalizer.normalize(raw.lowercase().trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("[\\u0300-\\u036f]"), "")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')

    private fun normalizeTitle(raw: String): String =
        java.text.Normalizer.normalize(raw.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("[\\u0300-\\u036f]"), "")
            .replace(Regex("[^a-z0-9]"), "")

    private fun <T> requireSuccess(response: ApiEnvelope<T>) {
        if (!response.success) {
            throw ProviderException(
                response.message ?: "Estamos teniendo dificultades con la conexión del servidor de Haven API.",
                ProviderErrorCode.INVALID_RESPONSE,
            )
        }
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Throwable) {
        Result.failure(error)
    }

    private suspend fun <T> safeCall(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Throwable) {
        Result.failure(error.asProviderException())
    }

    private fun Throwable.asProviderException(): ProviderException = when (this) {
        is ProviderException -> this
        is HttpException -> ProviderException(
            message = when (code()) {
                404 -> "No encontramos este contenido en Haven API."
                429 -> "Demasiadas solicitudes a Haven API. Espera unos segundos."
                else -> "Estamos teniendo dificultades con la conexión del servidor (HTTP ${code()})."
            },
            code = when (code()) {
                404 -> ProviderErrorCode.NOT_FOUND
                429 -> ProviderErrorCode.RATE_LIMITED
                else -> ProviderErrorCode.NETWORK
            },
            cause = this,
        )
        is IOException -> ProviderException(
            "Estamos teniendo dificultades con la conexión del servidor de Haven API. Revisa tu internet o inténtalo más tarde.",
            ProviderErrorCode.NETWORK,
            this,
        )
        is SerializationException -> ProviderException(
            "Estamos teniendo dificultades con la respuesta del servidor de Haven API.",
            ProviderErrorCode.INVALID_RESPONSE,
            this,
        )
        else -> ProviderException(message ?: "Error desconocido", ProviderErrorCode.UNKNOWN, this)
    }

    companion object {
        const val PROVIDER_ID: String = "peliapi"

        val DEFAULT_INFO: ProviderInfo = ProviderInfo(
            id = PROVIDER_ID,
            name = "Haven API",
            capabilities = ProviderCapabilities(
                supportsCatalog = true,
                supportsSearch = true,
                supportsDetail = true,
                supportsStreams = true,
                supportsLive = false,
            ),
            isEnabled = true,
        )

        private const val MAX_RESOLVE_ATTEMPTS: Int = 3
        private const val INFO_CACHE_TTL_MS: Long = 5 * 60 * 1000L
    }
}
