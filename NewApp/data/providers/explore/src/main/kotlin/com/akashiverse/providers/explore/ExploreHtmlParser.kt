package com.akashiverse.providers.explore

import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Parser ligero multi-proveedor basado en los selectores y APIs JSON verificados de
 * XVideos, XNXX y Eporner. Extrae tarjetas, metadatos, videos relacionados y URLs directas
 * `.m3u8` / `.mp4` para reproducción nativa en Media3.
 */
internal object ExploreHtmlParser {

    internal const val BASE_URL = "https://www.xvideos.es"
    private const val EPORNER_BASE_URL = "https://www.eporner.com"

    private val jsonParser = Json { ignoreUnknownKeys = true }

    private val CARD_START_REGEX = Regex(
        """<div\b[^>]*class="[^"]*\bthumb-block\b[^"]*"[^>]*>""",
        RegexOption.IGNORE_CASE,
    )

    private val XV_HREF_REGEX = Regex("""href="(/video\.[^"]+)"""")
    private val XN_HREF_REGEX = Regex("""href="(/video-[^"]+)"""")

    private val TITLE_P_ATTR_REGEX = Regex(
        """<p\s+class="title"[^>]*>.*?<a[^>]*\btitle="([^"]+)"""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val TITLE_A_CLASS_REGEX = Regex(
        """<a[^>]*\bclass="[^"]*\btitle\b[^"]*"[^>]*\btitle="([^"]+)"""",
        RegexOption.IGNORE_CASE,
    )
    private val TITLE_VIDEO_A_REGEX = Regex(
        """<a[^>]+href="/video[^"]+"[^>]*\btitle="([^"]+)"""",
        RegexOption.IGNORE_CASE,
    )
    private val IMG_ALT_REGEX = Regex("""<img\b[^>]*\balt="([^"]+)"""", RegexOption.IGNORE_CASE)

    private val IMG_TAG_REGEX = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val DATA_SRC_REGEX = Regex("""data-src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val DATA_LAZY_SRC_REGEX = Regex("""data-lazy-src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val DATA_VIDEOPREVIEW_REGEX = Regex("""data-videopreview=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val SRC_REGEX = Regex("""(?<![a-zA-Z0-9_-])src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val DURATION_SPAN_REGEX = Regex("""<span\s+class="duration"[^>]*>([^<]+)</span>""")
    private val DURATION_META_REGEX = Regex("""\b(\d{1,3}\s*(?:min|h(?:\s*\d+\s*min)?))\b""", RegexOption.IGNORE_CASE)
    private val RATING_PCT_REGEX = Regex("""\b(\d{2,3})%""")

    private val HLS_REGEX = Regex("""html5player\.setVideoHLS\(['"]([^'"]+)['"]\)""")
    private val MP4_HIGH_REGEX = Regex("""html5player\.setVideoUrlHigh\(['"]([^'"]+)['"]\)""")
    private val MP4_LOW_REGEX = Regex("""html5player\.setVideoUrlLow\(['"]([^'"]+)['"]\)""")
    private val SOURCE_TAG_REGEX = Regex(
        """<source[^>]+src=["'](https?://[^"']+\.(?:m3u8|mp4)[^"']*)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val DIRECT_M3U8_REGEX = Regex(
        """https?://[^\s"'<>\\),;}\]]+\.m3u8(?:\?[^\s"'<>\\),;}\]]*)?""",
        RegexOption.IGNORE_CASE,
    )

    private val JS_TITLE_REGEX = Regex("""html5player\.setVideoTitle\(['"]([^'"]+)['"]\)""")
    private val OG_TITLE_REGEX = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""")
    private val JS_THUMB_REGEX = Regex("""html5player\.setThumbUrl\(['"]([^'"]+)['"]\)""")
    private val OG_IMAGE_REGEX = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
    private val OG_DURATION_REGEX = Regex("""<meta\s+property="og:duration"\s+content="(\d+)"""")
    private val KEYWORD_TAG_REGEX = Regex("""class="[^"]*\bis-keyword\b[^"]*"[^>]*>([^<]+)<""")
    private val MODEL_TAG_REGEX = Regex("""class="[^"]*\bis-pornstar\b[^"]*"[^>]*>([^<]+)<""")
    private val VIDEO_RELATED_REGEX = Regex("""var\s+video_related\s*=\s*(\[[\s\S]*?\]);""")
    private val EPORNER_DLOAD_REGEX = Regex("""href="(/dload/[^"]+\.mp4)"([^>]*)>([^<]*)<""", RegexOption.IGNORE_CASE)
    private val RES_REGEX = Regex("""/(2160|1440|1080|720|480|360|240)/""")
    private val JAV_ES_PLAYER_M3U8_REGEX = Regex(
        """https?://[^\s"'<>\\&]+\.m3u8(?:\?[^\s"'<>\\&]*)?""",
        RegexOption.IGNORE_CASE,
    )
    private val JAV_ES_CAT_REGEX = Regex(
        """<a[^>]+rel="category tag"[^>]*>([^<]+)<""",
        RegexOption.IGNORE_CASE,
    )
    private val JAV_ES_TAG_REGEX = Regex(
        """<a[^>]+rel="tag"[^>]*>([^<]+)<""",
        RegexOption.IGNORE_CASE,
    )

    // Selectores verificados en vivo sobre https://es.pornhub.com/
    private val PH_CARD_START_REGEX = Regex(
        """<li\b[^>]*class="[^"]*\bpcVideoListItem\b[^"]*"[^>]*>""",
        RegexOption.IGNORE_CASE,
    )
    private val PH_VKEY_REGEX = Regex("""(?:data-video-vkey=|view_video\.php\?viewkey=)([a-zA-Z0-9_-]+)""")
    private val PH_TITLE_REGEX = Regex(
        """<a[^>]+href="/view_video\.php\?viewkey=[^"]+"[^>]*\btitle="([^"]+)"""",
        RegexOption.IGNORE_CASE,
    )
    private val PH_DATA_IMAGE_REGEX = Regex("""data-image=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val PH_MEDIABOOK_REGEX = Regex("""data-mediabook=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val PH_DURATION_REGEX = Regex("""<var\s+class="duration"[^>]*>([^<]+)</var>""", RegexOption.IGNORE_CASE)
    private val PH_RATING_REGEX = Regex("""<div\s+class="value"[^>]*>\s*(\d{1,3})%\s*</div>""", RegexOption.IGNORE_CASE)
    private val PH_FLASHVARS_REGEX = Regex("""var\s+flashvars_\d+\s*=\s*(\{[\s\S]*?\});""")
    private val PH_CATEGORY_REGEX = Regex("""href="/video\?c=\d+"[^>]*>([^<]+)<""", RegexOption.IGNORE_CASE)
    private val PH_STAR_REGEX = Regex("""class="[^"]*\bpstar-list-btn\b[^"]*"[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)

    private val NAMED_ENTITIES = mapOf(
        "&amp;" to "&",
        "&quot;" to "\"",
        "&#039;" to "'",
        "&#39;" to "'",
        "&apos;" to "'",
        "&lt;" to "<",
        "&gt;" to ">",
        "&nbsp;" to " ",
        "&aacute;" to "á",
        "&eacute;" to "é",
        "&iacute;" to "í",
        "&oacute;" to "ó",
        "&uacute;" to "ú",
        "&ntilde;" to "ñ",
        "&uuml;" to "ü",
        "&Aacute;" to "Á",
        "&Eacute;" to "É",
        "&Iacute;" to "Í",
        "&Oacute;" to "Ó",
        "&Uacute;" to "Ú",
        "&Ntilde;" to "Ñ",
        "&iexcl;" to "¡",
        "&iquest;" to "¿",
        "&laquo;" to "«",
        "&raquo;" to "»",
    )
    private val DEC_ENTITY_REGEX = Regex("""&#(\d+);""")
    private val HEX_ENTITY_REGEX = Regex("""&#x([0-9a-fA-F]+);""")

    fun parseListing(
        html: String,
        source: ExploreSource = ExploreSource.XVIDEOS,
    ): List<MediaItem> {
        val starts = CARD_START_REGEX.findAll(html).map { it.range.first }.toList()
        if (starts.isEmpty()) return emptyList()
        val hrefRegex = if (source == ExploreSource.XNXX) XN_HREF_REGEX else XV_HREF_REGEX
        val seen = HashSet<String>()
        val items = ArrayList<MediaItem>(starts.size)
        for (i in starts.indices) {
            val from = starts[i]
            val to = if (i + 1 < starts.size) starts[i + 1] else minOf(html.length, from + 6000)
            val block = html.substring(from, to)
            val href = hrefRegex.find(block)?.groupValues?.get(1) ?: continue
            val id = ExploreIds.encode(href, source)
            if (!seen.add(id)) continue
            val rawTitle = TITLE_P_ATTR_REGEX.find(block)?.groupValues?.get(1)
                ?: TITLE_A_CLASS_REGEX.find(block)?.groupValues?.get(1)
                ?: TITLE_VIDEO_A_REGEX.find(block)?.groupValues?.get(1)
                ?: IMG_ALT_REGEX.find(block)?.groupValues?.get(1)
                ?: continue
            val thumb = extractThumbUrl(block)
            val previewUrl = DATA_VIDEOPREVIEW_REGEX.find(block)?.groupValues?.get(1)
                ?.takeIf(::isHttpUrl)
                ?: derivePreviewMp4FromThumb(thumb)
            val duration = DURATION_SPAN_REGEX.find(block)?.groupValues?.get(1)?.trim()
                ?: DURATION_META_REGEX.find(block)?.groupValues?.get(1)?.trim()
            val rating = RATING_PCT_REGEX.find(block)?.groupValues?.get(1)?.toIntOrNull()
                ?.takeIf { it in 1..100 }
                ?.let { (it / 10.0).coerceIn(0.0, 10.0) }
            items += MediaItem(
                id = id,
                title = unescapeHtml(rawTitle).trim(),
                type = MediaType.MOVIE,
                posterUrl = thumb,
                backdropUrl = thumb,
                previewUrl = previewUrl,
                rating = rating,
                overview = duration,
                providerId = source.providerId,
            )
        }
        return items
    }

    fun parseDetail(
        mediaId: String,
        html: String,
        source: ExploreSource = ExploreSource.XVIDEOS,
    ): MediaDetail {
        val rawTitle = JS_TITLE_REGEX.find(html)?.groupValues?.get(1)
            ?: OG_TITLE_REGEX.find(html)?.groupValues?.get(1)
            ?: "Video"
        val poster = JS_THUMB_REGEX.find(html)?.groupValues?.get(1)
            ?: OG_IMAGE_REGEX.find(html)?.groupValues?.get(1)
        val durationSec = OG_DURATION_REGEX.find(html)?.groupValues?.get(1)?.toIntOrNull()
        val durationLabel = durationSec?.let { formatDuration(it) }
        val genres = KEYWORD_TAG_REGEX.findAll(html)
            .map { unescapeHtml(it.groupValues[1]).trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(12)
            .toList()
        val cast = MODEL_TAG_REGEX.findAll(html)
            .map { unescapeHtml(it.groupValues[1]).trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)
            .toList()
        val directPreview = MP4_LOW_REGEX.find(html)?.groupValues?.get(1)?.takeIf(::isHttpUrl)
            ?: MP4_HIGH_REGEX.find(html)?.groupValues?.get(1)?.takeIf(::isHttpUrl)
            ?: HLS_REGEX.find(html)?.groupValues?.get(1)?.takeIf(::isHttpUrl)
            ?: derivePreviewMp4FromThumb(poster)

        return MediaDetail(
            id = mediaId,
            title = unescapeHtml(rawTitle).trim(),
            type = MediaType.MOVIE,
            overview = durationLabel?.let { "Duración: $it" },
            posterUrl = poster,
            backdropUrl = poster,
            trailerUrl = directPreview,
            genres = genres,
            cast = cast,
            providerId = source.providerId,
        )
    }

    fun parseRelatedFromHtml(
        html: String,
        source: ExploreSource,
    ): List<MediaItem> {
        val rawArray = VIDEO_RELATED_REGEX.find(html)?.groupValues?.get(1) ?: return emptyList()
        val array = runCatching { jsonParser.parseToJsonElement(rawArray).jsonArray }.getOrNull()
            ?: return emptyList()
        val seen = HashSet<String>()
        return array.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val path = obj["u"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (path.isBlank()) return@mapNotNull null
            val encodedId = ExploreIds.encode(path, source)
            if (!seen.add(encodedId)) return@mapNotNull null
            val rawTitle = obj["tf"]?.jsonPrimitive?.contentOrNull
                ?: obj["t"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val cleanTitle = unescapeHtml(rawTitle).trim()
            if (cleanTitle.isBlank()) return@mapNotNull null
            val thumb = sequenceOf("i", "il", "if")
                .mapNotNull { key -> obj[key]?.jsonPrimitive?.contentOrNull }
                .firstOrNull(::isValidThumbUrl)
            val duration = obj["d"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
            val rating = obj["r"]?.jsonPrimitive?.contentOrNull
                ?.replace("%", "")
                ?.trim()
                ?.toIntOrNull()
                ?.takeIf { it in 1..100 }
                ?.let { (it / 10.0).coerceIn(0.0, 10.0) }
            MediaItem(
                id = encodedId,
                title = cleanTitle,
                type = MediaType.MOVIE,
                posterUrl = thumb,
                rating = rating,
                overview = duration,
                providerId = source.providerId,
            )
        }
    }

    fun parseEpornerListingJson(jsonText: String): List<MediaItem> {
        val root = runCatching { jsonParser.parseToJsonElement(jsonText).jsonObject }.getOrNull()
            ?: return emptyList()
        val videos = root["videos"] as? JsonArray ?: return emptyList()
        val seen = HashSet<String>()
        return videos.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            parseEpornerVideoObject(obj)?.takeIf { seen.add(it.id) }
        }
    }

    fun parseEpornerDetailJson(
        mediaId: String,
        jsonText: String,
    ): MediaDetail? {
        val obj = runCatching { jsonParser.parseToJsonElement(jsonText).jsonObject }.getOrNull()
            ?: return null
        val title = obj["title"]?.jsonPrimitive?.contentOrNull?.let(::unescapeHtml)?.trim()
            ?.takeIf { it.isNotBlank() } ?: return null
        val thumb = (obj["default_thumb"] as? JsonObject)
            ?.get("src")?.jsonPrimitive?.contentOrNull
            ?.takeIf(::isValidThumbUrl)
        val lengthMin = obj["length_min"]?.jsonPrimitive?.contentOrNull?.trim()
        val rate = obj["rate"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            ?.let { (it * 2.0).coerceIn(0.0, 10.0) }
        val year = obj["added"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
        val genres = obj["keywords"]?.jsonPrimitive?.contentOrNull
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(12)
            .orEmpty()
        return MediaDetail(
            id = mediaId,
            title = title,
            type = MediaType.MOVIE,
            overview = lengthMin?.takeIf { it.isNotBlank() }?.let { "Duración: $it" },
            posterUrl = thumb,
            backdropUrl = thumb,
            rating = rate,
            year = year,
            genres = genres,
            providerId = ExploreSource.EPORNER.providerId,
        )
    }

    fun parseEpornerUrlFromDetailJson(jsonText: String): String? {
        val obj = runCatching { jsonParser.parseToJsonElement(jsonText).jsonObject }.getOrNull()
            ?: return null
        return obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf(::isHttpUrl)
    }

    fun parseEpornerStreams(
        html: String,
        refererUrl: String = EPORNER_BASE_URL,
    ): List<StreamSource> {
        val headers = mapOf(
            "Referer" to refererUrl,
            "User-Agent" to ExploreProvider.USER_AGENT,
        )
        data class Candidate(val url: String, val height: Int, val isAv1: Boolean)

        val seen = HashSet<String>()
        val candidates = mutableListOf<Candidate>()
        EPORNER_DLOAD_REGEX.findAll(html).forEach { match ->
            val relPath = match.groupValues[1].trim()
            val fullUrl = detailUrl(relPath, EPORNER_BASE_URL)
            if (!seen.add(fullUrl)) return@forEach
            val height = RES_REGEX.find(relPath)?.groupValues?.get(1)?.toIntOrNull() ?: 360
            val isAv1 = relPath.contains("-av1", ignoreCase = true) ||
                match.groupValues[3].contains("av1", ignoreCase = true)
            candidates += Candidate(url = fullUrl, height = height, isAv1 = isAv1)
        }

        val preferredOrder = mapOf(
            2160 to 0,
            1440 to 1,
            1080 to 2,
            720 to 3,
            480 to 4,
            360 to 5,
            240 to 6,
        )

        return candidates
            .sortedWith(
                compareBy<Candidate> { if (it.isAv1) 1 else 0 }
                    .thenBy { preferredOrder[it.height] ?: 99 },
            )
            .map { c ->
                val qualityLabel = if (c.isAv1) "${c.height}p AV1 (MP4)" else "${c.height}p (MP4)"
                StreamSource(
                    url = c.url,
                    quality = qualityLabel,
                    format = StreamFormat.MP4,
                    headers = headers,
                )
            }
    }

    private fun parseEpornerVideoObject(obj: JsonObject): MediaItem? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val videoUrl = obj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val rawTitle = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (id.isBlank() || videoUrl.isBlank() || rawTitle.isBlank()) return null
        val thumb = (obj["default_thumb"] as? JsonObject)
            ?.get("src")?.jsonPrimitive?.contentOrNull
            ?.takeIf(::isValidThumbUrl)
        val duration = obj["length_min"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
        val rating = obj["rate"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            ?.let { (it * 2.0).coerceIn(0.0, 10.0) }
        val year = obj["added"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()
        return MediaItem(
            id = ExploreIds.encode("$id|$videoUrl", ExploreSource.EPORNER),
            title = unescapeHtml(rawTitle).trim(),
            type = MediaType.MOVIE,
            posterUrl = thumb,
            backdropUrl = thumb,
            year = year,
            rating = rating,
            overview = duration,
            providerId = ExploreSource.EPORNER.providerId,
        )
    }

    fun parsePornhubListing(html: String): List<MediaItem> {
        val starts = PH_CARD_START_REGEX.findAll(html).map { it.range.first }.toList()
        if (starts.isEmpty()) return emptyList()
        val seen = HashSet<String>()
        val items = ArrayList<MediaItem>(starts.size)
        for (i in starts.indices) {
            val from = starts[i]
            val to = if (i + 1 < starts.size) starts[i + 1] else minOf(html.length, from + 6500)
            val block = html.substring(from, to)
            val vkey = PH_VKEY_REGEX.find(block)?.groupValues?.get(1)?.trim().orEmpty()
            if (vkey.isBlank()) continue
            val id = ExploreIds.encode("/view_video.php?viewkey=$vkey", ExploreSource.PORNHUB)
            if (!seen.add(id)) continue
            val rawTitle = PH_TITLE_REGEX.find(block)?.groupValues?.get(1)
                ?: IMG_ALT_REGEX.find(block)?.groupValues?.get(1)
                ?: continue
            val thumb = PH_DATA_IMAGE_REGEX.find(block)?.groupValues?.get(1)?.takeIf(::isValidThumbUrl)
                ?: extractThumbUrl(block)
            val preview = PH_MEDIABOOK_REGEX.find(block)?.groupValues?.get(1)?.takeIf(::isHttpUrl)
            val duration = PH_DURATION_REGEX.find(block)?.groupValues?.get(1)?.trim()
            val rating = PH_RATING_REGEX.find(block)?.groupValues?.get(1)?.toIntOrNull()
                ?.takeIf { it in 1..100 }
                ?.let { (it / 10.0).coerceIn(0.0, 10.0) }
            items += MediaItem(
                id = id,
                title = unescapeHtml(rawTitle).trim(),
                type = MediaType.MOVIE,
                posterUrl = thumb,
                backdropUrl = thumb,
                previewUrl = preview,
                rating = rating,
                overview = duration,
                providerId = ExploreSource.PORNHUB.providerId,
            )
        }
        return items
    }

    fun parsePornhubDetail(
        mediaId: String,
        html: String,
    ): MediaDetail {
        val fvObj = parsePornhubFlashvars(html)
        val rawTitle = fvObj?.get("video_title")?.jsonPrimitive?.contentOrNull
            ?: OG_TITLE_REGEX.find(html)?.groupValues?.get(1)
            ?: "Video"
        val thumb = fvObj?.get("image_url")?.jsonPrimitive?.contentOrNull?.takeIf(::isValidThumbUrl)
            ?: OG_IMAGE_REGEX.find(html)?.groupValues?.get(1)?.takeIf(::isValidThumbUrl)
        val durationSec = fvObj?.get("video_duration")?.jsonPrimitive?.contentOrNull?.toIntOrNull()
        val durationLabel = durationSec?.let(::formatDuration)
        val genres = PH_CATEGORY_REGEX.findAll(html)
            .map { unescapeHtml(it.groupValues[1]).trim() }
            .filter { it.length in 2..36 && !it.contains("Audio", ignoreCase = true) }
            .distinct()
            .take(12)
            .toList()
        val cast = PH_STAR_REGEX.findAll(html)
            .map { unescapeHtml(it.groupValues[1].replace(Regex("<[^>]+>"), "")).trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)
            .toList()
        val directStreams = parsePornhubStreams(html, refererUrl = "https://es.pornhub.com/")
        val preview = directStreams.firstOrNull()?.url

        return MediaDetail(
            id = mediaId,
            title = unescapeHtml(rawTitle).trim(),
            type = MediaType.MOVIE,
            overview = durationLabel?.let { "Duración: $it" },
            posterUrl = thumb,
            backdropUrl = thumb,
            trailerUrl = preview,
            genres = genres,
            cast = cast,
            providerId = ExploreSource.PORNHUB.providerId,
        )
    }

    fun parsePornhubGetMediaUrls(html: String): List<String> {
        val fvObj = parsePornhubFlashvars(html) ?: return emptyList()
        val defs = fvObj["mediaDefinitions"] as? JsonArray ?: return emptyList()
        return defs.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val url = obj["videoUrl"]?.jsonPrimitive?.contentOrNull?.let(::unescapeStreamUrl)
                ?: return@mapNotNull null
            if (isHttpUrl(url) && url.contains("/video/get_media", ignoreCase = true)) url else null
        }.distinct()
    }

    fun parsePornhubGetMediaJson(
        jsonText: String,
        refererUrl: String = "https://es.pornhub.com/",
    ): List<StreamSource> {
        val arr = runCatching { jsonParser.parseToJsonElement(jsonText).jsonArray }.getOrNull()
            ?: return emptyList()
        return parsePornhubMediaArray(arr, refererUrl)
    }

    fun parsePornhubStreams(
        html: String,
        refererUrl: String = "https://es.pornhub.com/",
    ): List<StreamSource> {
        val fvObj = parsePornhubFlashvars(html) ?: return emptyList()
        val defs = fvObj["mediaDefinitions"] as? JsonArray ?: return emptyList()
        return parsePornhubMediaArray(defs, refererUrl)
    }

    private fun parsePornhubMediaArray(
        defs: JsonArray,
        refererUrl: String,
    ): List<StreamSource> {
        val headers = mapOf(
            "Referer" to refererUrl,
            "Origin" to "https://es.pornhub.com",
            "User-Agent" to ExploreProvider.USER_AGENT,
        )
        data class Candidate(val url: String, val height: Int, val format: StreamFormat)

        val seen = HashSet<String>()
        val candidates = mutableListOf<Candidate>()
        for (el in defs) {
            val obj = el as? JsonObject ?: continue
            val rawUrl = obj["videoUrl"]?.jsonPrimitive?.contentOrNull?.let(::unescapeStreamUrl)
                ?.takeIf(::isHttpUrl) ?: continue
            if (rawUrl.contains("/video/get_media", ignoreCase = true)) continue
            if (!seen.add(rawUrl)) continue

            val fmtRaw = obj["format"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
            val format = if (fmtRaw == "hls" || rawUrl.contains(".m3u8", ignoreCase = true)) {
                StreamFormat.HLS
            } else {
                StreamFormat.MP4
            }
            val heightFromField = obj["height"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                ?: obj["quality"]?.let { qEl ->
                    runCatching { qEl.jsonPrimitive.contentOrNull?.toIntOrNull() }.getOrNull()
                }
                ?: Regex("""(\d{3,4})P_""", RegexOption.IGNORE_CASE).find(rawUrl)?.groupValues?.get(1)?.toIntOrNull()
                ?: 720
            candidates += Candidate(url = rawUrl, height = heightFromField, format = format)
        }

        // Siempre la máxima calidad primero (2160p/4K > 1440p > 1080p > 720p > 480p > 240p), priorizando HLS en empate
        return candidates
            .sortedWith(
                compareByDescending<Candidate> { it.height }
                    .thenBy { if (it.format == StreamFormat.HLS) 0 else 1 },
            )
            .map { c ->
                val fmtTag = if (c.format == StreamFormat.HLS) "HLS" else "MP4"
                val qualityLabel = if (c.height >= 2160) "4K (${c.height}p $fmtTag)" else "${c.height}p ($fmtTag)"
                StreamSource(
                    url = c.url,
                    quality = qualityLabel,
                    format = c.format,
                    headers = headers,
                )
            }
    }

    private fun parsePornhubFlashvars(html: String): JsonObject? {
        val raw = PH_FLASHVARS_REGEX.find(html)?.groupValues?.get(1) ?: return null
        return runCatching { jsonParser.parseToJsonElement(raw).jsonObject }.getOrNull()
    }

    /** Parsea el listado JSON WP REST de javenspanish.com (`_embed`). */
    fun parseJavEsListingJson(jsonText: String): List<MediaItem> {
        val arr = runCatching { jsonParser.parseToJsonElement(jsonText).jsonArray }.getOrNull()
            ?: return emptyList()
        val seen = HashSet<String>()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val link = obj["link"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(::isHttpUrl)
                ?: return@mapNotNull null
            val rawTitle = (obj["title"] as? JsonObject)?.get("rendered")?.jsonPrimitive?.contentOrNull
                ?.let(::unescapeHtml)?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val id = ExploreIds.encode(link, ExploreSource.JAV_ES)
            if (!seen.add(id)) return@mapNotNull null

            val embedded = obj["_embedded"] as? JsonObject
            val featured = (embedded?.get("wp:featuredmedia") as? JsonArray)
                ?.firstOrNull()?.let { it as? JsonObject }
                ?.get("source_url")?.jsonPrimitive?.contentOrNull
                ?.takeIf(::isValidThumbUrl)
            val yoastThumb = ((obj["yoast_head_json"] as? JsonObject)?.get("og_image") as? JsonArray)
                ?.firstOrNull()?.let { it as? JsonObject }
                ?.get("url")?.jsonPrimitive?.contentOrNull
                ?.takeIf(::isValidThumbUrl)
            val thumb = featured ?: yoastThumb

            val terms = (embedded?.get("wp:term") as? JsonArray)
                ?.flatMap { group -> (group as? JsonArray).orEmpty() }
                ?.mapNotNull { t -> (t as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull?.let(::unescapeHtml)?.trim() }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.take(3)
                .orEmpty()
            val year = obj["date"]?.jsonPrimitive?.contentOrNull?.take(4)?.toIntOrNull()

            MediaItem(
                id = id,
                title = rawTitle,
                type = MediaType.MOVIE,
                posterUrl = thumb,
                backdropUrl = thumb,
                year = year,
                overview = terms.joinToString(" · ").ifBlank { "JAV Sub. Español" },
                providerId = ExploreSource.JAV_ES.providerId,
            )
        }
    }

    /** Parsea ficha de detalle HTML de javenspanish.com incluyendo stream nativo HLS. */
    fun parseJavEsDetail(mediaId: String, html: String, pageUrl: String = "https://javenspanish.com/"): MediaDetail {
        val rawTitle = OG_TITLE_REGEX.find(html)?.groupValues?.get(1)
            ?: Regex("""<h1[^>]*>([^<]+)</h1>""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
            ?: "Video JAV"
        val thumb = OG_IMAGE_REGEX.find(html)?.groupValues?.get(1)?.takeIf(::isValidThumbUrl)
        val genres = JAV_ES_CAT_REGEX.findAll(html)
            .map { unescapeHtml(it.groupValues[1]).trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
            .toList()
        val cast = JAV_ES_TAG_REGEX.findAll(html)
            .map { unescapeHtml(it.groupValues[1]).trim() }
            .filter { it.isNotBlank() && it !in genres }
            .distinct()
            .take(8)
            .toList()
        val directStreams = parseJavEsStreams(html, refererUrl = pageUrl)
        return MediaDetail(
            id = mediaId,
            title = unescapeHtml(rawTitle).replace(Regex("""\s*[–-]\s*JAV en Spanish.*$""", RegexOption.IGNORE_CASE), "").trim(),
            type = MediaType.MOVIE,
            overview = "JAV subtitulado en español",
            posterUrl = thumb,
            backdropUrl = thumb,
            trailerUrl = directStreams.firstOrNull()?.url,
            genres = genres,
            cast = cast,
            providerId = ExploreSource.JAV_ES.providerId,
        )
    }

    /** Extrae streams nativos HLS (`master.m3u8`) de javenspanish.com sin WebViews. */
    fun parseJavEsStreams(html: String, refererUrl: String = "https://javenspanish.com/"): List<StreamSource> {
        val headers = mapOf(
            "Referer" to refererUrl,
            "User-Agent" to ExploreProvider.USER_AGENT,
        )
        val unescaped = unescapeHtml(unescapeStreamUrl(html))
        val seen = HashSet<String>()
        val result = mutableListOf<StreamSource>()
        JAV_ES_PLAYER_M3U8_REGEX.findAll(unescaped).forEach { match ->
            var url = match.value.trim()
            if (url.contains("player.html?src=", ignoreCase = true)) {
                url = url.substringAfter("src=").substringBefore('&').trim()
            }
            if (!isHttpUrl(url) || !url.contains(".m3u8", ignoreCase = true)) return@forEach
            if (seen.add(url)) {
                result += StreamSource(
                    url = url,
                    quality = "HD (HLS)",
                    format = StreamFormat.HLS,
                    headers = headers,
                )
            }
        }
        return result
    }

    fun parseStreams(
        html: String,
        refererUrl: String = "$BASE_URL/",
    ): List<StreamSource> {
        val headers = mapOf(
            "Referer" to refererUrl,
            "User-Agent" to ExploreProvider.USER_AGENT,
        )

        val hlsUrls = mutableListOf<String>()
        val mp4HighUrls = mutableListOf<String>()
        val mp4LowUrls = mutableListOf<String>()

        HLS_REGEX.find(html)?.groupValues?.get(1)?.let(::unescapeStreamUrl)
            ?.takeIf(::isHttpUrl)
            ?.let(hlsUrls::add)
        MP4_HIGH_REGEX.find(html)?.groupValues?.get(1)?.let(::unescapeStreamUrl)
            ?.takeIf(::isHttpUrl)
            ?.let(mp4HighUrls::add)
        MP4_LOW_REGEX.find(html)?.groupValues?.get(1)?.let(::unescapeStreamUrl)
            ?.takeIf(::isHttpUrl)
            ?.let(mp4LowUrls::add)

        if (hlsUrls.isEmpty() && mp4HighUrls.isEmpty() && mp4LowUrls.isEmpty()) {
            SOURCE_TAG_REGEX.findAll(html).forEach { match ->
                val url = unescapeStreamUrl(match.groupValues[1])
                if (!isHttpUrl(url)) return@forEach
                if (url.contains(".m3u8", ignoreCase = true)) {
                    hlsUrls += url
                } else {
                    mp4HighUrls += url
                }
            }
            if (hlsUrls.isEmpty()) {
                DIRECT_M3U8_REGEX.findAll(unescapeStreamUrl(html)).forEach { match ->
                    val url = match.value.trim()
                    if (isHttpUrl(url)) {
                        hlsUrls += url
                    }
                }
            }
        }

        val seenUrls = HashSet<String>()
        val sources = mutableListOf<StreamSource>()

        fun addIfUnique(url: String, quality: String, format: StreamFormat) {
            if (seenUrls.add(url)) {
                sources += StreamSource(
                    url = url,
                    quality = quality,
                    format = format,
                    headers = headers,
                )
            }
        }

        hlsUrls.forEach { addIfUnique(it, "Auto (HLS)", StreamFormat.HLS) }
        mp4HighUrls.forEach { addIfUnique(it, "Alta (MP4)", StreamFormat.MP4) }
        mp4LowUrls.forEach { addIfUnique(it, "Baja (MP4)", StreamFormat.MP4) }

        return sources
    }

    fun detailUrl(path: String, baseUrl: String = BASE_URL): String =
        if (path.startsWith("http")) path else "${baseUrl.trimEnd('/')}/${path.trimStart('/')}"

    private fun extractThumbUrl(block: String): String? {
        val target = IMG_TAG_REGEX.find(block)?.value ?: block
        val candidates = sequenceOf(
            DATA_SRC_REGEX.find(target)?.groupValues?.get(1),
            DATA_LAZY_SRC_REGEX.find(target)?.groupValues?.get(1),
            SRC_REGEX.find(target)?.groupValues?.get(1),
        )
        return candidates
            .filterNotNull()
            .map { unescapeStreamUrl(it) }
            .firstOrNull(::isValidThumbUrl)
    }

    private fun derivePreviewMp4FromThumb(thumbUrl: String?): String? {
        val url = thumbUrl?.trim()?.takeIf(::isHttpUrl) ?: return null
        // En XVideos / XNXX: /videos/thumbs169lll/<dir>/<hash>.jpg -> /videos/videopreview/<dir>_169.mp4
        val match = Regex("""^(https?://[^/]+/videos)/thumbs169[a-z]*/(.+)/[^/]+\.(?:jpg|jpeg|webp)$""", RegexOption.IGNORE_CASE)
            .find(url) ?: return null
        return "${match.groupValues[1]}/videopreview/${match.groupValues[2]}_169.mp4"
    }

    private fun isValidThumbUrl(url: String): Boolean =
        isHttpUrl(url) &&
            !url.contains("blank.gif", ignoreCase = true) &&
            !url.startsWith("data:image/", ignoreCase = true)

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)

    private fun unescapeStreamUrl(raw: String): String =
        raw.trim()
            .replace("\\/", "/")
            .replace("\\u002F", "/")
            .replace("\\u002f", "/")

    private fun formatDuration(seconds: Int): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }

    internal fun unescapeHtml(text: String): String {
        var result = text
        NAMED_ENTITIES.forEach { (entity, replacement) ->
            if (result.contains(entity)) {
                result = result.replace(entity, replacement)
            }
        }
        result = DEC_ENTITY_REGEX.replace(result) { match ->
            match.groupValues[1].toIntOrNull()?.let { code ->
                if (code in 32..0x10FFFF) String(Character.toChars(code)) else match.value
            } ?: match.value
        }
        result = HEX_ENTITY_REGEX.replace(result) { match ->
            match.groupValues[1].toIntOrNull(16)?.let { code ->
                if (code in 32..0x10FFFF) String(Character.toChars(code)) else match.value
            } ?: match.value
        }
        return result
    }
}
