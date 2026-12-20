package com.akashiverse.feature.livetv.presentation.common

import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.ViewerProfile
import com.akashiverse.core.model.nativeAudioPriority
import com.akashiverse.core.model.withNetworkPolicy
import com.akashiverse.core.network.PlaybackConnectionMonitor
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.core.player.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

/** Live content uses the public profile only, and never inherits VOD speed or auto-next. */
internal fun PlaybackPreferences.forPublicLive(network: PlaybackNetwork): PlaybackPreferences =
    withTitleOverride(null, MediaType.LIVE).withNetworkPolicy(network).copy(
        defaultPlaybackSpeed = 1f,
        autoPlayNextEpisode = false,
    )

/** Owns only the exact source installed by this feature in the shared controller. */
internal class PublicLivePlayback(
    private val scope: CoroutineScope,
    private val controller: HavenPlayerController,
    private val settings: SettingsRepository?,
    private val connection: PlaybackConnectionMonitor?,
    private val onInvalidated: () -> Unit,
) {
    private val defaults = PlaybackPreferences(preferredQuality = VideoQualityPreference.AUTO)
    private val mutablePreferences = MutableStateFlow(defaults.forPublicLive(network()))
    val preferences = mutablePreferences.asStateFlow()
    private val mutablePlayer = MutableStateFlow(PlayerState())
    val player = mutablePlayer.asStateFlow()
    private var profileId = currentProfileId()
    private var source: StreamSource? = null
    private var preferenceJob: Job? = null
    private var applied: PlaybackPreferences? = null

    init {
        scope.launch {
            settings?.activeProfile?.map { it.id }?.distinctUntilChanged()?.collect { id ->
                if (profileId != id) {
                    stop()
                    profileId = id
                    mutablePreferences.value = defaults.forPublicLive(network())
                    onInvalidated()
                }
            }
        }
        scope.launch {
            controller.state.collect { state ->
                val owned = source ?: return@collect
                if (state.currentSource !== owned) {
                    // Another feature took the controller. Clear our view without stopping theirs.
                    stop()
                    onInvalidated()
                } else if (profileId != currentProfileId()) {
                    stop()
                    onInvalidated()
                } else {
                    mutablePlayer.value = state
                    applyPreferences()
                }
            }
        }
    }

    suspend fun play(stream: StreamSource, requestedProfile: String = currentProfileId()): Boolean {
        if (requestedProfile != currentProfileId()) return false
        val original = settings?.publicPlaybackPreferences?.first() ?: defaults
        currentCoroutineContext().ensureActive()
        if (requestedProfile != currentProfileId()) return false
        profileId = requestedProfile
        preferenceJob?.cancel()
        val effective = original.forPublicLive(network())
        mutablePreferences.value = effective
        applied = effective
        val ownedSource = stream.copy()
        source = ownedSource
        controller.setMuted(false)
        controller.setSource(ownedSource, autoPlay = true, live = true, preferences = effective)
        mutablePlayer.value = controller.state.value.takeIf { owns(it) } ?: PlayerState()
        preferenceJob = scope.launch {
            combine(
                settings?.publicPlaybackPreferences ?: flowOf(defaults),
                connection?.status?.map { it.network }?.onStart { emit(network()) }
                    ?: flowOf(network()),
            ) { prefs, network -> prefs.forPublicLive(network) }
                .distinctUntilChanged()
                .collect { prefs ->
                    if (!owns(controller.state.value) || requestedProfile != currentProfileId()) return@collect
                    mutablePreferences.value = prefs
                    applyPreferences()
                }
        }
        return true
    }

    fun retry() {
        if (owns(controller.state.value) && profileId == currentProfileId()) controller.reconnect()
    }

    fun stop() {
        val stopOwned = owns(controller.state.value)
        source = null
        preferenceJob?.cancel()
        preferenceJob = null
        applied = null
        mutablePlayer.value = PlayerState()
        if (stopOwned) controller.stop()
    }

    private fun owns(state: PlayerState): Boolean = source != null && state.currentSource === source
    fun currentProfileId() = settings?.currentProfileId ?: ViewerProfile.DEFAULT_ID
    private fun network() = connection?.currentNetwork() ?: PlaybackNetwork.OTHER

    private fun applyPreferences() {
        val state = controller.state.value
        if (!owns(state) || profileId != currentProfileId()) return
        val next = preferences.value
        val previous = applied
        // Quality constraints change in place; no channel reload or seek into a live window.
        if (previous?.preferredQuality != next.preferredQuality || previous?.strictQualityLimit != next.strictQualityLimit) {
            controller.setMaxVideoQuality(next.preferredQuality, next.strictQualityLimit)
        }
        if (previous?.subtitleOffsetMs != next.subtitleOffsetMs) controller.setSubtitleOffset(next.subtitleOffsetMs)
        if (state.playbackSpeed != 1f) controller.setPlaybackSpeed(1f)
        if (previous?.nativeAudioPriority() != next.nativeAudioPriority() ||
            previous?.subtitlesEnabled != next.subtitlesEnabled ||
            previous?.subtitlesOnAudioFallback != next.subtitlesOnAudioFallback ||
            previous?.preferredSubtitleLanguage != next.preferredSubtitleLanguage
        ) {
            // Preference changes are not manual CC selections. The controller keeps the real
            // user choice and evaluates fallback against its actual selected audio, including
            // later track arrivals. Updating its active preferences also prevents stale policy.
            controller.updateAudioSubtitlePreferences(next)
        }
        applied = next
    }
}
