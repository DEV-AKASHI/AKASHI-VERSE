package com.akashiverse.core.data

import com.akashiverse.core.model.*
import kotlinx.serialization.json.*

internal object LibrarySyncWire {
    fun encode(snapshot: PublicLibrarySnapshot): JsonObject = buildJsonObject {
        val clean = snapshot.normalized()
        put("favorites", buildJsonArray { clean.favorites.forEach { item -> add(buildJsonObject {
            put("id", item.id); put("title", item.title); put("imageUrl", item.imageUrl?.let(::JsonPrimitive) ?: JsonNull)
        }) } })
        put("history", buildJsonArray { clean.history.forEach { item -> add(buildJsonObject {
            put("mediaId", item.mediaId); put("episodeId", item.episodeId?.let(::JsonPrimitive) ?: JsonNull)
            put("positionMs", item.positionMs); put("durationMs", item.durationMs); put("updatedAt", item.updatedAt)
        }) } })
        put("watched", buildJsonArray { clean.watched.forEach { item -> add(buildJsonObject {
            put("mediaId", item.mediaId); put("episodeId", item.episodeId)
        }) } })
    }
    fun decode(raw: JsonElement): PublicLibrarySnapshot {
        val obj = raw.jsonObject
        fun rows(key: String, limit: Int): List<JsonObject> {
            val rows = requireNotNull(obj[key]).jsonArray
            require(rows.size <= limit)
            return rows.map { it.jsonObject }
        }
        fun JsonObject.text(key: String, max: Int = 512): String = requireNotNull(this[key]?.jsonPrimitive?.contentOrNull)
            .also { require(it.isNotBlank() && it.length <= max) }
        fun JsonObject.number(key: String): Long = requireNotNull(this[key]?.jsonPrimitive?.longOrNull).also { require(it >= 0) }
        return PublicLibrarySnapshot(
            rows("favorites", 500).map { item ->
                val image = item["imageUrl"]?.jsonPrimitive?.contentOrNull?.takeIf { raw ->
                    raw.length <= 2048 && runCatching { java.net.URI(raw).let {
                        it.scheme == "https" && !it.host.isNullOrBlank() && it.userInfo == null && it.query == null && it.fragment == null
                    } }.getOrDefault(false)
                }
                PortableFavorite(item.text("id"), item.text("title", 300), image)
            },
            rows("history", 500).map { item ->
                val position = item.number("positionMs"); val duration = item.number("durationMs")
                require(position <= 7 * 86_400_000L && duration <= 7 * 86_400_000L)
                PortableProgress(item.text("mediaId"), item["episodeId"]?.jsonPrimitive?.contentOrNull,
                    if (duration > 0) minOf(position, duration) else position, duration, item.number("updatedAt"))
            },
            rows("watched", 10000).map { PortableWatchedEpisode(it.text("mediaId"), it.text("episodeId")) },
        ).normalized()
    }
}
