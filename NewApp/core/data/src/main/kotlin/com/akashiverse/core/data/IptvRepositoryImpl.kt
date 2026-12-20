package com.akashiverse.core.data

import com.akashiverse.core.database.IptvDao
import com.akashiverse.core.domain.repository.IptvRepository
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.ChannelGroup
import com.akashiverse.core.model.PlaylistSource
import com.akashiverse.iptv.source.PlaylistSourceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IptvRepositoryImpl @Inject constructor(
    private val sourceRepository: PlaylistSourceRepository,
    private val iptvDao: IptvDao,
) : IptvRepository {

    override fun observeSources(): Flow<List<PlaylistSource>> =
        iptvDao.observeSources().map { rows -> rows.map(EntityMappers::playlistSource) }

    override suspend fun addSource(source: PlaylistSource) =
        iptvDao.upsertSource(EntityMappers.playlistSource(source))

    override suspend fun removeSource(sourceId: String) {
        iptvDao.deleteSource(sourceId)
        iptvDao.deleteChannels(sourceId)
    }

    override fun observeChannels(group: String?): Flow<List<Channel>> =
        if (group == null) {
            iptvDao.observeAllChannels().map { rows -> deduplicateChannels(rows.map(EntityMappers::channel)) }
        } else {
            iptvDao.observeChannelsByGroup(group).map { rows -> deduplicateChannels(rows.map(EntityMappers::channel)) }
        }

    override fun observeGroups(): Flow<List<ChannelGroup>> =
        iptvDao.observeGroups().map { names ->
            val set = names.toSet()
            val canonical = ChannelCategoryNormalizer.CANONICAL_ORDER
                .filter { it in set }
                .map { ChannelGroup(id = it, name = it) }
            val others = names
                .filter { it !in ChannelCategoryNormalizer.CANONICAL_ORDER }
                .sorted()
                .map { ChannelGroup(id = it, name = it) }
            canonical + others
        }

    override suspend fun refresh(sourceId: String): Result<Int> = try {
        val entity = iptvDao.getSource(sourceId)
            ?: return Result.failure(IllegalArgumentException("Fuente IPTV no encontrada"))
        val channels = sourceRepository.load(EntityMappers.playlistSource(entity)).getOrThrow()
        iptvDao.replaceChannels(sourceId, channels.map { EntityMappers.channel(it, sourceId) })
        Result.success(channels.size)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Throwable) {
        Result.failure(error)
    }

    override suspend fun upsertBuiltInChannels(sourceId: String, channels: List<Channel>) {
        iptvDao.replaceChannels(sourceId, channels.map { EntityMappers.channel(it, sourceId) })
    }

    private fun deduplicateChannels(channels: List<Channel>): List<Channel> {
        val byName = LinkedHashMap<String, Channel>()
        val seenUrls = HashSet<String>()
        for (channel in channels) {
            val cleanUrl = channel.url.trim()
            if (cleanUrl.isEmpty() || !seenUrls.add(cleanUrl)) continue
            val key = normalizeChannelKey(channel.name)
            val existing = byName[key]
            if (existing == null) {
                byName[key] = channel
            } else {
                val existingScore = LiveStreamHealthPolicy.channelReliabilityScore(existing)
                val newScore = LiveStreamHealthPolicy.channelReliabilityScore(channel)
                if (newScore > existingScore) {
                    byName[key] = channel
                }
            }
        }
        return byName.values.toList()
    }

    private fun normalizeChannelKey(name: String): String {
        val stripped = name.lowercase()
            .replace(Regex("\\([^)]*\\)|\\[[^\\]]*\\]"), " ")
            .replace(Regex("\\b(hd|sd|fhd|uhd|4k|1080p|720p|480p|en vivo|live)\\b"), " ")
            .replace(Regex("[^a-z0-9áéíóúñ]+"), " ")
            .trim()
        return stripped.ifEmpty { name.trim().lowercase() }
    }
}
