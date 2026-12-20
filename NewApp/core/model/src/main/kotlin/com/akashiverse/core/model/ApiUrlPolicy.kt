package com.akashiverse.core.model

import java.net.URI

/**
 * Pure URL selection rules for Haven API connectivity over the public internet.
 *
 * Keeps a public HTTPS tunnel URL ahead of any previously stored local/private address
 * so mobile and TV clients never silently fall back to USB reverse, localhost, or LAN IPs.
 */
object ApiUrlPolicy {
    fun normalize(raw: String?): String = raw?.trim().orEmpty().trimEnd('/')

    fun isValidHttpUrl(raw: String?): Boolean {
        val clean = normalize(raw)
        if (clean.isEmpty()) return false
        return runCatching {
            val uri = URI(clean)
            val scheme = uri.scheme?.lowercase()
            (scheme == "https" || scheme == "http") &&
                !uri.host.isNullOrBlank() &&
                uri.rawUserInfo == null &&
                uri.rawQuery == null &&
                uri.rawFragment == null
        }.getOrDefault(false)
    }

    fun isLocalOrPrivateUrl(raw: String?): Boolean {
        val clean = normalize(raw)
        if (clean.isEmpty()) return false
        val host = runCatching { URI(clean).host?.lowercase()?.trim('[', ']') }.getOrNull() ?: return false
        if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host == "0.0.0.0") return true
        if (host == "10.0.2.2" || host == "10.0.3.2" || host.endsWith(".local")) return true
        val octets = host.split('.')
        if (octets.size == 4) {
            val a = octets[0].toIntOrNull()
            val b = octets[1].toIntOrNull()
            if (a != null && b != null) {
                if (a == 10 || a == 127) return true
                if (a == 192 && b == 168) return true
                if (a == 172 && b in 16..31) return true
            }
        }
        return false
    }

    fun isPublicHttpsUrl(raw: String?): Boolean {
        val clean = normalize(raw)
        if (!isValidHttpUrl(clean)) return false
        return clean.startsWith("https://", ignoreCase = true) && !isLocalOrPrivateUrl(clean)
    }

    fun isTemporaryQuickTunnelUrl(raw: String?): Boolean {
        val host = runCatching { URI(normalize(raw)).host?.lowercase() }.getOrNull() ?: return false
        return host.endsWith(".trycloudflare.com")
    }

    /**
     * Resolves the effective URL exposed by settings:
     * - A previously persisted local/LAN address never overrides an active public HTTPS default.
     * - A rotated quick-tunnel default replaces an older quick-tunnel URL from an earlier build,
     *   while a URL explicitly saved by the user after that build remains preserved.
     */
    fun resolveEffectiveUrl(
        storedUrl: String?,
        defaultUrl: String,
        lastAppliedDefaultUrl: String? = null,
    ): String {
        val stored = normalize(storedUrl)
        val def = normalize(defaultUrl)
        val lastDef = normalize(lastAppliedDefaultUrl)

        if (stored.isEmpty()) return def
        if (isPublicHttpsUrl(def)) {
            if (isLocalOrPrivateUrl(stored)) return def
            if (isTemporaryQuickTunnelUrl(stored) && stored != def && lastDef != def) return def
        }
        return stored
    }

    /**
     * Candidate order for [ProviderBootstrap]: always prioritizes public HTTPS URLs first,
     * without injecting hardcoded localhost or home LAN IPs.
     */
    fun orderedReachableCandidates(configured: String?, defaultUrl: String): List<String> {
        val unique = listOf(normalize(configured), normalize(defaultUrl))
            .filter(::isValidHttpUrl)
            .distinct()
        val (publicHttps, others) = unique.partition(::isPublicHttpsUrl)
        return if (publicHttps.isNotEmpty()) publicHttps else others
    }
}
