package com.akashiverse.core.data

import com.akashiverse.core.database.CatalogCacheEntity
import com.akashiverse.core.database.ChannelEntity
import com.akashiverse.core.database.FavoriteEntity
import com.akashiverse.core.database.PlaylistSourceEntity
import com.akashiverse.core.database.WatchHistoryEntity
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.FavoriteKind
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.PlaylistSource
import com.akashiverse.core.model.PlaylistSourceKind
import com.akashiverse.core.model.WatchProgress

/** Mapeos entre entidades Room y modelos de dominio. */
internal object EntityMappers {
    fun favorite(entity: FavoriteEntity) = Favorite(
        id = entity.id,
        kind = runCatching { FavoriteKind.valueOf(entity.kind) }.getOrDefault(FavoriteKind.VOD),
        title = entity.title,
        imageUrl = entity.imageUrl,
        targetUrl = entity.targetUrl,
        group = entity.group,
    )

    fun favorite(favorite: Favorite, updatedAt: Long) = FavoriteEntity(
        id = favorite.id,
        kind = favorite.kind.name,
        title = favorite.title,
        imageUrl = favorite.imageUrl,
        targetUrl = favorite.targetUrl,
        group = favorite.group,
        updatedAt = updatedAt,
    )

    fun progress(entity: WatchHistoryEntity) = WatchProgress(
        mediaId = entity.mediaId,
        episodeId = entity.episodeId,
        positionMs = entity.positionMs,
        durationMs = entity.durationMs,
        updatedAt = entity.updatedAt,
    )

    fun progress(progress: WatchProgress) = WatchHistoryEntity(
        mediaId = progress.mediaId,
        episodeId = progress.episodeId,
        positionMs = progress.positionMs,
        durationMs = progress.durationMs,
        updatedAt = progress.updatedAt,
    )

    fun playlistSource(entity: PlaylistSourceEntity) = PlaylistSource(
        id = entity.id,
        name = entity.name,
        kind = runCatching { PlaylistSourceKind.valueOf(entity.kind) }
            .getOrDefault(PlaylistSourceKind.REMOTE_URL),
        url = entity.url,
        filePath = entity.filePath,
        rawText = entity.rawText,
        isEnabled = entity.isEnabled,
        lastUpdatedMs = entity.lastUpdatedMs,
    )

    fun playlistSource(source: PlaylistSource) = PlaylistSourceEntity(
        id = source.id,
        name = source.name,
        kind = source.kind.name,
        url = source.url,
        filePath = source.filePath,
        rawText = source.rawText,
        isEnabled = source.isEnabled,
        lastUpdatedMs = source.lastUpdatedMs,
    )

    fun channel(entity: ChannelEntity) = Channel(
        id = entity.id,
        name = entity.name,
        url = entity.url,
        tvgId = entity.tvgId,
        tvgName = entity.tvgName,
        logoUrl = entity.logoUrl,
        group = entity.groupTitle,
        headers = decodeHeaders(entity.headers),
    )


    fun channel(channel: Channel, sourceId: String): ChannelEntity {
        val cleanUrl = channel.url.trim()
        val urlHash = (cleanUrl.hashCode() and 0x7fffffff).toString(16)
        val baseId = channel.tvgId?.takeIf { it.isNotBlank() }
            ?: channel.name.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        val rawId = channel.id
        val uniqueId = if (rawId.startsWith("$sourceId:") && rawId.endsWith("_$urlHash")) {
            rawId
        } else {
            "$sourceId:${baseId}_$urlHash"
        }
        val normalizedGroup = ChannelCategoryNormalizer.normalize(channel.group, channel.name)

        return ChannelEntity(
            id = uniqueId,
            sourceId = sourceId,
            name = channel.name,
            url = cleanUrl,
            tvgId = channel.tvgId,
            tvgName = channel.tvgName,
            logoUrl = channel.logoUrl,
            groupTitle = normalizedGroup,
            headers = encodeHeaders(channel.headers),
        )
    }

    private fun encodeHeaders(headers: Map<String, String>): String = headers.entries
        .filter { it.key.isNotBlank() && it.value.isNotBlank() }
        .joinToString("&") { entry ->
            "${java.net.URLEncoder.encode(entry.key, Charsets.UTF_8.name())}=" +
                java.net.URLEncoder.encode(entry.value, Charsets.UTF_8.name())
        }

    private fun decodeHeaders(raw: String): Map<String, String> = raw
        .split('&')
        .mapNotNull { pair ->
            val separator = pair.indexOf('=')
            if (separator <= 0) return@mapNotNull null
            val key = runCatching {
                java.net.URLDecoder.decode(pair.substring(0, separator), Charsets.UTF_8.name())
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val value = runCatching {
                java.net.URLDecoder.decode(pair.substring(separator + 1), Charsets.UTF_8.name())
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            key to value
        }
        .toMap()

    fun catalogCache(sections: List<CatalogSection>): List<CatalogCacheEntity> =
        sections.flatMap { section ->
            section.items.mapIndexed { index, item ->
                CatalogCacheEntity(
                    id = "${section.id}:${item.id}",
                    mediaId = item.id,
                    sectionId = section.id,
                    sectionTitle = section.title,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    backdropUrl = item.backdropUrl,
                    overview = item.overview,
                    rating = item.rating,
                    year = item.year,
                    type = item.type.name,
                    providerId = item.providerId,
                    position = index,
                )
            }
        }

    fun sections(entities: List<CatalogCacheEntity>): List<CatalogSection> =
        entities.groupBy { it.sectionId }
            .toSortedMap()
            .map { (sectionId, rows) ->
                val sorted = rows.sortedBy { it.position }
                CatalogSection(
                    id = sectionId,
                    title = sorted.first().sectionTitle,
                    items = sorted.map { row -> mediaItem(row) },
                )
            }

    private fun mediaItem(row: CatalogCacheEntity) = MediaItem(
        id = row.mediaId,
        title = row.title,
        posterUrl = row.posterUrl,
        backdropUrl = row.backdropUrl,
        overview = row.overview,
        rating = row.rating,
        year = row.year,
        type = runCatching { MediaType.valueOf(row.type) }.getOrDefault(MediaType.MOVIE),
        providerId = row.providerId,
    )
}
