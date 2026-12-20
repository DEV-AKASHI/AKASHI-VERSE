package com.akashiverse.core.data

import com.akashiverse.core.model.ApiUrlPolicy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Automatic public HTTPS endpoint discovery for Haven API.
 *
 * Reads a public GitHub Gist JSON pointer (zero tokens embedded in the APK) when the
 * currently configured Quick Tunnel URL stops responding (for example after the Linux
 * server reboots or reconnects following an outage).
 */
object HavenEndpointDiscovery {

    private val TRUSTED_HOSTS = setOf(
        "api.github.com",
        "gist.githubusercontent.com",
        "raw.githubusercontent.com",
    )

    private const val PREFERRED_FILE_NAME = "haven-endpoint.json"

    fun isTrustedDiscoveryUrl(rawUrl: String?): Boolean {
        val clean = rawUrl?.trim().orEmpty()
        if (!clean.startsWith("https://", ignoreCase = true)) return false
        val host = runCatching { URI(clean).host?.lowercase() }.getOrNull() ?: return false
        return host in TRUSTED_HOSTS
    }

    /**
     * Extracts and validates the public HTTPS `apiUrl` from either:
     * 1. GitHub Gist API response (`{ "files": { "haven-endpoint.json": { "content": "..." } } }`)
     * 2. Direct JSON payload (`{ "apiUrl": "https://..." }`)
     */
    fun extractApiUrlFromPayload(rawBody: String, json: Json): String? {
        val root = runCatching { json.parseToJsonElement(rawBody).jsonObject }.getOrNull() ?: return null

        // Case 1: GitHub Gist API { "url": "https://api.github.com/gists/...", "files": { "<name>": { "content": "<json>" } } }
        // Must be inspected BEFORE top-level "url" so the Gist API's own metadata URL is never mistaken for apiUrl.
        val files = root["files"]?.let { runCatching { it.jsonObject }.getOrNull() }
        if (files != null) {
            val orderedEntries = buildList {
                files[PREFERRED_FILE_NAME]?.let { add(it) }
                files.entries
                    .filter { it.key != PREFERRED_FILE_NAME && it.key.endsWith(".json", ignoreCase = true) }
                    .forEach { add(it.value) }
            }
            for (entry in orderedEntries) {
                val content = runCatching { entry.jsonObject["content"]?.jsonPrimitive?.contentOrNull }
                    .getOrNull()
                    ?.trim()
                    .orEmpty()
                if (content.isEmpty()) continue
                val innerObj = runCatching { json.parseToJsonElement(content).jsonObject }.getOrNull()
                if (innerObj != null) {
                    extractValidatedApiUrl(innerObj)?.let { return it }
                }
            }
        }

        // Case 2: direct JSON { "apiUrl": "https://..." }
        return extractValidatedApiUrl(root)
    }

    private fun extractValidatedApiUrl(obj: JsonObject): String? {
        val raw = obj["apiUrl"]?.jsonPrimitive?.contentOrNull
            ?: obj["api_url"]?.jsonPrimitive?.contentOrNull
            ?: obj["url"]?.jsonPrimitive?.contentOrNull
            ?: return null
        val normalized = ApiUrlPolicy.normalize(raw)
        if (!ApiUrlPolicy.isPublicHttpsUrl(normalized)) return null
        val host = runCatching { URI(normalized).host?.lowercase() }.getOrNull()
        if (host in TRUSTED_HOSTS) return null
        return normalized
    }

    fun fetchDiscoveredApiUrl(
        discoveryUrl: String,
        okHttpClient: OkHttpClient,
        json: Json,
    ): String? {
        val cleanDiscovery = discoveryUrl.trim()
        if (!isTrustedDiscoveryUrl(cleanDiscovery)) return null

        val client = okHttpClient.newBuilder()
            .connectTimeout(5_000, TimeUnit.MILLISECONDS)
            .readTimeout(5_000, TimeUnit.MILLISECONDS)
            .callTimeout(7_000, TimeUnit.MILLISECONDS)
            .build()

        val request = Request.Builder()
            .url(cleanDiscovery)
            .header("Accept", "application/vnd.github+json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "HAVEN-Android")
            .get()
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body.string()
                if (body.isBlank()) return@use null
                extractApiUrlFromPayload(body, json)
            }
        }.getOrNull()
    }
}
