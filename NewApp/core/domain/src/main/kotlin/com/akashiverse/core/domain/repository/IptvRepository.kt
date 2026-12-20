package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.ChannelGroup
import com.akashiverse.core.model.PlaylistSource
import kotlinx.coroutines.flow.Flow

/** Fuentes M3U y canales cacheados por grupo. */
interface IptvRepository {
    fun observeSources(): Flow<List<PlaylistSource>>
    suspend fun addSource(source: PlaylistSource)
    suspend fun removeSource(sourceId: String)
    fun observeChannels(group: String? = null): Flow<List<Channel>>
    fun observeGroups(): Flow<List<ChannelGroup>>
    suspend fun refresh(sourceId: String): Result<Int>
    suspend fun upsertBuiltInChannels(sourceId: String, channels: List<Channel>)
}
