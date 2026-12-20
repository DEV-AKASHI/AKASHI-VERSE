package com.akashiverse.providers.peliapi

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.RelatedTitle
import com.akashiverse.core.model.Season
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.SubtitleSpec

/** Traduce DTOs de peliapi a modelos limpios de dominio. */
internal object PeliapiMapper {
    private val yearRegex = Regex("\\d{4}")
    private val leadingNoiseRegex = Regex(
        "^(?:(?:ver|moviepeliadguardoplus|peliadguardoplus|pelisplushd|repelishd)\\s*[-:|]?\\s*)+",
        RegexOption.IGNORE_CASE,
    )
    private val trailingNoiseRegex = Regex(
        "(?:\\s*[-|•]?\\s*(?:online\\s+gratis(?:\\s+hd)?|online\\s+hd|gratis\\s+hd|sub\\s+espa[ñn]ol|latino\\s+hd|en\\s+espa[ñn]ol|hd\\s+online|moviepeliadguardoplus|peliadguardoplus|online|gratis|hd))+$",
        RegexOption.IGNORE_CASE,
    )
    private val domainSpamRegex = Regex(
        "(?i)\\b(?:moviepeliadguardoplus|peliadguardoplus|adguardoplus)\\b",
    )

    private val numericEntityRegex = Regex("&#(\\d+);")
    private val hexEntityRegex = Regex("&#x([0-9a-fA-F]+);")

    private val mojibakeHintRegex = Regex(
        "(?:[ÃÂÐÑØÙÎÏâ][\u0080-\u00BF\u20AC\u2018-\u2022\u0152-\u0178]|[\u0080-\u009F])",
    )
    private val brokenCharsRegex = Regex("[\u0080-\u009F\uFFFD]")
    private val cp1252: java.nio.charset.Charset by lazy {
        runCatching { java.nio.charset.Charset.forName("windows-1252") }
            .getOrDefault(Charsets.ISO_8859_1)
    }

    internal fun fixMojibake(raw: String): String {
        if (!mojibakeHintRegex.containsMatchIn(raw)) return raw
        val bytes = ByteArray(raw.length)
        var byteLen = 0
        for (ch in raw) {
            when {
                ch.code <= 0xFF -> bytes[byteLen++] = ch.code.toByte()
                else -> {
                    val encoded = ch.toString().toByteArray(cp1252)
                    if (encoded.size != 1 || encoded[0] == '?'.code.toByte()) {
                        return raw
                    }
                    bytes[byteLen++] = encoded[0]
                }
            }
        }
        return runCatching {
            val repaired = String(bytes, 0, byteLen, Charsets.UTF_8)
            if (repaired.contains('\uFFFD') || repaired.length >= raw.length) raw else repaired
        }.getOrDefault(raw)
    }

    internal fun decodeHtmlEntities(raw: String): String {
        var text = fixMojibake(raw)
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#039;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&hellip;", "...")
            .replace("&ndash;", "-")
            .replace("&mdash;", "—")
            .replace("&lsquo;", "'")
            .replace("&rsquo;", "'")
            .replace("&ldquo;", "\"")
            .replace("&rdquo;", "\"")
        text = numericEntityRegex.replace(text) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        text = hexEntityRegex.replace(text) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
        }
        return text
    }

    internal fun cleanTitle(raw: String, fallbackSlug: String = ""): String {
        val decoded = decodeHtmlEntities(raw).trim()
        val cleaned = decoded
            .replace(brokenCharsRegex, "")
            .replace(domainSpamRegex, " ")
            .replace(leadingNoiseRegex, "")
            .replace(trailingNoiseRegex, "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        if (cleaned.isNotEmpty()) return cleaned
        val slugTitle = fallbackSlug.substringAfterLast('/')
            .replace(Regex("-\\d+$"), "")
            .replace('-', ' ')
            .trim()
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
        return slugTitle.ifEmpty { decoded }
    }

    fun section(type: MediaType, items: List<MediaItem>): CatalogSection = CatalogSection(
        id = "${PeliapiProvider.PROVIDER_ID}-${type.name.lowercase()}",
        title = when (type) {
            MediaType.MOVIE -> "Películas"
            MediaType.SERIES -> "Series"
            MediaType.ANIME -> "Anime"
            MediaType.LIVE -> "En vivo"
        },
        items = items,
    )

    fun episodeUpdate(dto: MediaItemDto): MediaItem? {
        val episode = dto.episodeNumber?.takeIf { it > 0 } ?: return null
        val season = dto.seasonNumber?.takeIf { it > 0 } ?: return null
        val item = mediaItem(dto) ?: return null
        if (item.type != MediaType.ANIME && item.type != MediaType.SERIES) return null
        val slug = dto.slug.ifBlank { dto.id }
        return item.copy(id = PeliapiIds.episode(item.type, slug, season, episode, dto.provider))
    }

    fun mediaItem(dto: MediaItemDto): MediaItem? {
        val slug = dto.slug.ifBlank { dto.id }
        val title = cleanTitle(dto.title, slug)
        if (title.isEmpty() || slug.isBlank()) return null
        val type = dto.type.toMediaType()

        return MediaItem(
            id = PeliapiIds.media(type, slug, dto.provider),
            title = title,
            posterUrl = dto.poster?.takeIf { it.isNotBlank() },
            backdropUrl = (dto.backdropUrl ?: dto.backdrop)?.takeIf { it.isNotBlank() },
            rating = dto.rating?.toDoubleOrNull(),
            year = releaseYear(dto.year?.toString(), dto.title),
            type = type,
            providerId = PeliapiProvider.PROVIDER_ID,
        )
    }

    fun detail(dto: InfoDto, fallbackProvider: String? = null): MediaDetail? {
        val slug = dto.slug.ifBlank { dto.id }
        val title = cleanTitle(dto.title, slug)
        if (title.isEmpty() || slug.isBlank()) return null
        val type = dto.type.toMediaType()
        val effectiveProvider = dto.provider?.takeIf { it.isNotBlank() } ?: fallbackProvider

        return MediaDetail(
            id = PeliapiIds.media(type, slug, effectiveProvider),
            title = title,
            posterUrl = dto.poster?.takeIf { it.isNotBlank() },
            backdropUrl = (dto.backdropUrl ?: dto.backdrop)?.takeIf { it.isNotBlank() },
            trailerUrl = (dto.trailerUrl ?: dto.trailer)?.takeIf { it.isNotBlank() },
            overview = (dto.synopsis?.takeIf { it.isNotBlank() } ?: dto.overview?.takeIf { it.isNotBlank() })?.let(::decodeHtmlEntities),
            rating = dto.rating?.toDoubleOrNull(),
            year = releaseYear(dto.year, dto.title),
            durationMinutes = dto.durationMinutes ?: dto.runtime,
            certification = dto.certification?.takeIf { it.isNotBlank() }?.let(::decodeHtmlEntities),
            studio = dto.studio?.takeIf { it.isNotBlank() }?.let(::decodeHtmlEntities),
            type = type,
            genres = dto.genres.map { decodeHtmlEntities(it.name) }.filter { it.isNotBlank() },
            seasons = normalizedSeasons(dto.seasons.orEmpty(), type, slug, effectiveProvider),
            cast = dto.cast.map(::decodeHtmlEntities).filter { it.isNotBlank() },
            directors = dto.directors.map(::decodeHtmlEntities).filter { it.isNotBlank() },
            relatedTitles = dto.related.mapNotNull { rel ->
                val relTitle = cleanTitle(rel.title)
                val relSlug = rel.slug.ifBlank { rel.id }
                if (relTitle.isEmpty() || relSlug.isBlank()) return@mapNotNull null
                val relType = rel.type.toMediaType()
                RelatedTitle(
                    id = PeliapiIds.media(relType, relSlug, rel.provider ?: effectiveProvider),
                    title = relTitle,
                    posterUrl = rel.poster?.takeIf { it.isNotBlank() },
                    year = rel.year,
                    relationLabel = rel.relationLabel?.takeIf { it.isNotBlank() },
                    type = relType,
                )
            },
            providerId = PeliapiProvider.PROVIDER_ID,
        )
    }

    fun streams(dto: PreflightDto, contentType: MediaType? = null): List<StreamSource> = dto.servers.mapNotNull { server ->
        // En anime la etiqueta del proveedor puede decir "Latino" aunque el enlace sea subtitulado.
        val cleanLang = normalizeAudioLabel(server.language)
            ?.takeUnless { contentType == MediaType.ANIME }
        val label = listOfNotNull(
            cleanLang,
            server.quality?.takeIf { it.isNotBlank() },
            null,
        ).distinct().take(2).joinToString(" · ").ifBlank { null }
        val subs = server.subtitles.mapNotNull { sub ->
            val subUrl = sub.url.trim()
            if (subUrl.startsWith("http://") || subUrl.startsWith("https://")) {
                SubtitleSpec(
                    url = subUrl,
                    language = sub.language ?: "es",
                    label = sub.label ?: "Español",
                )
            } else {
                null
            }
        }
        directStream(
            url = server.directUrl,
            quality = label,
            language = cleanLang,
            subtitles = subs,
            headers = server.headers,
        )
    }

    internal fun normalizeAudioLabel(raw: String?): String? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lower = text.lowercase()
        return when {
            lower.contains("latino") || lower.contains("mexico") || lower.contains("méxico") || lower == "lat" -> "Latino"
            lower.contains("castellano") || lower.contains("españa") -> "Castellano"
            lower.contains("sub") -> "Subtitulado"
            lower.contains("ingl") || lower == "en" || lower == "eng" -> "Inglés"
            lower.contains("jap") || lower == "ja" || lower == "jpn" -> "Japonés"
            lower == "español" || lower == "espanol" || lower == "es" -> "Latino"
            else -> text
        }
    }

    fun directStream(
        url: String?,
        quality: String? = null,
        language: String? = null,
        subtitles: List<SubtitleSpec> = emptyList(),
        headers: Map<String, String> = emptyMap(),
    ): StreamSource? {
        val direct = url?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: return null
        val format = formatOf(direct)
        if (format == StreamFormat.UNKNOWN) return null
        return StreamSource(
            url = direct,
            quality = quality?.takeIf { it.isNotBlank() },
            format = format,
            language = language,
            subtitles = subtitles,
            headers = headers,
        )
    }

    private fun normalizedSeasons(dtos: List<SeasonDto>, type: MediaType, slug: String, provider: String?): List<Season> =
        dtos.flatMap { parent ->
            if (parent.episodes.isEmpty()) listOf(parent) else parent.episodes
                .groupBy { it.season?.takeIf { number -> number >= 0 } ?: parent.effectiveNumber }
                .map { (number, episodes) ->
                    parent.copy(number = number, season = number, episodes = episodes,
                        name = parent.name.takeIf { number == parent.effectiveNumber })
                }
        }.sortedBy { it.part }.map { season(it, type, slug, provider) }.groupBy { it.number }.map { (_, parts) ->
            // Map before grouping: each part keeps the provider's own slug and local episode number.
            val episodes = parts.flatMap { it.episodes }.distinctBy { it.id.substringBefore('#') }
            val overlappingParts = episodes.groupBy { it.number }.any { it.value.size > 1 }
            parts.first().copy(episodes = if (overlappingParts) episodes.mapIndexed { index, episode ->
                episode.copy(number = index + 1)
            } else episodes.sortedBy { it.number })
        }.sortedBy { it.number }

    internal fun releaseYear(raw: String?, title: String): Int? {
        val explicit = raw?.let { Regex("\\b(?:18[789]\\d|19\\d{2}|20\\d{2}|2100)\\b").find(it)?.value?.toIntOrNull() }
        return explicit ?: Regex("\\(((?:18[789]\\d|19\\d{2}|20\\d{2}|2100))\\)\\s*$").find(title)?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun season(
        dto: SeasonDto,
        type: MediaType,
        slug: String,
        provider: String?,
    ): Season {
        val seasonNum = dto.effectiveNumber
        val seenIds = HashSet<String>(dto.episodes.size)
        val mappedEpisodes = dto.episodes.mapIndexed { idx, episode ->
            val epNum = episode.effectiveNumber.takeIf { it > 0 } ?: (idx + 1)
            val baseId = PeliapiIds.episode(type, dto.slug?.takeIf { it.isNotBlank() } ?: slug, seasonNum, epNum, dto.provider ?: provider)
            val uniqueId = if (seenIds.add(baseId)) baseId else "$baseId#$idx"
            Episode(
                id = uniqueId,
                number = epNum,
                season = seasonNum,
                title = episode.title?.takeIf { it.isNotBlank() } ?: "Episodio $epNum",
                thumbnailUrl = (episode.thumbnailUrl ?: episode.thumbnail ?: episode.image)?.takeIf { it.isNotBlank() },
                durationMinutes = (episode.durationMinutes ?: episode.runtime)?.takeIf { it in 1..600 },
                overview = episode.synopsis?.takeIf { it.isNotBlank() },
            )
        }
        return Season(
            number = seasonNum,
            name = dto.name?.takeIf { it.isNotBlank() } ?: "Temporada $seasonNum",
            episodes = mappedEpisodes,
        )
    }

    private fun formatOf(url: String): StreamFormat {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.contains("m3u8") -> StreamFormat.HLS
            path.endsWith(".mp4") || path.contains(".mp4") -> StreamFormat.MP4
            path.endsWith(".mpd") || path.contains(".mpd") -> StreamFormat.DASH
            else -> StreamFormat.UNKNOWN
        }
    }
}
