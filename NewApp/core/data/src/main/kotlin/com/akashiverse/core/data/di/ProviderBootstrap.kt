package com.akashiverse.core.data.di

import android.util.Log
import com.akashiverse.core.data.BuildConfig
import com.akashiverse.core.data.ChannelCategoryNormalizer
import com.akashiverse.core.data.HavenEndpointDiscovery
import com.akashiverse.core.data.LiveStreamHealthPolicy
import com.akashiverse.core.domain.repository.IptvRepository
import com.akashiverse.core.model.ApiUrlPolicy
import com.akashiverse.core.model.PlaylistSource
import com.akashiverse.core.model.PlaylistSourceKind
import com.akashiverse.iptv.source.PlaylistSourceRepository
import com.akashiverse.providers.peliapi.PeliapiApiFactory
import com.akashiverse.providers.peliapi.PeliapiProvider
import com.akashiverse.providers.registry.ProviderRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Inscribe `peliapi` en [ProviderRegistry] con la URL efectiva y sincroniza tanto sus canales
 * directos como los repositorios públicos abiertos recomendados (`iptv-org`, `FreeCastHub`,
 * `LegalFreeIPTV`) para que TV en vivo tenga una parrilla amplia desde el primer arranque.
 */
@Singleton
class ProviderBootstrap @Inject constructor(
    private val config: PeliapiConfig,
    private val registry: ProviderRegistry,
    private val iptvRepository: IptvRepository,
    private val playlistSources: PlaylistSourceRepository,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    // Shared across all public lists: validation must not starve foreground video traffic.
    private val healthProbeSlots = Semaphore(2)
    private val recoveryMutex = Mutex()
    @Volatile
    private var lastRecoveryAttemptMs: Long = 0L
    private val initialReady = CompletableDeferred<Unit>()
    private val _effectiveBaseUrl = MutableStateFlow<String?>(null)
    @Volatile
    private var currentRealDebridToken: String = ""

    /** URL que pasó la comprobación de conectividad y que deben reutilizar los demás repositorios. */
    val effectiveBaseUrl: StateFlow<String?> = _effectiveBaseUrl.asStateFlow()

    /** Espera a que la primera emisión de configuración haya registrado o descartado `peliapi`. */
    suspend fun awaitReady() {
        initialReady.await()
    }

    /** Idempotente: llamarlo dos veces no duplica la suscripción. */
    fun start() {
        if (job != null) return
        scope.launch {
            config.realDebridToken.collectLatest { token ->
                currentRealDebridToken = token
            }
        }
        job = scope.launch {
            combine(config.baseUrl, config.hybridLiveTvEnabled) { url, hybrid -> url to hybrid }
                .collectLatest { (baseUrl, includeHybrid) ->
                registry.unregister(PeliapiProvider.PROVIDER_ID)
                val effectiveBaseUrl = resolveReachableBaseUrl(baseUrl)
                _effectiveBaseUrl.value = effectiveBaseUrl.takeIf { it.isNotBlank() }
                if (effectiveBaseUrl.isNotBlank()) {
                    val api = PeliapiApiFactory.create(
                        baseUrl = effectiveBaseUrl,
                        client = okHttpClient,
                        json = json,
                        realDebridTokenProvider = { currentRealDebridToken },
                    )
                    val provider = PeliapiProvider(api)
                    registry.register(provider)
                    initialReady.complete(Unit)
                    suspend fun syncVerifiedApiChannels(): Boolean {
                        val activeProvider = registry.activeProvider() as? PeliapiProvider ?: provider
                        var synced = false
                        activeProvider.getLiveChannels(includeHybrid = includeHybrid)
                            .onSuccess { channels ->
                                val normalized = channels.map { ch ->
                                    ch.copy(group = ChannelCategoryNormalizer.normalize(ch.group, ch.name))
                                }
                                // Haven API already validates manifests and segments. Do not duplicate probes on the device.
                                if (normalized.isNotEmpty()) {
                                    iptvRepository.upsertBuiltInChannels(BUILTIN_TV_SOURCE_ID, normalized)
                                    synced = true
                                }
                            }
                            .onFailure {
                                tryRecoverEndpoint()
                            }
                        return synced
                    }
                    val apiHasChannels = syncVerifiedApiChannels()
                    if (!apiHasChannels) {
                        // Solo recurrir al sondeo local de listas públicas si Haven API no entregó canales.
                        syncPublicIptvSources()
                    }
                    while (true) {
                        kotlinx.coroutines.delay(10 * 60_000L)
                        syncVerifiedApiChannels()
                    }
                } else {
                    initialReady.complete(Unit)
                    syncPublicIptvSources()
                }
            }
        }
    }

    /**
     * Intenta recuperar automáticamente la URL pública de Haven API consultando el puntero Gist
     * cuando el túnel actual dejó de responder (p. ej. tras un reinicio del servidor Linux).
     * Devuelve `true` si cambió a una nueva URL saludable.
     */
    suspend fun tryRecoverEndpoint(): Boolean = recoveryMutex.withLock {
        val now = System.currentTimeMillis()
        if (now - lastRecoveryAttemptMs < RECOVERY_COOLDOWN_MS) return@withLock false
        lastRecoveryAttemptMs = now

        val fastClient = buildFastProbeClient()
        val current = _effectiveBaseUrl.value.orEmpty()
        if (current.isNotBlank() && probeHealth(current, fastClient)) {
            return@withLock false
        }

        val discovered = discoverReachableFromGist(fastClient, alreadyTried = setOf(ApiUrlPolicy.normalize(current)))
            ?: return@withLock false

        Log.i(TAG, "Recuperación automática exitosa -> $discovered")
        val api = PeliapiApiFactory.create(
            baseUrl = discovered,
            client = okHttpClient,
            json = json,
            realDebridTokenProvider = { currentRealDebridToken },
        )
        registry.register(PeliapiProvider(api))
        _effectiveBaseUrl.value = discovered
        runCatching { config.persistDiscoveredUrl(discovered) }
        true
    }

    /**
     * Comprueba las URLs públicas HTTPS configuradas para Haven API (priorizando la elegida en Ajustes
     * sobre la configurada en el build), y si ninguna responde consulta el puntero público de descubrimiento
     * en GitHub Gist sin depender de `adb reverse`, `localhost` ni IPs locales.
     */
    private suspend fun resolveReachableBaseUrl(configured: String): String {
        val candidates = ApiUrlPolicy.orderedReachableCandidates(
            configured = configured,
            defaultUrl = BuildConfig.DEFAULT_PELIAPI_URL,
        )
        val fastClient = buildFastProbeClient()

        if (candidates.isNotEmpty()) {
            Log.i(TAG, "Comprobando URLs de Haven API: ${candidates.joinToString()}")
            for (candidate in candidates) {
                val ok = probeHealth(candidate, fastClient)
                Log.i(TAG, "URL ${candidate.trimEnd('/')} -> ${if (ok) "alcanzable" else "sin respuesta"}")
                if (ok) {
                    Log.i(TAG, "URL efectiva de Haven API: ${candidate.trimEnd('/')}")
                    return candidate
                }
            }
        }

        val alreadyTried = candidates.map(ApiUrlPolicy::normalize).toSet()
        val discovered = discoverReachableFromGist(fastClient, alreadyTried)
        if (discovered != null) {
            if (ApiUrlPolicy.normalize(configured) != discovered) {
                runCatching { config.persistDiscoveredUrl(discovered) }
            }
            return discovered
        }

        Log.w(TAG, "No se encontró una URL alcanzable para Haven API")
        return ""
    }

    private fun buildFastProbeClient(): OkHttpClient = okHttpClient.newBuilder()
        .connectTimeout(4_500, TimeUnit.MILLISECONDS)
        .readTimeout(5_000, TimeUnit.MILLISECONDS)
        .callTimeout(6_000, TimeUnit.MILLISECONDS)
        .build()

    private fun probeHealth(baseUrl: String, client: OkHttpClient): Boolean {
        val probeUrl = baseUrl.trimEnd('/') + "/health"
        return runCatching {
            val req = Request.Builder().url(probeUrl).get().build()
            client.newCall(req).execute().use { resp -> resp.isSuccessful }
        }.getOrDefault(false)
    }

    private fun discoverReachableFromGist(
        fastClient: OkHttpClient,
        alreadyTried: Set<String>,
    ): String? {
        val discoveryUrl = BuildConfig.ENDPOINT_DISCOVERY_URL.trim()
        if (discoveryUrl.isEmpty()) return null
        Log.i(TAG, "Consultando auto-descubrimiento de Haven API…")
        val discovered = HavenEndpointDiscovery.fetchDiscoveredApiUrl(discoveryUrl, okHttpClient, json)
            ?: return null
        if (discovered in alreadyTried) return null
        val ok = probeHealth(discovered, fastClient)
        Log.i(TAG, "URL auto-descubierta $discovered -> ${if (ok) "alcanzable" else "sin respuesta"}")
        return discovered.takeIf { ok }
    }

    private suspend fun syncPublicIptvSources() = supervisorScope {
        RECOMMENDED_PUBLIC_SOURCES.map { spec ->
            async {
                runCatching {
                    val source = PlaylistSource(
                        id = spec.id,
                        name = spec.name,
                        kind = PlaylistSourceKind.REMOTE_URL,
                        url = spec.url,
                        lastUpdatedMs = System.currentTimeMillis(),
                    )
                    iptvRepository.addSource(source)
                    playlistSources.load(source).onSuccess { rawChannels ->
                        val direct = rawChannels
                            .filter(LiveStreamHealthPolicy::isReliablePublicChannelCandidate)
                            .distinctBy { it.url.trim() }
                            .map { ch ->
                                val rawGroup = ch.group?.takeIf { it.isNotBlank() } ?: spec.defaultGroup
                                val enrichedLogo = ch.logoUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                                    ?: resolveKnownChannelLogo(ch.name)
                                ch.copy(
                                    group = ChannelCategoryNormalizer.normalize(rawGroup, ch.name),
                                    logoUrl = enrichedLogo,
                                )
                            }
                            .sortedWith(
                                compareByDescending<com.akashiverse.core.model.Channel> {
                                    LiveStreamHealthPolicy.isPrioritySportsChannel(it.name)
                                }.thenByDescending(LiveStreamHealthPolicy::channelReliabilityScore),
                            )
                            .take(spec.maxChannels)
                        val candidates = direct.take(spec.maxChannels.coerceAtMost(120))
                        val working = filterWorkingChannels(candidates)
                        // Reemplazar siempre tras una descarga exitosa limpia señales caídas guardadas en Room.
                        iptvRepository.upsertBuiltInChannels(spec.id, working)
                    }
                }
            }
        }.awaitAll()
    }

    private suspend fun filterWorkingChannels(
        candidates: List<com.akashiverse.core.model.Channel>,
    ): List<com.akashiverse.core.model.Channel> = supervisorScope {
        val probeClient = okHttpClient.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build()
        val semaphore = healthProbeSlots
        candidates.map { ch ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val ok = runCatching {
                        if (ch.url.contains(".m3u8", ignoreCase = true)) {
                            isHealthyHls(ch, probeClient)
                        } else {
                            val req = Request.Builder()
                                .url(ch.url)
                                .apply { ch.headers.forEach { (key, value) -> header(key, value) } }
                                .get()
                                .header("Range", "bytes=0-512")
                                .build()
                            probeClient.newCall(req).execute().use { resp ->
                                val ct = resp.header("Content-Type").orEmpty()
                                if (resp.code !in 200..299) return@use false
                                val source = resp.body.source()
                                source.request(512L)
                                val sample = source.buffer.clone().readByteArray(minOf(source.buffer.size, 512L))
                                LiveStreamHealthPolicy.isBinaryMediaSegment(sample, ct)
                            }
                        }
                    }.getOrDefault(false)
                    if (ok) ch else null
                }
            }
        }.awaitAll().filterNotNull()
    }

    /** Comprueba manifiesto y al menos un segmento resolviendo redirecciones; un 200 del CDN por sí solo no basta. */
    private fun isHealthyHls(
        channel: com.akashiverse.core.model.Channel,
        client: OkHttpClient,
        depth: Int = 0,
    ): Boolean {
        if (depth > 1) return false
        val request = Request.Builder()
            .url(channel.url)
            .apply { channel.headers.forEach { (key, value) -> header(key, value) } }
            .get()
            .build()
        val (resolvedBaseUrl, manifest) = client.newCall(request).execute().use { response ->
            if (response.code !in 200..299) return false
            val ct = response.header("Content-Type").orEmpty()
            if (ct.contains("text/html", ignoreCase = true)) return false
            val bodySource = response.body.source()
            bodySource.request(MAX_MANIFEST_BYTES.toLong() + 1L)
            if (bodySource.buffer.size > MAX_MANIFEST_BYTES) return false
            val body = bodySource.readUtf8()
            response.request.url to body
        }
        if (!LiveStreamHealthPolicy.isHealthyLiveHlsManifest(manifest)) return false
        val lines = manifest.lineSequence().map(String::trim).filter { it.isNotEmpty() }.toList()
        val mediaUrls = lines.filterNot { it.startsWith("#") }
        if (mediaUrls.isEmpty()) return false
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) }) {
            val variantUrl = lines.asSequence()
                .dropWhile { !it.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) }
                .drop(1)
                .firstOrNull { !it.startsWith("#") }
                ?: return false
            val firstUrl = resolvedBaseUrl.resolve(variantUrl)?.toString() ?: return false
            return isHealthyHls(channel.copy(url = firstUrl), client, depth + 1)
        }
        val keyUri = LiveStreamHealthPolicy.extractAes128KeyUri(manifest)
        if (!keyUri.isNullOrBlank()) {
            val resolvedKeyUrl = resolvedBaseUrl.resolve(keyUri)?.toString() ?: return false
            val keyReq = Request.Builder()
                .url(resolvedKeyUrl)
                .apply { channel.headers.forEach { (key, value) -> header(key, value) } }
                .get()
                .build()
            val keyOk = client.newCall(keyReq).execute().use { keyResp ->
                val ct = keyResp.header("Content-Type").orEmpty().lowercase()
                if (keyResp.code !in 200..299 || ct.contains("text/html") || ct.contains("application/json")) return@use false
                val src = keyResp.body.source()
                src.request(16L)
                src.buffer.size >= 16L
            }
            if (!keyOk) return false
        }
        val targetSegment = mediaUrls.getOrNull(mediaUrls.size - 2) ?: mediaUrls.last()
        val segmentUrl = resolvedBaseUrl.resolve(targetSegment)?.toString() ?: return false
        val segmentRequest = Request.Builder()
            .url(segmentUrl)
            .apply { channel.headers.forEach { (key, value) -> header(key, value) } }
            .header("Range", "bytes=0-512")
            .get()
            .build()
        val encryptedAes128 = LiveStreamHealthPolicy.isAes128Encrypted(manifest)
        return client.newCall(segmentRequest).execute().use { resp ->
            val ct = resp.header("Content-Type").orEmpty()
            if (resp.code !in 200..299) return@use false
            val source = resp.body.source()
            source.request(512L)
            val sample = source.buffer.clone().readByteArray(minOf(source.buffer.size, 512L))
            LiveStreamHealthPolicy.isBinaryMediaSegment(sample, ct, encryptedAes128 = encryptedAes128)
        }
    }

    private data class PublicSourceSpec(
        val id: String,
        val name: String,
        val url: String,
        val defaultGroup: String,
        val maxChannels: Int = 150,
    )

    private companion object {
        const val TAG = "HavenProviderBootstrap"
        const val MAX_MANIFEST_BYTES = 256 * 1024
        const val BUILTIN_TV_SOURCE_ID = "peliapi:tv"
        const val BUILTIN_SPORTS_SOURCE_ID = "haven:sports"
        private const val RECOVERY_COOLDOWN_MS = 20_000L

        val RECOMMENDED_PUBLIC_SOURCES = listOf(
            PublicSourceSpec(
                id = "iptv-org:mx",
                name = "iptv-org · México",
                url = "https://iptv-org.github.io/iptv/countries/mx.m3u",
                defaultGroup = ChannelCategoryNormalizer.GENERAL,
                maxChannels = 120,
            ),
            PublicSourceSpec(
                id = "iptv-org:spa",
                name = "iptv-org · Español",
                url = "https://iptv-org.github.io/iptv/languages/spa.m3u",
                defaultGroup = ChannelCategoryNormalizer.GENERAL,
                maxChannels = 120,
            ),
            PublicSourceSpec(
                id = "iptv-org:sports",
                name = "iptv-org · Deportes",
                url = "https://iptv-org.github.io/iptv/categories/sports.m3u",
                defaultGroup = ChannelCategoryNormalizer.DEPORTES,
                maxChannels = 100,
            ),
            PublicSourceSpec(
                id = "iptv-org:news",
                name = "iptv-org · Noticias",
                url = "https://iptv-org.github.io/iptv/categories/news.m3u",
                defaultGroup = ChannelCategoryNormalizer.NOTICIAS,
                maxChannels = 100,
            ),
            PublicSourceSpec(
                id = "iptv-org:movies",
                name = "iptv-org · Cine",
                url = "https://iptv-org.github.io/iptv/categories/movies.m3u",
                defaultGroup = ChannelCategoryNormalizer.PELICULAS,
                maxChannels = 100,
            ),
            PublicSourceSpec(
                id = "iptv-org:animation",
                name = "iptv-org · Animación",
                url = "https://iptv-org.github.io/iptv/categories/animation.m3u",
                defaultGroup = ChannelCategoryNormalizer.INFANTIL,
                maxChannels = 80,
            ),
            PublicSourceSpec(
                id = "freecasthub:all",
                name = "FreeCastHub · General",
                url = "https://raw.githubusercontent.com/freecasthub/public-iptv/main/playlist.m3u",
                defaultGroup = ChannelCategoryNormalizer.GENERAL,
                maxChannels = 100,
            ),
            PublicSourceSpec(
                id = "freecasthub:sports",
                name = "FreeCastHub · Deportes",
                url = "https://raw.githubusercontent.com/freecasthub/public-iptv/main/sports.m3u",
                defaultGroup = ChannelCategoryNormalizer.DEPORTES,
                maxChannels = 80,
            ),
            PublicSourceSpec(
                id = "freecasthub:news",
                name = "FreeCastHub · Noticias",
                url = "https://raw.githubusercontent.com/freecasthub/public-iptv/main/news.m3u",
                defaultGroup = ChannelCategoryNormalizer.NOTICIAS,
                maxChannels = 80,
            ),
            PublicSourceSpec(
                id = "legalfree:live",
                name = "Legal Free IPTV · En vivo",
                url = "https://biskyt.github.io/legalFreeIPTVplaylist/live.m3u",
                defaultGroup = ChannelCategoryNormalizer.GENERAL,
                maxChannels = 80,
            ),
            PublicSourceSpec(
                id = "legalfree:movies",
                name = "Legal Free IPTV · Cine",
                url = "https://biskyt.github.io/legalFreeIPTVplaylist/movies.m3u",
                defaultGroup = ChannelCategoryNormalizer.PELICULAS,
                maxChannels = 80,
            ),
        )

        private fun resolveKnownChannelLogo(name: String): String? {
            val lower = name.lowercase()
            return when {
                "azteca uno" in lower || "azteca 1" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/5/59/Azteca_Uno_logo_2018.svg/512px-Azteca_Uno_logo_2018.svg.png"
                "azteca 7" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f4/Azteca_7_logo_2017.svg/512px-Azteca_7_logo_2017.svg.png"
                "adn40" in lower || "adn 40" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/1/14/ADN40_logo.svg/512px-ADN40_logo.svg.png"
                "estrellas" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/4/45/Las_Estrellas_logo_2016.svg/512px-Las_Estrellas_logo_2016.svg.png"
                "imagen" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/0/02/Imagen_Televisi%C3%B3n_logo_2016.svg/512px-Imagen_Televisi%C3%B3n_logo_2016.svg.png"
                "multimedios" in lower || "canal 6" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/7/74/Canal_6_Multimedios_logo.svg/512px-Canal_6_Multimedios_logo.svg.png"
                "milenio" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/8/85/Milenio_Televisi%C3%B3n_logo.svg/512px-Milenio_Televisi%C3%B3n_logo.svg.png"
                "canal once" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e0/Canal_Once_logo_2019.svg/512px-Canal_Once_logo_2019.svg.png"
                "france 24" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/c/cd/France_24_logo.svg/512px-France_24_logo.svg.png"
                "dw " in lower || lower == "dw" || "deutsche welle" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/7/75/Deutsche_Welle_symbol_2012.svg/512px-Deutsche_Welle_symbol_2012.svg.png"
                "euronews" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/6/64/Euronews_2016_logo.svg/512px-Euronews_2016_logo.svg.png"
                "telesur" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b3/TeleSUR_logo.svg/512px-TeleSUR_logo.svg.png"
                "24 horas" in lower || "rtve" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/1/1a/Canal_24_horas_2012.svg/512px-Canal_24_horas_2012.svg.png"
                "red bull" in lower ->
                    "https://upload.wikimedia.org/wikipedia/en/thumb/f/f5/Red_Bull_TV_logo.svg/1200px-Red_Bull_TV_logo.svg.png"
                "crunchyroll" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/0/08/Crunchyroll_Logo.png"
                "pluto" in lower ->
                    "https://upload.wikimedia.org/wikipedia/commons/thumb/c/c3/Pluto_TV_logo_2020.svg/512px-Pluto_TV_logo_2020.svg.png"
                else -> null
            }
        }
    }
}
