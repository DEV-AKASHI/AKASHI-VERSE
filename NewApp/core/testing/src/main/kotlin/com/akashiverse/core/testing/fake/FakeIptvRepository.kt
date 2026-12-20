package com.akashiverse.core.testing.fake

import com.akashiverse.core.domain.repository.IptvRepository
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.ChannelGroup
import com.akashiverse.core.model.PlaylistSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Fuentes y canales en memoria con la misma semántica que `IptvRepositoryImpl`. */
class FakeIptvRepository(
    sources: List<PlaylistSource> = emptyList(),
    channels: List<Channel> = emptyList(),
) : IptvRepository {

    private val sourceState = MutableStateFlow(sources)
    private val channelState = MutableStateFlow(channels)

    var refreshResult: Result<Int>? = null
    val refreshCalls: MutableList<String> = mutableListOf()

    override fun observeSources(): Flow<List<PlaylistSource>> = sourceState

    override suspend fun addSource(source: PlaylistSource) {
        sourceState.value = sourceState.value.filterNot { it.id == source.id } + source
    }

    override suspend fun removeSource(sourceId: String) {
        sourceState.value = sourceState.value.filterNot { it.id == sourceId }
    }

    override fun observeChannels(group: String?): Flow<List<Channel>> = channelState.map { channels ->
        if (group == null) channels else channels.filter { it.group == group }
    }

    override fun observeGroups(): Flow<List<ChannelGroup>> = channelState.map { channels ->
        channels.mapNotNull { it.group }
            .distinct()
            .sorted()
            .map { name -> ChannelGroup(id = name, name = name) }
    }

    override suspend fun refresh(sourceId: String): Result<Int> {
        refreshCalls += sourceId
        return refreshResult ?: Result.success(channelState.value.count { it.id.startsWith("$sourceId:") })
    }

    override suspend fun upsertBuiltInChannels(sourceId: String, channels: List<Channel>) {
        channelState.value = channelState.value.filterNot { it.id.startsWith("$sourceId:") } + channels
    }
}
