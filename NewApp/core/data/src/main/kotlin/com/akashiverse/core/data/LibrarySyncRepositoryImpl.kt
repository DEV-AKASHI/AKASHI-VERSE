package com.akashiverse.core.data

import android.content.Context
import com.akashiverse.core.domain.repository.*
import com.akashiverse.core.model.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(FlowPreview::class)
@Singleton
class LibrarySyncRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context, private val settings: SettingsRepository, private val library: LibraryRepository,
) : LibrarySyncRepository {
    private val vault = LibrarySyncVault(context)
    private val mutable = MutableStateFlow(LibrarySyncState())
    override val state = mutable.asStateFlow()
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // A dedicated client prevents any debug logging interceptor from recording pairing credentials.
    private val http = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).connectTimeout(8, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    private data class Link(val baseUrl: String, val token: String)
    private data class Remote(val revision: Long, val snapshot: PublicLibrarySnapshot)
    private class ResponseFailure(val status: Int) : Exception()

    init {
        scope.launch { settings.activeProfile.collect { profile ->
            val linked = readLink(profile.id) != null
            mutable.value = LibrarySyncState(linked = linked, lastSyncedAtMs = vault.get(profile.id, "time")?.toLongOrNull())
        } }
        scope.launch {
            combine(library.observeHistory(), library.observeFavorites()) { _, _ -> Unit }
                .debounce(3000).collect { synchronize() }
        }
    }
    private fun readLink(profile: String): Link? = runCatching {
        val obj = Json.parseToJsonElement(vault.get(profile, "link") ?: return null).jsonObject
        Link(obj.getValue("baseUrl").jsonPrimitive.content, obj.getValue("token").jsonPrimitive.content)
    }.getOrNull()
    private fun putLink(profile: String, link: Link) {
        vault.put(profile, "link", buildJsonObject { put("baseUrl", link.baseUrl); put("token", link.token) }.toString())
        vault.put(profile, "baseline", LibrarySyncWire.encode(PublicLibrarySnapshot()).toString())
    }
    private suspend fun baseUrl(): String {
        val raw = settings.peliapiBaseUrl.first().trim().trimEnd('/')
        val uri = runCatching { URI(raw) }.getOrNull()
        require(uri != null && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null &&
            (uri.scheme == "https" || (BuildConfig.DEBUG && uri.scheme == "http" && uri.host == "127.0.0.1"))) {
            "Configura la URL HTTPS de Haven API en Conexión"
        }
        return raw
    }
    private fun update(profile: String, change: (LibrarySyncState) -> LibrarySyncState) {
        if (settings.currentProfileId == profile) mutable.update(change)
    }
    private fun message(error: Exception): String = when (error) {
        is IllegalArgumentException -> error.message ?: "Revisa la configuración de sincronización"
        is ResponseFailure -> when (error.status) {
            401 -> "Vuelve a vincular este dispositivo"
            404 -> "Revisa el código y que Haven API esté actualizada"
            409 -> "La biblioteca cambió en otro dispositivo. Reintenta"
            429 -> "Espera un minuto antes de intentar vincular de nuevo"
            else -> "No se pudo sincronizar. Tu biblioteca local se conserva"
        }
        else -> "No se pudo conectar para sincronizar. Tu biblioteca local se conserva"
    }
    private suspend fun operation(action: suspend (String) -> Unit) {
        val profile = settings.currentProfileId
        withContext(Dispatchers.IO) {
        mutex.withLock {
            update(profile) { it.copy(syncing = true, message = null) }
            try { action(profile) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { update(profile) { it.copy(message = message(error)) } }
            finally { update(profile) { it.copy(syncing = false) } }
        }
        }
    }
    private fun request(baseUrl: String, route: String, method: String, token: String? = null, data: JsonObject? = null): JsonObject {
        val builder = Request.Builder().url("$baseUrl/api/v1/library-sync/$route")
        if (token != null) builder.header("Authorization", "Bearer $token")
        when (method) {
            "POST", "PUT" -> builder.method(method, (data ?: buildJsonObject {}).toString().toRequestBody("application/json".toMediaType()))
            "DELETE" -> builder.delete()
        }
        return http.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw ResponseFailure(response.code)
            val body = checkNotNull(response.body)
            check(body.contentLength() <= 1024 * 1024)
            val source = body.source(); source.request(1024 * 1024L + 1)
            check(source.buffer.size <= 1024 * 1024)
            val obj = Json.parseToJsonElement(source.buffer.readUtf8()).jsonObject
            check(obj["success"]?.jsonPrimitive?.booleanOrNull == true)
            obj
        }
    }
    private fun remote(obj: JsonObject): Remote = Remote(requireNotNull(obj["revision"]?.jsonPrimitive?.longOrNull),
        LibrarySyncWire.decode(requireNotNull(obj["state"])))
    override suspend fun createPairing() = operation { profile ->
        val base = baseUrl(); val old = readLink(profile)
        require(old == null || old.baseUrl == base) { "Cambió la URL de la API. Desvincula este perfil y vuelve a vincularlo" }
        val reply = request(base, "pairings", "POST", old?.token)
        val token = reply.getValue("deviceToken").jsonPrimitive.content
        require(Regex("[A-Za-z0-9_-]{43}").matches(token))
        if (old == null) putLink(profile, Link(base, token))
        update(profile) { it.copy(linked = true, pairingCode = reply.getValue("code").jsonPrimitive.content,
            pairingExpiresAtMs = reply.getValue("expiresAt").jsonPrimitive.long) }
        syncProfile(profile, Link(base, token))
    }
    override suspend fun join(code: String) = operation { profile ->
        require(Regex("[0-9]{8}").matches(code.trim())) { "Escribe los ocho dígitos del código" }
        require(readLink(profile) == null) { "Desvincula primero este perfil para unirte a otra biblioteca" }
        val base = baseUrl(); val reply = request(base, "join", "POST", data = buildJsonObject { put("code", code.trim()) })
        val token = reply.getValue("deviceToken").jsonPrimitive.content
        require(Regex("[A-Za-z0-9_-]{43}").matches(token))
        val link = Link(base, token); putLink(profile, link)
        update(profile) { it.copy(linked = true, pairingCode = null, pairingExpiresAtMs = null) }
        syncProfile(profile, link)
    }
    override suspend fun synchronize() = withContext(Dispatchers.IO) {
        if (settings.accountOwnerId != null) return@withContext
        val profile = settings.currentProfileId
        if (readLink(profile) == null || mutex.isLocked) return@withContext
        operation { captured ->
            val link = readLink(captured) ?: return@operation
            require(link.baseUrl == baseUrl()) { "Cambió la URL de la API. Vuelve a vincular este perfil" }
            syncProfile(captured, link)
        }
    }
    private suspend fun syncProfile(profile: String, link: Link) {
        val baseline = vault.get(profile, "baseline")?.let { runCatching { LibrarySyncWire.decode(Json.parseToJsonElement(it)) }.getOrNull() }
            ?: PublicLibrarySnapshot()
        val local = library.exportPublicLibrary(profile)
        require(local.favorites.size <= 500 && local.history.size <= 500 && local.watched.size <= 10000) {
            "La biblioteca supera el límite de sincronización de este servidor"
        }
        var currentRemote = remote(request(link.baseUrl, "state", "GET", link.token))
        repeat(3) {
            currentCoroutineContext().ensureActive()
            val merged = mergePublicLibraries(baseline, local, currentRemote.snapshot)
            try {
                val committed = if (merged == currentRemote.snapshot) currentRemote else remote(request(link.baseUrl, "state", "PUT", link.token,
                    buildJsonObject { put("revision", currentRemote.revision); put("state", LibrarySyncWire.encode(merged)) }))
                currentCoroutineContext().ensureActive()
                library.mergePublicLibrary(local, committed.snapshot, profile)
                vault.put(profile, "baseline", LibrarySyncWire.encode(committed.snapshot).toString())
                val now = System.currentTimeMillis(); vault.put(profile, "time", now.toString())
                update(profile) { it.copy(linked = true, lastSyncedAtMs = now, message = "Biblioteca sincronizada") }
                return
            } catch (error: ResponseFailure) {
                if (error.status != 409) throw error
                currentRemote = remote(request(link.baseUrl, "state", "GET", link.token))
            }
        }
        throw ResponseFailure(409)
    }
    override suspend fun unlink() = operation { profile ->
        val link = readLink(profile)
        vault.clear(profile)
        update(profile) { LibrarySyncState(message = "Dispositivo desvinculado. Tu biblioteca local se conserva") }
        if (link != null && runCatching { baseUrl() }.getOrNull() == link.baseUrl) {
            runCatching { request(link.baseUrl, "device", "DELETE", link.token) }
        }
    }
}
