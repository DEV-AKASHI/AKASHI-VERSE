package com.akashiverse.core.data

import com.akashiverse.core.model.Channel
import java.net.URI

/**
 * Reglas puras de fiabilidad para señales de TV en vivo:
 * - Descarta relés domésticos por IP cruda en HTTP (`http://190.83.x.x:8090/...`) de listas
 *   públicas no curadas (principal causa de "señal caída" en canales como ESPN).
 * - Rechaza manifiestos HLS con DRM (`SAMPLE-AES` / `KEYFORMAT`), playlists VOD terminadas
 *   (`#EXT-X-ENDLIST`) y segmentos que devuelven HTML/JSON/texto en lugar de bytes de media.
 */
object LiveStreamHealthPolicy {

    private val IPV4_HOST = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")
    private val UNRELIABLE_LABEL = Regex("\\[(?:geo-blocked|not 24/7)\\]", RegexOption.IGNORE_CASE)
    private val UNSUPPORTED_DRM = Regex("#EXT-X-KEY:.*(?:METHOD=SAMPLE-AES|KEYFORMAT=\"(?!identity))", RegexOption.IGNORE_CASE)
    private val AES_128_TAG = Regex("#EXT-X-KEY:.*METHOD=AES-128", RegexOption.IGNORE_CASE)
    private val AES_128_URI = Regex("#EXT-X-KEY:[^\\r\\n]*URI=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
    private val ENDLIST_TAG = Regex("(?:^|\\r?\\n)#EXT-X-ENDLIST(?:\\s*$|\\r?\\n)", RegexOption.IGNORE_CASE)

    fun isRawIpStreamUrl(url: String): Boolean {
        val host = runCatching { URI(url.trim()).host }.getOrNull().orEmpty()
        return IPV4_HOST.matches(host)
    }

    fun isReliablePublicChannelCandidate(channel: Channel): Boolean {
        val cleanUrl = channel.url.trim()
        val lower = cleanUrl.lowercase()
        val hasSupportedScheme = lower.startsWith("https://") || lower.startsWith("http://")
        if (!hasSupportedScheme) return false
        val hasStreamPath = lower.contains(".m3u8") ||
            lower.contains(".mp4") ||
            lower.contains(".mpd") ||
            lower.contains("/live/") ||
            lower.contains("/hls/")
        if (!hasStreamPath) return false
        if (UNRELIABLE_LABEL.containsMatchIn(channel.name)) return false
        return true
    }

    fun isPrioritySportsChannel(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith("espn") ||
            "bein" in lower ||
            "tudn" in lower ||
            "fox sports" in lower ||
            "claro sports" in lower ||
            "red bull" in lower ||
            "cbs sports" in lower ||
            "tyc" in lower ||
            "win sports" in lower
    }

    fun channelReliabilityScore(channel: Channel): Int {
        val url = channel.url.trim()
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val isRawIp = isRawIpStreamUrl(url)
        var score = when {
            isRawIp && !isHttps -> -4
            isRawIp -> -1
            isHttps -> 4
            else -> 1
        }
        if (!channel.logoUrl.isNullOrBlank()) score += 2
        if (!isRawIp && (channel.id.startsWith("iptv-") || channel.id.startsWith("mx-") || channel.id.startsWith("mxplus-"))) {
            score += 2
        }
        return score
    }

    fun isHealthyLiveHlsManifest(manifest: String): Boolean {
        val clean = manifest.removePrefix("\uFEFF").trim()
        if (!clean.lineSequence().any { it.trim() == "#EXTM3U" }) return false
        if (UNSUPPORTED_DRM.containsMatchIn(clean)) return false
        if (ENDLIST_TAG.containsMatchIn(clean)) return false
        return true
    }

    fun isAes128Encrypted(manifest: String): Boolean = AES_128_TAG.containsMatchIn(manifest)

    fun extractAes128KeyUri(manifest: String): String? =
        if (isAes128Encrypted(manifest)) AES_128_URI.find(manifest)?.groupValues?.getOrNull(1) else null

    fun isBinaryMediaSegment(
        bytes: ByteArray,
        contentType: String,
        encryptedAes128: Boolean = false,
    ): Boolean {
        if (bytes.isEmpty()) return false
        val ct = contentType.lowercase()
        if (ct.contains("text/html") || ct.contains("application/json") || ct.contains("text/plain")) return false
        val asciiPrefix = bytes.copyOfRange(0, minOf(bytes.size, 64))
            .toString(Charsets.UTF_8)
            .trimStart()
            .lowercase()
        if (asciiPrefix.startsWith("<!doctype") || asciiPrefix.startsWith("<html") || asciiPrefix.startsWith("{\"error")) {
            return false
        }
        if (encryptedAes128) return bytes.size >= 16
        if (bytes[0] == 0x47.toByte()) return true
        if (bytes.size >= 8) {
            val box = String(bytes, 4, 4, Charsets.US_ASCII)
            if (box == "ftyp" || box == "styp" || box == "moof" || box == "sidx" || box == "mdat") return true
        }
        if (bytes.size >= 4 &&
            bytes[0] == 0x1A.toByte() &&
            bytes[1] == 0x45.toByte() &&
            bytes[2] == 0xDF.toByte() &&
            bytes[3] == 0xA3.toByte()
        ) return true
        return false
    }
}
