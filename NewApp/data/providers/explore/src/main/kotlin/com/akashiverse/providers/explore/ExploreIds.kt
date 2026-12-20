package com.akashiverse.providers.explore

import java.nio.charset.StandardCharsets
import java.util.Base64

/** Proveedores adultos soportados dentro de «Explorar». */
enum class ExploreSource(
    val code: String,
    val providerId: String,
    val displayName: String,
) {
    PORNHUB("ph", "explore_ph", "Pornhub"),
    XVIDEOS("xv", "explore_xv", "XVideos"),
    EPORNER("ep", "explore_ep", "Eporner"),
    JAV_ES("je", "explore_je", "JAV Español"),
    XNXX("xn", "explore_xn", "XNXX"),
}

/**
 * Identificadores seguros para la sección «Explorar».
 * - XVideos conserva el formato clásico `explore:<base64UrlSafe>`.
 * - Otras fuentes usan `explore:<código>:<base64UrlSafe>`.
 * Evitan `/` o caracteres reservados en rutas de Compose Navigation.
 */
object ExploreIds {
    const val PREFIX = "explore:"

    data class Parsed(
        val source: ExploreSource,
        val payload: String,
    )

    fun isExploreId(id: String): Boolean = id.startsWith(PREFIX)

    fun encode(relativePath: String, source: ExploreSource = ExploreSource.XVIDEOS): String {
        val clean = if (source == ExploreSource.EPORNER || source == ExploreSource.JAV_ES) {
            relativePath.trim()
        } else {
            relativePath.trimStart('/')
        }
        val encoded = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(clean.toByteArray(StandardCharsets.UTF_8))
        return if (source == ExploreSource.XVIDEOS) {
            "$PREFIX$encoded"
        } else {
            "$PREFIX${source.code}:$encoded"
        }
    }

    fun decode(id: String): Parsed? {
        if (!isExploreId(id)) return null
        val rest = id.removePrefix(PREFIX)
        if (rest.isBlank()) return null
        val colonIdx = rest.indexOf(':')
        val (source, payload) = if (colonIdx in 1..4) {
            val code = rest.substring(0, colonIdx)
            val matched = ExploreSource.entries.firstOrNull { it.code == code }
            if (matched != null) {
                matched to rest.substring(colonIdx + 1)
            } else {
                ExploreSource.XVIDEOS to rest
            }
        } else {
            ExploreSource.XVIDEOS to rest
        }
        if (payload.isBlank()) return null
        val decoded = runCatching {
            String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8)
        }.getOrNull() ?: return null
        return Parsed(source = source, payload = decoded)
    }

    fun decodePath(id: String): String? = decode(id)?.payload
}
