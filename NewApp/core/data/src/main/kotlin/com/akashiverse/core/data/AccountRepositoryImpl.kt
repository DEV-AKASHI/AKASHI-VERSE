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
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(FlowPreview::class)
@Singleton
class AccountRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    private val settings: SettingsRepository,
    private val library: LibraryRepository,
) : AccountRepository {
    private val mutable = MutableStateFlow(HavenAccountState())
    override val state = mutable.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val vault = LibrarySyncVault(context)
    private val http = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).connectTimeout(8, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    private data class Session(val owner: String, val email: String, val token: String, val base: String, val username: String? = null)
    private data class Pending(val id: String, val secret: String, val base: String)
    @Volatile private var session: Session? = null
    private var pending: Pending? = null
    private var googleRequest: Pair<String, String>? = null
    private class HttpFailure(val status: Int, override val message: String) : Exception(message)

    init {
        scope.launch {
            lock.withLock {
                session = readSession()
                if (session == null || settings.accountOwnerId != session?.owner) settings.useAccountProfiles(null)
                val cached = session?.takeIf { settings.accountOwnerId == it.owner }
                mutable.value = HavenAccountState(initializing = false, user = cached?.let { HavenAccountUser(it.owner, it.email, it.username) })
            }
            runCatching { refresh() }.onFailure { error -> mutable.update { it.copy(message = friendly(error)) } }
        }
        scope.launch {
            combine(library.observeHistory(), library.observeFavorites()) { _, _ -> Unit }.debounce(5000)
                .collect { runCatching { syncLibrary() } }
        }
    }
    private fun readSession(): Session? = runCatching {
        val obj = Json.parseToJsonElement(vault.get(VAULT_ID, "link") ?: return null).jsonObject
        val username = obj["username"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        Session(obj.text("owner"), obj.text("email"), obj.text("token"), obj.text("base"), username).also {
            require(UUID_PATTERN.matches(it.owner) && TOKEN_PATTERN.matches(it.token))
        }
    }.getOrNull()
    private fun storeSession(value: Session) {
        vault.put(VAULT_ID, "link", buildJsonObject {
            put("owner", value.owner); put("email", value.email); put("token", value.token); put("base", value.base)
            if (!value.username.isNullOrBlank()) put("username", value.username)
        }.toString())
    }
    private suspend fun baseUrl(): String {
        val raw = settings.peliapiBaseUrl.first().trim().trimEnd('/')
        val uri = runCatching { URI(raw) }.getOrNull()
        require(uri != null && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null &&
            (uri.scheme == "https" || (BuildConfig.DEBUG && uri.scheme == "http" && uri.host in listOf("127.0.0.1", "10.0.2.2")))) {
            "Configura la dirección HTTPS de Haven API en Conexión"
        }
        return raw
    }
    private suspend fun adoptSessionBaseIfNeeded(value: Session, targetBase: String): Session {
        if (value.base == targetBase) return value
        val reply = runCatching { request(targetBase, "me", token = value.token) }.getOrNull()
        val remoteOwner = reply?.get("user")?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
        if (remoteOwner == value.owner) {
            val updatedUsername = reply["user"]?.jsonObject?.get("username")?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() } ?: value.username
            val migrated = value.copy(base = targetBase, username = updatedUsername)
            storeSession(migrated)
            session = migrated
            return migrated
        }
        throw IllegalArgumentException("Cambió la dirección de la API. Cierra esta sesión y vuelve a entrar")
    }

    private suspend fun current(): Session {
        val value = session ?: error("Inicia sesión en tu cuenta para continuar")
        return adoptSessionBaseIfNeeded(value, baseUrl())
    }
    private fun request(base: String, path: String, method: String = "GET", token: String? = null, body: JsonObject? = null): JsonObject {
        val request = Request.Builder().url("$base/api/v1/accounts/$path")
        if (token != null) request.header("Authorization", "Bearer $token")
        if (method == "POST" || method == "PUT") request.method(method, (body ?: buildJsonObject {}).toString().toRequestBody("application/json".toMediaType()))
        else if (method == "DELETE") request.delete()
        return http.newCall(request.build()).execute().use { response ->
            val data = checkNotNull(response.body)
            check(data.contentLength() <= 1024 * 1024)
            val source = data.source(); source.request(1024 * 1024L + 1); check(source.buffer.size <= 1024 * 1024)
            val obj = runCatching { Json.parseToJsonElement(source.buffer.readUtf8()).jsonObject }
                .getOrElse { throw IllegalStateException("Respuesta de cuentas no válida") }
            if (!response.isSuccessful) {
                if (response.code == 401 && token != null) mutable.update { it.copy(needsSignIn = true) }
                val message = obj["message"]?.jsonPrimitive?.contentOrNull?.take(240)
                throw HttpFailure(response.code, message ?: "No se pudo completar la operación de cuenta")
            }
            require(obj["success"]?.jsonPrimitive?.booleanOrNull == true)
            obj
        }
    }
    private suspend fun <T> operation(action: suspend () -> T): T = withContext(Dispatchers.IO) { lock.withLock { action() } }
    override suspend fun refresh() = operation {
        val base = baseUrl()
        val config = request(base, "config")
        val configured = config["enabled"]?.jsonPrimitive?.booleanOrNull == true
        val passwordEnabled = config["passwordAuthEnabled"]?.jsonPrimitive?.booleanOrNull == true
        val googleEnabled = config["googleAuthEnabled"]?.jsonPrimitive?.booleanOrNull
            ?: (configured && !config["googleClientId"]?.jsonPrimitive?.contentOrNull.isNullOrBlank())
        mutable.update {
            it.copy(
                configured = configured,
                passwordAuthEnabled = configured && passwordEnabled,
                googleAuthEnabled = configured && googleEnabled,
                message = if (configured) null else "Las cuentas aún no están configuradas. Tus perfiles locales siguen disponibles",
            )
        }
        val active = session
        if (active != null && configured) {
            val resolved = adoptSessionBaseIfNeeded(active, base)
            val reply = request(resolved.base, "me", token = resolved.token)
            val remoteUser = reply["user"]?.jsonObject
            val updatedUsername = remoteUser?.get("username")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: resolved.username
            applyProfiles(resolved.owner, reply)
            mutable.update { it.copy(user = HavenAccountUser(resolved.owner, resolved.email, updatedUsername), needsSignIn = false, message = null) }
        }
    }
    override suspend fun googleChallenge(): GoogleSignInChallenge = operation {
        val base = baseUrl()
        val reply = request(base, "google/challenge", "POST")
        googleRequest = reply.text("challengeId") to base
        GoogleSignInChallenge(reply.text("challengeId"), reply.text("nonce"), reply.text("googleClientId"))
    }
    override suspend fun signInGoogle(challengeId: String, idToken: String, deviceName: String) = operation {
        val base = baseUrl()
        require(googleRequest == (challengeId to base)) { "Cambió la solicitud de acceso. Vuelve a entrar con Google" }
        googleRequest = null
        val reply = request(base, "google/sign-in", "POST", body = buildJsonObject {
            put("challengeId", challengeId); put("idToken", idToken); put("deviceName", deviceName)
        })
        acceptSession(base, reply)
    }
    override suspend fun registerAccount(email: String, username: String, password: String, deviceName: String) = operation {
        val cleanEmail = email.trim().lowercase()
        val cleanUsername = username.trim().lowercase()
        require(cleanEmail.contains('@') && cleanEmail.contains('.')) { "Escribe un correo electrónico válido" }
        require(USERNAME_PATTERN.matches(cleanUsername)) { "El nombre de usuario debe tener entre 3 y 24 caracteres (letras, números, . _ -)" }
        require(password.length in 8..72) { "La contraseña debe tener entre 8 y 72 caracteres" }
        val base = baseUrl()
        val reply = request(base, "register", "POST", body = buildJsonObject {
            put("email", cleanEmail); put("username", cleanUsername); put("password", password); put("deviceName", deviceName)
        })
        acceptSession(base, reply)
    }
    override suspend fun loginWithPassword(identifier: String, password: String, deviceName: String) = operation {
        val cleanId = identifier.trim().lowercase()
        require(cleanId.isNotBlank() && password.isNotEmpty()) { "Escribe tu correo o nombre de usuario y contraseña" }
        val base = baseUrl()
        val reply = request(base, "login", "POST", body = buildJsonObject {
            put("identifier", cleanId); put("password", password); put("deviceName", deviceName)
        })
        acceptSession(base, reply)
    }
    private suspend fun acceptSession(base: String, reply: JsonObject) {
        val previous = session
        val user = reply.getValue("user").jsonObject
        val username = user["username"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        val next = Session(user.text("id"), user.text("email"), reply.text("sessionToken"), base, username)
        require(UUID_PATTERN.matches(next.owner) && TOKEN_PATTERN.matches(next.token))
        val profiles = profiles(reply)
        // Persist credentials before exposing account-owned profiles; startup can recover interrupted transitions.
        storeSession(next); session = next
        settings.useAccountProfiles(next.owner, profiles)
        mutable.update { it.copy(user = HavenAccountUser(next.owner, next.email, next.username), configured = true, needsSignIn = false,
            link = null, preview = null, devices = emptyList(), message = "Sesión iniciada", lastSyncedAt = null) }
        if (previous != null && previous.base == base && previous.token != next.token) scope.launch {
            runCatching { request(previous.base, "logout", "POST", previous.token) }
        }
    }
    private fun profiles(reply: JsonObject): List<ViewerProfile> {
        val list = reply.getValue("profiles").jsonArray
        require(list.size in 1..5)
        return list.map { element -> element.jsonObject.let {
            ViewerProfile(it.text("id"), ViewerProfile.cleanName(it.text("name")), ProfileAvatar.safeId(it.text("avatarId")))
        } }.also { require(it.all { p -> UUID_PATTERN.matches(p.id) && p.name.isNotBlank() } && it.distinctBy { p -> p.id }.size == it.size) }
    }
    private suspend fun applyProfiles(owner: String, reply: JsonObject) = settings.useAccountProfiles(owner, profiles(reply))
    override suspend fun saveProfile(id: String?, name: String, avatarId: String) = operation {
        val active = current()
        val reply = request(active.base, "profiles", "POST", active.token, buildJsonObject {
            put("id", id?.let(::JsonPrimitive) ?: JsonNull); put("name", ViewerProfile.cleanName(name)); put("avatarId", ProfileAvatar.safeId(avatarId))
        })
        applyProfiles(active.owner, reply)
    }
    override suspend fun deleteProfile(id: String) = operation {
        require(UUID_PATTERN.matches(id))
        val active = current(); applyProfiles(active.owner, request(active.base, "profiles/$id", "DELETE", active.token))
    }
    override suspend fun startDeviceLink(deviceName: String) = operation {
        pending?.let { previous -> runCatching { request(previous.base, "device/cancel", "POST", body = deviceBody(previous)) } }
        val base = baseUrl(); val reply = request(base, "device/start", "POST", body = buildJsonObject { put("name", deviceName) })
        val code = requireNotNull(HavenDeviceCode.parse(reply.text("code")))
        val value = Pending(reply.text("deviceId"), reply.text("deviceSecret"), base)
        require(UUID_PATTERN.matches(value.id) && TOKEN_PATTERN.matches(value.secret))
        pending = value
        mutable.update { it.copy(link = AccountDeviceLink(code, "HAVEN:LINK:$code", reply.getValue("expiresAt").jsonPrimitive.long), message = null) }
    }
    private fun deviceBody(value: Pending) = buildJsonObject { put("deviceId", value.id); put("deviceSecret", value.secret) }
    override suspend fun pollDeviceLink(): Boolean = operation {
        val value = pending ?: return@operation false
        require(value.base == baseUrl()) { "Cambió la dirección de la API. Genera otro código" }
        if (mutable.value.link?.expiresAt?.let { it <= System.currentTimeMillis() } == true) {
            mutable.update { it.copy(message = "El código caducó. Genera uno nuevo") }; return@operation false
        }
        val reply = request(value.base, "device/poll", "POST", body = deviceBody(value))
        if (reply["status"]?.jsonPrimitive?.content != "approved") return@operation false
        acceptSession(value.base, reply)
        runCatching { request(value.base, "device/ack", "POST", body = deviceBody(value)) }
        pending = null; true
    }
    override suspend fun cancelDeviceLink() = operation {
        val previous = pending; pending = null
        mutable.update { it.copy(link = null) }
        if (previous != null) runCatching { request(previous.base, "device/cancel", "POST", body = deviceBody(previous)) }
        Unit
    }
    override suspend fun previewDevice(code: String) = operation {
        val clean = requireNotNull(HavenDeviceCode.parse(code)) { "Escribe los ocho caracteres del código de HAVEN" }
        val active = current(); val reply = request(active.base, "device/preview", "POST", active.token, buildJsonObject { put("code", clean) })
        mutable.update { it.copy(preview = DeviceLinkPreview(clean, reply.text("name"), reply.getValue("expiresAt").jsonPrimitive.long), message = null) }
    }
    override suspend fun approveDevice() = operation {
        val preview = requireNotNull(mutable.value.preview); val active = current()
        request(active.base, "device/approve", "POST", active.token, buildJsonObject { put("code", preview.code) })
        mutable.update { it.copy(preview = null, message = "Dispositivo autorizado. Ya puedes elegir tu perfil en esa pantalla") }
    }
    override suspend fun refreshDevices() = operation {
        val active = current(); val reply = request(active.base, "sessions", token = active.token)
        val rows = reply.getValue("devices").jsonArray; require(rows.size <= 20)
        mutable.update { state -> state.copy(devices = rows.map { it.jsonObject.let { row ->
            AccountDevice(row.text("id"), row.text("name"), row.getValue("createdAt").jsonPrimitive.long,
                row["current"]?.jsonPrimitive?.booleanOrNull == true)
        } }) }
    }
    override suspend fun revokeDevice(id: String) = operation {
        require(UUID_PATTERN.matches(id)); val active = current()
        request(active.base, "sessions/$id", "DELETE", active.token)
        mutable.update { it.copy(devices = it.devices.filterNot { device -> device.id == id }, message = "Sesión del dispositivo cerrada") }
    }
    override suspend fun signOut() = operation {
        val previous = session; session = null; pending = null
        vault.clear(VAULT_ID); settings.useAccountProfiles(null)
        mutable.value = HavenAccountState(
            initializing = false,
            configured = mutable.value.configured,
            passwordAuthEnabled = mutable.value.passwordAuthEnabled,
            googleAuthEnabled = mutable.value.googleAuthEnabled,
            message = "Sesión cerrada. Tus perfiles locales se conservan",
        )
        if (previous != null && runCatching { baseUrl() }.getOrNull() == previous.base) {
            runCatching { request(previous.base, "logout", "POST", previous.token) }
                .onFailure { mutable.update { it.copy(message = "Sesión cerrada aquí. No se pudo confirmar el cierre en el servidor; puedes revocarla desde otro dispositivo") } }
        }
        Unit
    }
    override suspend fun syncLibrary() = withContext(Dispatchers.IO) {
        if (lock.isLocked || session == null || settings.accountOwnerId == null || mutable.value.needsSignIn) return@withContext
        operation {
            val active = current(); if (settings.accountOwnerId != active.owner) return@operation
            val profile = settings.currentProfileId; require(UUID_PATTERN.matches(profile))
            val key = "account-${active.owner}-$profile"
            val baseline = vault.get(key, "baseline")?.let { runCatching { LibrarySyncWire.decode(Json.parseToJsonElement(it)) }.getOrNull() } ?: PublicLibrarySnapshot()
            val local = library.exportPublicLibrary(profile)
            fun fetchRemote() = request(active.base, "profiles/$profile/library", token = active.token)
            var remote = fetchRemote()
            repeat(3) {
                currentCoroutineContext().ensureActive()
                val incoming = LibrarySyncWire.decode(remote.getValue("state"))
                val merged = mergePublicLibraries(baseline, local, incoming)
                try {
                    val committed = if (merged == incoming) incoming else LibrarySyncWire.decode(request(active.base,
                        "profiles/$profile/library", "PUT", active.token, buildJsonObject {
                            put("revision", remote.getValue("revision")); put("state", LibrarySyncWire.encode(merged))
                        }).getValue("state"))
                    currentCoroutineContext().ensureActive()
                    library.mergePublicLibrary(local, committed, profile)
                    vault.put(key, "baseline", LibrarySyncWire.encode(committed).toString())
                    mutable.update { it.copy(lastSyncedAt = System.currentTimeMillis()) }
                    return@operation
                } catch (error: HttpFailure) { if (error.status != 409) throw error; remote = fetchRemote() }
            }
            throw IllegalStateException("La biblioteca cambió en otro dispositivo. Vuelve a sincronizar")
        }
    }
    private fun friendly(error: Throwable): String = when (error) {
        is HttpFailure, is IllegalArgumentException -> error.message ?: "Revisa la configuración de cuentas"
        else -> "No se pudo conectar. Tu biblioteca local se conserva"
    }
    private fun JsonObject.text(key: String): String = requireNotNull(this[key]?.jsonPrimitive?.contentOrNull).also { require(it.length <= 2048) }
    companion object {
        private const val VAULT_ID = "haven_account_session"
        private val UUID_PATTERN = Regex("[0-9a-fA-F-]{36}")
        private val TOKEN_PATTERN = Regex("[A-Za-z0-9_-]{43}")
        private val USERNAME_PATTERN = Regex("[a-z0-9._-]{3,24}")
    }
}
