package com.akashiverse.feature.settings

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

internal sealed interface RealDebridVerifyResult {
    data class Verified(val statusLabel: String, val message: String) : RealDebridVerifyResult
    data class Failed(val message: String) : RealDebridVerifyResult
}

/** Diagnoses only the configured API, not ProviderBootstrap's fallback or stream readiness. */
internal class ApiConnectionProbe(
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    private val nanoTime: () -> Long = System::nanoTime,
) {
    suspend fun check(baseUrl: String): String {
        if (baseUrl.isBlank()) return "Sin URL configurada"
        val endpoint = healthEndpoint(baseUrl) ?: return "URL de API no válida"
        return withTimeoutOrNull(TOTAL_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                suspendCancellableCoroutine { continuation ->
                    var connection: HttpURLConnection? = null
                    try {
                        val started = nanoTime()
                        val request = openConnection(endpoint)
                        connection = request
                        continuation.invokeOnCancellation { request.disconnect() }
                        if (continuation.isActive) {
                            request.connectTimeout = 5_000
                            request.readTimeout = 5_000
                            request.requestMethod = "GET"
                            request.instanceFollowRedirects = false
                            request.useCaches = false
                            request.setRequestProperty("Accept", "application/json")
                            val code = request.responseCode
                            val result = when {
                                code !in 200..299 -> "API no disponible · HTTP $code"
                                !isJson(request.contentType) -> "La respuesta no corresponde a la API"
                                else -> {
                                    val bytes = request.inputStream.use { it.readBytesBounded() }
                                    if (bytes != null && isHealthyResponse(bytes.toString(Charsets.UTF_8))) {
                                        val duration = TimeUnit.NANOSECONDS.toMillis(nanoTime() - started).coerceAtLeast(0)
                                        "API disponible · $duration ms"
                                    } else "La respuesta no corresponde a la API"
                                }
                            }
                            continuation.resume(result)
                        }
                    } catch (cancelled: CancellationException) {
                        continuation.cancel(cancelled)
                    } catch (_: Exception) {
                        continuation.resume("Sin respuesta de la API configurada")
                    } finally {
                        connection?.disconnect()
                    }
                }
            }
        } ?: "Tiempo de espera de la API agotado"
    }

    suspend fun verifyRealDebrid(baseUrl: String, token: String): RealDebridVerifyResult {
        val cleanToken = token.trim()
        if (cleanToken.length < 10) {
            return RealDebridVerifyResult.Failed("El token API de Real-Debrid es demasiado corto.")
        }
        val endpoint = debridVerifyEndpoint(baseUrl)
            ?: return RealDebridVerifyResult.Failed("Se requiere conexión HTTPS activa para verificar Real-Debrid.")
        return withTimeoutOrNull(TOTAL_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                suspendCancellableCoroutine { continuation ->
                    var connection: HttpURLConnection? = null
                    try {
                        val request = openConnection(endpoint)
                        connection = request
                        continuation.invokeOnCancellation { request.disconnect() }
                        if (continuation.isActive) {
                            request.connectTimeout = 6_000
                            request.readTimeout = 8_000
                            request.requestMethod = "POST"
                            request.instanceFollowRedirects = false
                            request.useCaches = false
                            request.doOutput = true
                            request.setRequestProperty("Accept", "application/json")
                            request.setRequestProperty("Content-Type", "application/json")
                            request.setRequestProperty("X-Real-Debrid-Token", cleanToken)
                            request.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
                            val code = request.responseCode
                            val stream = if (code in 200..299) request.inputStream else request.errorStream
                            val rawBody = stream?.use { it.readBytesBounded() }?.toString(Charsets.UTF_8).orEmpty()
                            continuation.resume(parseDebridVerifyResponse(code, rawBody))
                        }
                    } catch (cancelled: CancellationException) {
                        continuation.cancel(cancelled)
                    } catch (_: Exception) {
                        continuation.resume(
                            RealDebridVerifyResult.Failed("No pudimos verificar Real-Debrid. Comprueba tu conexión."),
                        )
                    } finally {
                        connection?.disconnect()
                    }
                }
            }
        } ?: RealDebridVerifyResult.Failed("Tiempo de espera agotado al verificar Real-Debrid.")
    }

    private fun java.io.InputStream.readBytesBounded(): ByteArray? {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(1_024)
        while (output.size() <= MAX_BODY_BYTES) {
            val count = read(buffer, 0, minOf(buffer.size, MAX_BODY_BYTES + 1 - output.size()))
            if (count == -1) return output.toByteArray()
            output.write(buffer, 0, count)
        }
        return null
    }

    internal companion object {
        private const val TOTAL_TIMEOUT_MS = 10_000L
        private const val MAX_BODY_BYTES = 16_384

        fun healthEndpoint(baseUrl: String): URL? = try {
            val base = URI(baseUrl.trim())
            if (base.scheme?.lowercase() !in setOf("http", "https") || base.host.isNullOrBlank() ||
                base.rawUserInfo != null || base.rawQuery != null || base.rawFragment != null
            ) null
            else URI(base.toASCIIString().trimEnd('/') + "/health").toURL()
        } catch (_: Exception) {
            null
        }

        fun debridVerifyEndpoint(baseUrl: String): URL? = try {
            val base = URI(baseUrl.trim())
            val scheme = base.scheme?.lowercase()
            val host = base.host?.lowercase()
            val isAllowedScheme = scheme == "https" ||
                (scheme == "http" && host in setOf("127.0.0.1", "localhost", "10.0.2.2"))
            if (!isAllowedScheme || host.isNullOrBlank() ||
                base.rawUserInfo != null || base.rawQuery != null || base.rawFragment != null
            ) null
            else URI(base.toASCIIString().trimEnd('/') + "/api/v1/debrid/verify").toURL()
        } catch (_: Exception) {
            null
        }

        fun parseDebridVerifyResponse(code: Int, body: String): RealDebridVerifyResult {
            val json = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            if (code in 200..299 && json != null) {
                val ok = (json["success"] as? JsonPrimitive)?.booleanOrNull == true
                val account = json["account"] as? JsonObject
                if (ok && account != null) {
                    val username = (account["username"] as? JsonPrimitive)?.content?.trim().orEmpty()
                        .ifEmpty { "Real-Debrid" }
                    val isPremium = (account["isPremium"] as? JsonPrimitive)?.booleanOrNull == true
                    val days = (account["premiumDaysLeft"] as? JsonPrimitive)?.intOrNull ?: 0
                    val label = if (isPremium) {
                        if (days > 0) "Premium · $username ($days días)" else "Premium · $username"
                    } else {
                        "Cuenta gratuita · $username"
                    }
                    val message = if (isPremium) {
                        "Real-Debrid conectado: $label. Se priorizarán enlaces 4K HDR instantáneos."
                    } else {
                        "Cuenta conectada ($username), pero requiere Real-Debrid Premium activo para enlaces instantáneos."
                    }
                    return RealDebridVerifyResult.Verified(statusLabel = label, message = message)
                }
            }
            val serverError = (json?.get("error") as? JsonPrimitive)?.content?.trim().orEmpty()
            return RealDebridVerifyResult.Failed(
                when {
                    code == 401 -> "Token de Real-Debrid inválido o caducado."
                    serverError.isNotEmpty() -> serverError
                    else -> "No se pudo verificar el token (HTTP $code)."
                },
            )
        }

        fun isHealthyResponse(body: String): Boolean = try {
            val json = Json.parseToJsonElement(body) as? JsonObject
            (json?.get("success") as? JsonPrimitive)?.let { !it.isString && it.booleanOrNull == true } == true &&
                (json?.get("status") as? JsonPrimitive)?.let { it.isString && it.content == "ok" } == true &&
                // Shape of haven-api/src/server.js /health, not an arbitrary {status: ok}.
                (json?.get("uptimeSec") as? JsonPrimitive)?.let {
                    !it.isString && it.content.toLongOrNull()?.let { uptime -> uptime >= 0 } == true
                } == true
        } catch (_: Exception) {
            false
        }

        private fun isJson(contentType: String?): Boolean =
            contentType?.substringBefore(';')?.trim()?.equals("application/json", ignoreCase = true) == true
    }
}
