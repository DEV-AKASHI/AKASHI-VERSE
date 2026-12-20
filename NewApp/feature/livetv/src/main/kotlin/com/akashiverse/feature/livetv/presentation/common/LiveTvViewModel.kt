package com.akashiverse.feature.livetv.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.IptvRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.network.PlaybackConnectionMonitor
import com.akashiverse.core.player.HavenPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * TV en vivo: filtra por grupo y cambia de canal sin recrear el player. El zapping recorre la
 * lista visible, así que respeta el filtro activo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LiveTvViewModel @Inject constructor(
    iptvRepository: IptvRepository,
    private val controller: HavenPlayerController,
    private val settingsRepository: SettingsRepository? = null,
    connectionMonitor: PlaybackConnectionMonitor? = null,
    private val programGuideRepository: com.akashiverse.core.domain.repository.ProgramGuideRepository? = null,
    private val libraryRepository: com.akashiverse.core.domain.repository.LibraryRepository? = null,
) : ViewModel() {

    constructor(
        iptvRepository: IptvRepository,
        controller: HavenPlayerController,
    ) : this(iptvRepository, controller, null)

    private val selectedCollection = MutableStateFlow(ChannelCollection.ALL)
    private val guide = programGuideRepository?.state ?: MutableStateFlow(com.akashiverse.core.model.ProgramGuideState())
    private val favorites = libraryRepository?.observeFavorites()?.map { items -> items.filter { it.kind == com.akashiverse.core.model.FavoriteKind.CHANNEL }.map { it.id }.toSet() } ?: kotlinx.coroutines.flow.flowOf(emptySet<String>())
    private val recent = settingsRepository?.recentChannels ?: kotlinx.coroutines.flow.flowOf(emptyList<String>())
    private val clock = guide.flatMapLatest { value ->
        if (value.channels.isEmpty()) kotlinx.coroutines.flow.flowOf(System.currentTimeMillis())
        else kotlinx.coroutines.flow.flow { while (true) { emit(System.currentTimeMillis()); kotlinx.coroutines.delay(30_000) } }
    }
    private val selectedGroupId = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val hiddenChannelIds = MutableStateFlow<Set<String>>(emptySet())
    private val playback = MutableStateFlow(Playback())
    private var selectionJob: Job? = null
    private val livePlayback = PublicLivePlayback(
        viewModelScope, controller, settingsRepository, connectionMonitor,
        onInvalidated = {
            selectionJob?.cancel()
            playback.value = Playback()
        },
    )

    private val effectiveHiddenIds = settingsRepository?.hiddenChannels ?: hiddenChannelIds

    init {
        livePlayback.player
            .map { player -> player.playbackErrorCount }
            .distinctUntilChanged()
            .onEach { errorCount ->
                if (errorCount >= MAX_CONSECUTIVE_ERRORS) markFailedChannel()
            }
            .launchIn(viewModelScope)
    }

    private val visibleChannels = combine(
        selectedGroupId.flatMapLatest { group ->
            iptvRepository.observeChannels(group).map { channels -> group to channels }
        },
        searchQuery,
        effectiveHiddenIds,
    ) { (group, channels), query, hidden ->
        val clean = normalizeSearch(query)
        val visible = channels.filterNot { it.id in hidden }
        val filtered = if (clean.isEmpty()) {
            visible
        } else {
            visible.filter { ch ->
                normalizeSearch(ch.name).contains(clean) ||
                    normalizeSearch(ch.group.orEmpty()).contains(clean)
            }
        }
        Triple(group, query, filtered)
    }

    private val baseState: StateFlow<LiveTvUiState> = combine(
        visibleChannels,
        iptvRepository.observeGroups(),
        playback,
        livePlayback.player,
        livePlayback.preferences,
    ) { (groupId, query, channels), groups, live, player, preferences ->
        LiveTvUiState(
            groups = groups,
            selectedGroupId = groupId,
            searchQuery = query,
            channels = channels,
            currentChannelId = live.currentChannelId,
            playingChannel = live.currentChannel,
            player = player,
            error = live.error ?: player.error,
            playbackPreferences = preferences,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = LiveTvUiState(),
    )

    val state: StateFlow<LiveTvUiState> = combine(baseState, guide, clock, selectedCollection, favorites, recent) { values ->
        val base = values[0] as LiveTvUiState
        @Suppress("UNCHECKED_CAST") val favoriteIds = values[4] as Set<String>
        @Suppress("UNCHECKED_CAST") val recentIds = values[5] as List<String>
        val collection = values[3] as ChannelCollection
        val channels = when (collection) {
            ChannelCollection.ALL -> base.channels
            ChannelCollection.FAVORITES -> base.channels.filter { it.id in favoriteIds }
            ChannelCollection.RECENT -> base.channels.filter { it.id in recentIds }.sortedBy { recentIds.indexOf(it.id) }
        }
        base.copy(channels = channels, collection = collection, favoriteIds = favoriteIds,
            guide = values[1] as com.akashiverse.core.model.ProgramGuideState, nowMs = values[2] as Long)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), LiveTvUiState())

    init { viewModelScope.launch { programGuideRepository?.refresh() } }
    fun selectCollection(collection: ChannelCollection) { selectedCollection.value = collection }
    fun toggleFavorite(channel: Channel) { viewModelScope.launch {
        libraryRepository?.toggleFavorite(com.akashiverse.core.model.Favorite(channel.id,
            com.akashiverse.core.model.FavoriteKind.CHANNEL, channel.name, channel.logoUrl, channel.url, channel.group))
    } }

    fun selectGroup(groupId: String?) {
        selectedGroupId.value = groupId
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun stopPlayback() {
        selectionJob?.cancel()
        livePlayback.stop()
        playback.value = Playback()
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }

    fun playChannel(channel: Channel) {
        selectionJob?.cancel()
        if (channel.isHybridEmbed) {
            livePlayback.stop()
            playback.value = Playback(
                currentChannel = channel,
                currentChannelId = channel.id,
                error = null,
            )
            selectionJob = viewModelScope.launch {
                settingsRepository?.rememberChannel(channel.id)
            }
            return
        }
        val requestedProfile = livePlayback.currentProfileId()
        selectionJob = viewModelScope.launch {
            if (livePlayback.play(channel.asStreamSource(), requestedProfile)) {
                playback.update { it.copy(currentChannelId = channel.id, currentChannel = channel, error = null) }
                settingsRepository?.rememberChannel(channel.id)
            }
        }
    }

    fun nextChannel() {
        zap(offset = 1)
    }

    fun previousChannel() {
        zap(offset = -1)
    }

    fun retry() {
        val current = playback.value.currentChannel
        if (current?.isHybridEmbed == true) {
            playChannel(current)
        } else {
            livePlayback.retry()
        }
    }

    fun hideCurrentAndNext() {
        val currentId = state.value.currentChannelId ?: return
        nextChannel()
        hiddenChannelIds.update { it + currentId }
        viewModelScope.launch {
            settingsRepository?.hideChannel(currentId)
        }
    }

    /** A transient failure must not delete a channel or silently change the program. */
    private fun markFailedChannel() {
        playback.update { it.copy(error = "Esta señal no está respondiendo. Reintenta o selecciona otro canal.") }
    }

    private fun normalizeSearch(raw: String): String =
        java.text.Normalizer.normalize(raw.trim().lowercase(), java.text.Normalizer.Form.NFD)
            .replace(DIACRITICS_REGEX, "")

    private fun zap(offset: Int) {
        val visible = state.value.channels
        if (visible.isEmpty()) return
        val current = visible.indexOfFirst { it.id == state.value.currentChannelId }
        val next = when {
            current == -1 -> if (offset > 0) 0 else visible.lastIndex
            else -> (current + offset).mod(visible.size)
        }
        playChannel(visible[next])
    }

    private fun Channel.asStreamSource() = StreamSource(
        url = url,
        format = when {
            url.contains(".m3u8", ignoreCase = true) || url.contains("/hls/", ignoreCase = true) -> StreamFormat.HLS
            url.contains(".mpd", ignoreCase = true) -> StreamFormat.DASH
            url.contains(".mp4", ignoreCase = true) -> StreamFormat.MP4
            else -> StreamFormat.UNKNOWN
        },
        headers = headers,
    )

    private data class Playback(
        val currentChannel: Channel? = null,
        val currentChannelId: String? = null,
        val error: String? = null,
    )

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        const val MAX_CONSECUTIVE_ERRORS = 3
        val DIACRITICS_REGEX = Regex("[\\u0300-\\u036f]")
    }
}
