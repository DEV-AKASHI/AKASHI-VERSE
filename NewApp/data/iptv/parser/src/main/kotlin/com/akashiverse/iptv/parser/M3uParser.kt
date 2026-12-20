package com.akashiverse.iptv.parser

import com.akashiverse.core.model.Channel

/**
 * Parser M3U/M3U8 por streaming. Lee línea a línea y emite canales sin cargar la lista completa
 * en memoria. Las líneas malformadas se ignoran; `#EXTINF` sin URL nunca produce un canal.
 */
object M3uParser {
    private val attributeRegex = Regex("([A-Za-z0-9_-]+)=\"([^\"]*)\"")
    private val leadingAttributesRegex = Regex("^(?:[A-Za-z0-9_-]+=\"[^\"]*\"\\s*)+,\\s*")

    fun parse(lines: Sequence<String>): Sequence<Channel> = sequence {
        var pending: ExtInf? = null
        val pendingHeaders = linkedMapOf<String, String>()
        for (rawLine in lines) {
            val line = rawLine.trim().trimStart('\uFEFF')
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    pending = parseExtInf(line)
                    pendingHeaders.clear()
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) ||
                    line.startsWith("#EXTHTTP:", ignoreCase = true) -> {
                    parseHeaderDirective(line.substringAfter(':'))?.let { (key, value) ->
                        pendingHeaders[key] = value
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    pending?.let { ext ->
                        val (url, inlineHeaders) = splitInlineHeaders(line)
                        if (isPlayableUrl(url)) yield(ext.toChannel(url, pendingHeaders + inlineHeaders))
                    }
                    pending = null
                    pendingHeaders.clear()
                }
            }
        }
    }

    /** Parsea un `BufferedReader` sin materializar el archivo. */
    fun parse(reader: java.io.BufferedReader): Sequence<Channel> = parse(reader.lineSequence())

    /** Descarta líneas de texto que no parecen un stream. */
    private fun isPlayableUrl(url: String): Boolean =
        url.contains("://") ||
            url.endsWith(".ts", ignoreCase = true) ||
            url.endsWith(".m3u8", ignoreCase = true) ||
            url.endsWith(".mp4", ignoreCase = true)

    private fun parseExtInf(line: String): ExtInf? {
        val attributes = attributeRegex.findAll(line)
            .associate { it.groupValues[1].lowercase() to it.groupValues[2] }

        val commaIndex = line.indexOf(',')
        val afterComma = if (commaIndex >= 0) line.substring(commaIndex + 1).trim() else ""
        // Algunas listas (LegalStream) escriben los atributos después del primer separador:
        // "#EXTINF:0, tvg-logo=\"\" group-title=\"\",Nombre". El nombre real va tras el último.
        val title = afterComma.replaceFirst(leadingAttributesRegex, "").trim()
        val name = title.ifBlank { attributes["tvg-name"] }.orEmpty().trim()
        if (name.isEmpty()) return null

        return ExtInf(
            name = name,
            tvgId = attributes["tvg-id"]?.takeIf { it.isNotBlank() },
            tvgName = attributes["tvg-name"]?.takeIf { it.isNotBlank() },
            logoUrl = attributes["tvg-logo"]?.takeIf { it.isNotBlank() },
            group = attributes["group-title"]?.takeIf { it.isNotBlank() },
        )
    }

    private data class ExtInf(
        val name: String,
        val tvgId: String?,
        val tvgName: String?,
        val logoUrl: String?,
        val group: String?,
    ) {
        fun toChannel(url: String, headers: Map<String, String>): Channel = Channel(
            id = tvgId ?: "$name-${url.hashCode()}",
            name = name,
            url = url,
            tvgId = tvgId,
            tvgName = tvgName,
            logoUrl = logoUrl,
            group = group,
            headers = headers,
        )
    }

    private fun parseHeaderDirective(raw: String): Pair<String, String>? {
        val separator = raw.indexOf('=')
        if (separator <= 0) return null
        val rawKey = raw.substring(0, separator).trim().lowercase()
        val value = raw.substring(separator + 1).trim()
        if (value.isEmpty()) return null
        val key = when (rawKey) {
            "http-referrer", "referrer", "referer" -> "Referer"
            "http-user-agent", "user-agent" -> "User-Agent"
            else -> return null
        }
        return key to value
    }

    private fun splitInlineHeaders(line: String): Pair<String, Map<String, String>> {
        val separator = line.indexOf('|')
        if (separator <= 0) return line to emptyMap()
        val url = line.substring(0, separator).trim()
        val headers = line.substring(separator + 1)
            .split('&')
            .mapNotNull(::parseHeaderDirective)
            .toMap()
        return url to headers
    }
}
