package com.akashiverse.providers.peliapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/** Acepta nÃºmeros que algunos proveedores entregan como string y otros como number. */
internal object FlexibleIntSerializer : KSerializer<Int> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "FlexibleInt",
        kotlinx.serialization.descriptors.PrimitiveKind.INT,
    )

    override fun deserialize(decoder: Decoder): Int {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement()
        if (element != null) {
            return element.contentOrNull()?.toIntOrNull()
                ?: element.contentOrNull()?.toDoubleOrNull()?.toInt()
                ?: 0
        }
        return decoder.decodeInt()
    }

    override fun serialize(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}

internal object FlexibleLongSerializer : KSerializer<Long> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "FlexibleLong",
        kotlinx.serialization.descriptors.PrimitiveKind.LONG,
    )

    override fun deserialize(decoder: Decoder): Long {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement()
        if (element != null) {
            return element.contentOrNull()?.toLongOrNull()
                ?: element.contentOrNull()?.toDoubleOrNull()?.toLong()
                ?: 0L
        }
        return decoder.decodeLong()
    }

    override fun serialize(encoder: Encoder, value: Long) = encoder.encodeLong(value)
}

internal object FlexibleYearSerializer : KSerializer<Int> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor("FlexibleYear", kotlinx.serialization.descriptors.PrimitiveKind.INT)
    override fun deserialize(decoder: Decoder): Int {
        val raw = (decoder as? JsonDecoder)?.decodeJsonElement()?.contentOrNull() ?: return decoder.decodeInt()
        return Regex("\\b(?:18[789]\\d|19\\d{2}|20\\d{2}|2100)\\b").find(raw)?.value?.toIntOrNull() ?: 0
    }
    override fun serialize(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}

internal object FlexibleStringSerializer : KSerializer<String> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "FlexibleString",
        kotlinx.serialization.descriptors.PrimitiveKind.STRING,
    )

    override fun deserialize(decoder: Decoder): String {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement()
        if (element != null) return element.contentOrNull().orEmpty()
        return decoder.decodeString()
    }

    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)
}

private fun JsonElement.contentOrNull(): String? =
    (this as? JsonPrimitive)
        ?.takeUnless { it.content == "null" && !it.isString }
        ?.content

/** Acepta tanto `{"name":"Acción","slug":"accion"}` como `"Acción"` directo. */
internal object FlexibleGenreSerializer : KSerializer<GenreDto> {
    override val descriptor = buildClassSerialDescriptor("FlexibleGenre")

    override fun deserialize(decoder: Decoder): GenreDto {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement()
        return when (element) {
            is JsonPrimitive -> GenreDto(name = element.contentOrNull().orEmpty())
            is JsonObject -> GenreDto(
                name = element["name"]?.contentOrNull()
                    ?: element["title"]?.contentOrNull()
                    ?: "",
                slug = element["slug"]?.contentOrNull(),
            )
            else -> GenreDto()
        }
    }

    override fun serialize(encoder: Encoder, value: GenreDto) {
        encoder.encodeString(value.name)
    }
}

/** Acepta listas de strings o de objetos `{name}` sin fallar ante elementos nulos. */
internal object FlexibleStringListSerializer : KSerializer<List<String>> {
    override val descriptor = buildClassSerialDescriptor("FlexibleStringList")

    override fun deserialize(decoder: Decoder): List<String> {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement()
        return when (element) {
            is JsonArray -> element.mapNotNull { item ->
                when (item) {
                    is JsonPrimitive -> item.contentOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                    is JsonObject -> (item["name"] ?: item["title"])?.contentOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                    else -> null
                }
            }
            is JsonPrimitive -> element.contentOrNull()
                ?.split(',')
                ?.map(String::trim)
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            else -> emptyList()
        }
    }

    override fun serialize(encoder: Encoder, value: List<String>) {
        encoder.encodeString(value.joinToString(", "))
    }
}

/** Envoltorio común de las respuestas de peliapi: { success, data, source }. */
@Serializable
data class ApiEnvelope<T>(
    val success: Boolean = false,
    val data: T? = null,
    val source: String? = null,
    val message: String? = null,
)

@Serializable
data class MediaItemDto(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val poster: String? = null,
    val backdrop: String? = null,
    val backdropUrl: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleStringSerializer::class)
    val rating: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleYearSerializer::class)
    val year: Int? = null,
    val type: String? = null,
    val url: String? = null,
    val provider: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val episodeNumber: Int? = null,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val seasonNumber: Int? = null,
)

@Serializable
data class CatalogDto(
    val items: List<MediaItemDto> = emptyList(),
    val page: Int = 1,
    @SerialName("hasNextPage") val hasNextPage: Boolean = false,
)

@Serializable(with = FlexibleGenreSerializer::class)
data class GenreDto(
    val name: String = "",
    val slug: String? = null,
)

@Serializable
data class EpisodeDto(
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val number: Int = 0,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val episode: Int? = null,
    val title: String? = null,
    val url: String? = null,
    val thumbnail: String? = null,
    val thumbnailUrl: String? = null,
    val image: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val season: Int? = null,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val durationMinutes: Int? = null,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val runtime: Int? = null,
    val synopsis: String? = null,
) {
    val effectiveNumber: Int
        get() = if (number > 0) number else (episode ?: 0)
}

@Serializable
data class SeasonDto(
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val part: Int = 1,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val number: Int = 1,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val season: Int? = null,
    val name: String? = null,
    val episodes: List<EpisodeDto> = emptyList(),
    val slug: String? = null,
    val provider: String? = null,
) {
    val effectiveNumber: Int
        get() = season ?: number
}

@Serializable
data class ServerDto(
    val name: String? = null,
    val server: String? = null,
    val language: String? = null,
    val quality: String? = null,
    @SerialName("embedUrl") val embedUrl: String? = null,
)

@Serializable
data class RelatedTitleDto(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val poster: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleYearSerializer::class)
    val year: Int? = null,
    val type: String? = null,
    val relationLabel: String? = null,
    val provider: String? = null,
)

@Serializable
data class InfoDto(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val synopsis: String? = null,
    val overview: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    @SerialName("backdropUrl") val backdropUrl: String? = null,
    val trailer: String? = null,
    @SerialName("trailerUrl") val trailerUrl: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleStringSerializer::class)
    val rating: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleStringSerializer::class)
    val year: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val durationMinutes: Int? = null,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val runtime: Int? = null,
    val certification: String? = null,
    val studio: String? = null,
    val type: String? = null,
    val provider: String? = null,
    val genres: List<GenreDto> = emptyList(),
    @kotlinx.serialization.Serializable(with = FlexibleStringListSerializer::class)
    val cast: List<String> = emptyList(),
    @kotlinx.serialization.Serializable(with = FlexibleStringListSerializer::class)
    val directors: List<String> = emptyList(),
    val related: List<RelatedTitleDto> = emptyList(),
    val servers: List<ServerDto>? = null,
    val seasons: List<SeasonDto>? = null,
)

@Serializable
data class ServersDto(
    val serieSlug: String? = null,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val season: Int = 1,
    @kotlinx.serialization.Serializable(with = FlexibleIntSerializer::class)
    val episode: Int = 1,
    val title: String? = null,
    val servers: List<ServerDto> = emptyList(),
)

@Serializable
data class ResolveDto(
    val embedUrl: String? = null,
    val directUrl: String? = null,
)

@Serializable
data class PreviewDto(
    val previewUrl: String? = null,
)

@Serializable
data class PreflightRequestDto(
    val slug: String? = null,
    val type: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val title: String? = null,
    val year: String? = null,
    val provider: String? = null,
    val servers: List<ServerDto>? = null,
)

@Serializable
data class PreflightSubtitleDto(
    val url: String = "",
    val language: String? = null,
    val label: String? = null,
)

@Serializable
data class PreflightServerDto(
    val name: String? = null,
    val language: String? = null,
    val quality: String? = null,
    val headers: Map<String, String> = emptyMap(),
    @SerialName("embedUrl") val embedUrl: String? = null,
    @SerialName("directUrl") val directUrl: String? = null,
    val subtitles: List<PreflightSubtitleDto> = emptyList(),
    @kotlinx.serialization.Serializable(with = FlexibleLongSerializer::class)
    val latencyMs: Long? = null,
)

@Serializable
data class PreflightDto(
    val servers: List<PreflightServerDto> = emptyList(),
    val checked: Int = 0,
    val working: Int = 0,
    val resolutionHandled: Boolean = false,
)

@Serializable
data class PeliapiTvChannelDto(
    val id: String = "",
    val name: String = "",
    val category: String? = null,
    val type: String? = null,
    val url: String? = null,
    val logo: String? = null,
    val headers: Map<String, String> = emptyMap(),
)

@Serializable
data class SportsOptionDto(
    val id: String = "",
    val label: String = "",
    val embedUrl: String? = null,
    val streamUrl: String? = null,
)

@Serializable
data class SportsEventDto(
    val id: String = "",
    val title: String = "",
    val league: String? = null,
    val date: String? = null,
    val time: String? = null,
    val startTimeIso: String? = null,
    val status: String? = null,
    val streamUrl: String? = null,
    val options: List<SportsOptionDto> = emptyList(),
    val logo: String? = null,
)

@Serializable
data class SportsResolvedStreamDto(
    val streamUrl: String = "",
    val format: String? = null,
    val headers: Map<String, String> = emptyMap(),
)
