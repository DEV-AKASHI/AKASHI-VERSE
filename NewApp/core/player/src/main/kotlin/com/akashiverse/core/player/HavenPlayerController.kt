package com.akashiverse.core.player

import android.content.Context
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicLong
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.akashiverse.core.model.ImageEnhancementMode
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.audioLanguageCode
import com.akashiverse.core.model.nativeAudioPriority
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.network.OkHttpFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/**
 * Reproductor nativo basado en ExoPlayer. Expone un `Player` para `PlayerSurface` y un
 * `StateFlow` ligero. Sin WebView: la decodificación la hace MediaCodec por hardware.
 *
 * El cliente HTTP se reutiliza y los headers del `StreamSource` se aplican por fuente,
 * lo que permite zapping cambiando solo el `MediaSource`.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class HavenPlayerController(
    context: Context,
    private val okHttpClient: OkHttpClient = OkHttpFactory.create(),
    private val timerClockMs: () -> Long = SystemClock::elapsedRealtime,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state

    private var currentSource: StreamSource? = null
    private var isLive: Boolean = false
    private var muted: Boolean = false
    private var liveRetryCount = 0
    private var liveStallAttempts = 0
    private var lastLiveRecoveryAtMs = 0L
    private var currentTracks: Tracks = Tracks.EMPTY
    private var subtitlesRequestedEnabled = false
    private var subtitleUserChoice: Boolean? = null
    private var subtitleEnabledPreference = false
    private var manualAudioLanguage: String? = null
    private var preferredSubtitleLanguage: String? = "es"
    private var reconfigureJob: Job? = null
    private var playbackSwitchJob: Job? = null
    private var activePreferences = PlaybackPreferences()
    private var appliedImageEnhancement = ImageEnhancementMode.OFF
    private var sleepDeadlineMs: Long? = null
    private var sleepDurationMinutes: Int? = null
    private val progressMonitor = PlaybackProgressMonitor()
    private val lastVideoFrameAtMs = AtomicLong(0L)
    private val subtitleOffsetMs = AtomicLong(0L)
    private val renderersFactory = SubtitleOffsetRenderersFactory(context, subtitleOffsetMs)
    private val nativeTrackSelector = DefaultTrackSelector(context)

    val player: Player

    init {
        nativeTrackSelector.setParameters(
            nativeTrackSelector.buildUponParameters()
                .setExceedAudioConstraintsIfNecessary(true)
                .build(),
        )
        val exoPlayer = ExoPlayer.Builder(context, renderersFactory.setEnableDecoderFallback(true))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .setTrackSelector(nativeTrackSelector)
            .setLoadControl(tvLoadControl())
            .setMediaSourceFactory(sourceFactory(emptyMap(), StreamFormat.MP4))
            .build()
            .also {
                it.addListener(PlayerListener(it))
                it.setVideoFrameMetadataListener { _, _, _, _ -> lastVideoFrameAtMs.set(SystemClock.elapsedRealtime()) }
            }
        player = exoPlayer

        scope.launch {
            while (isActive) {
                val duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET } ?: 0L
                val stalled = progressMonitor.isStalled(
                    nowMs = SystemClock.elapsedRealtime(),
                    positionMs = exoPlayer.currentPosition,
                    shouldAdvance = exoPlayer.playWhenReady && exoPlayer.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE &&
                        exoPlayer.playbackState in listOf(Player.STATE_BUFFERING, Player.STATE_READY) && !_state.value.isReconfiguring,
                    lastVideoFrameAtMs = if (_state.value.hasRenderedFirstFrame) lastVideoFrameAtMs.get() else 0L,
                )
                updateState { copy(positionMs = exoPlayer.currentPosition, durationMs = duration, isStalled = stalled) }
                val timerRemaining = SleepTimer.remaining(sleepDeadlineMs, timerClockMs())
                if (sleepDeadlineMs != null && timerRemaining == 0L) {
                    sleepDeadlineMs = null
                    sleepDurationMinutes = null
                    playbackSwitchJob?.cancel()
                    reconfigureJob?.cancel()
                    exoPlayer.pause()
                    updateState { copy(sleepTimerExpired = true, sleepTimerRemainingMs = 0L, sleepTimerDurationMinutes = null,
                        isSwitchingPlayback = false, isReconfiguring = false,
                        playbackChangeMessage = "Temporizador finalizado. Reproducción pausada.") }
                } else if (sleepDeadlineMs != null) updateState { copy(sleepTimerRemainingMs = timerRemaining) }
                if (isLive && stalled && SystemClock.elapsedRealtime() - lastLiveRecoveryAtMs > 10_000L) {
                    lastLiveRecoveryAtMs = SystemClock.elapsedRealtime()
                    if (liveStallAttempts < MAX_LIVE_RETRIES) {
                        liveStallAttempts++
                        progressMonitor.reset()
                        lastVideoFrameAtMs.set(0L)
                        reconnect(resetRetryBudget = false)
                    } else {
                        updateState { copy(error = "Esta señal dejó de enviar video. Reintenta o revisa tu conexión.", isBuffering = false) }
                        exoPlayer.pause()
                    }
                }
                delay(POSITION_INTERVAL_MS)
            }
        }
    }

    /** Cambia de fuente aplicando las preferencias persistentes del usuario. */
    fun setSource(
        source: StreamSource,
        autoPlay: Boolean = true,
        live: Boolean = false,
        startPositionMs: Long = 0L,
        preferences: PlaybackPreferences = PlaybackPreferences(),
    ) = prepareSource(source, autoPlay, live, startPositionMs, preferences)

    private fun prepareSource(
        source: StreamSource,
        autoPlay: Boolean,
        live: Boolean,
        startPositionMs: Long,
        preferences: PlaybackPreferences,
        selectionParameters: androidx.media3.common.TrackSelectionParameters? = null,
        preserveSubtitleChoice: Boolean = false,
    ) {
        playbackSwitchJob?.cancel()
        playbackSwitchJob = null
        activePreferences = preferences
        manualAudioLanguage = null
        if (!preserveSubtitleChoice) {
            subtitleUserChoice = null
            subtitleEnabledPreference = preferences.subtitlesEnabled
        }
        subtitleOffsetMs.set(SubtitleTiming.clamp(preferences.subtitleOffsetMs).toLong())
        currentSource = source
        progressMonitor.reset()
        lastVideoFrameAtMs.set(0L)
        subtitlesRequestedEnabled = subtitleUserChoice ?: preferences.subtitlesEnabled
        preferredSubtitleLanguage = preferences.preferredSubtitleLanguage
        isLive = live
        liveRetryCount = 0
        liveStallAttempts = 0
        lastLiveRecoveryAtMs = 0L
        currentTracks = Tracks.EMPTY
        reconfigureJob?.cancel()
        updateState {
            PlayerState(
                currentSource = source,
                isLive = live,
                subtitlesEnabled = subtitlesRequestedEnabled,
                subtitleOffsetMs = this@HavenPlayerController.subtitleOffsetMs.get().toInt(),
                maxQuality = preferences.preferredQuality,
                imageEnhancement = preferences.imageEnhancement,
                positionMs = if (live) 0L else startPositionMs.coerceAtLeast(0L),
                playbackSpeed = preferences.defaultPlaybackSpeed,
                sleepTimerRemainingMs = SleepTimer.remaining(sleepDeadlineMs, timerClockMs()),
                sleepTimerDurationMinutes = sleepDurationMinutes,
            )
        }

        val exoPlayer = player as ExoPlayer
        val qualityParameters = HavenTrackSelector.applyQualityPreference(
            exoPlayer.trackSelectionParameters.buildUpon().clearOverrides().build(),
            preferences.preferredQuality,
        )
        val paramsBuilder = HavenTrackSelector.applyAudioPriority(qualityParameters, preferences).buildUpon()
        paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesRequestedEnabled)
        val subLang = preferences.preferredSubtitleLanguage?.takeIf { it.isNotBlank() }
        if (subtitlesRequestedEnabled && subLang != null) {
            paramsBuilder.setPreferredTextLanguage(subLang)
        } else {
            paramsBuilder.setPreferredTextLanguages()
        }
        exoPlayer.trackSelectionParameters = (selectionParameters ?: paramsBuilder.build())
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .build()
        exoPlayer.volume = if (muted) 0f else 1f
        applyStrictQualityLimit(preferences.strictQualityLimit)
        applyImageEnhancement(preferences.imageEnhancement, videoHeightPx = 0)

        val subtitleConfigs = source.subtitles.mapNotNull { sub ->
            val cleanUrl = sub.url.trim()
            if (cleanUrl.isEmpty()) return@mapNotNull null
            val mimeType = if (cleanUrl.contains(".srt", ignoreCase = true)) {
                androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
            } else {
                androidx.media3.common.MimeTypes.TEXT_VTT
            }
            MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(cleanUrl))
                .setMimeType(mimeType)
                .setLanguage(sub.language ?: "es")
                .setLabel(sub.label ?: "Español")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }
        val mediaItem = MediaItem.Builder()
            .setUri(source.url)
            .apply {
                when (source.format) {
                    StreamFormat.HLS -> setMimeType(MimeTypes.APPLICATION_M3U8)
                    StreamFormat.DASH -> setMimeType(MimeTypes.APPLICATION_MPD)
                    StreamFormat.MP4, StreamFormat.UNKNOWN -> Unit
                }
                if (subtitleConfigs.isNotEmpty()) {
                    setSubtitleConfigurations(subtitleConfigs)
                }
            }
            .build()
        val mediaSource = sourceFactory(source.headers, source.format)
            .createMediaSource(mediaItem)
        val safeStartMs = if (live) 0L else startPositionMs.coerceAtLeast(0L)
        exoPlayer.setMediaSource(mediaSource, safeStartMs)
        exoPlayer.playWhenReady = autoPlay
        exoPlayer.setPlaybackSpeed(preferences.defaultPlaybackSpeed)
        exoPlayer.prepare()
        if (live) exoPlayer.seekToDefaultPosition()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        player.setPlaybackSpeed(clamped)
        updateState { copy(playbackSpeed = clamped) }
    }

    /** Activa o desactiva el filtro de nitidez GPU (estilo CAS/FSR) en tiempo real. */
    fun setImageEnhancement(mode: ImageEnhancementMode) {
        activePreferences = activePreferences.copy(imageEnhancement = mode)
        applyImageEnhancement(mode, videoHeightPx = _state.value.videoHeightPx)
        updateState { copy(imageEnhancement = mode) }
    }

    private fun applyImageEnhancement(mode: ImageEnhancementMode, videoHeightPx: Int) {
        val effective = if (videoHeightPx >= PlayerState.UHD_HEIGHT_PX) ImageEnhancementMode.OFF else mode
        if (effective == appliedImageEnhancement && effective == ImageEnhancementMode.OFF) return
        val exoPlayer = player as? ExoPlayer ?: return
        val effects = if (effective == ImageEnhancementMode.OFF) {
            emptyList()
        } else {
            listOf(HavenCasSharpeningEffect(effective.sharpness))
        }
        runCatching {
            exoPlayer.setVideoEffects(effects)
            appliedImageEnhancement = effective
        }.onFailure {
            runCatching { exoPlayer.setVideoEffects(emptyList()) }
            appliedImageEnhancement = ImageEnhancementMode.OFF
        }
    }

    /** Signed media-time offset. No source reload, URL resolution, or UI timer is involved. */
    fun setSubtitleOffset(ms: Int) {
        val clamped = SubtitleTiming.clamp(ms)
        subtitleOffsetMs.set(clamped.toLong())
        renderersFactory.refresh(player as ExoPlayer)
        activePreferences = activePreferences.copy(subtitleOffsetMs = clamped)
        updateState { copy(subtitleOffsetMs = clamped) }
    }

    /** Refreshes native audio/CC policy without preparing, seeking, or changing transport state. */
    fun updateAudioSubtitlePreferences(next: PlaybackPreferences) {
        val audioChanged = activePreferences.nativeAudioPriority() != next.nativeAudioPriority()
        val subtitleLanguageChanged = activePreferences.preferredSubtitleLanguage != next.preferredSubtitleLanguage
        // A fallback/language/style update is not a manual CC action. Only a changed explicit
        // enable preference supersedes the user's session choice (including a deliberate OFF).
        if (subtitleEnabledPreference != next.subtitlesEnabled) subtitleUserChoice = null
        subtitleEnabledPreference = next.subtitlesEnabled
        if (subtitleLanguageChanged) preferredSubtitleLanguage = next.preferredSubtitleLanguage
        activePreferences = activePreferences.copy(
            preferredAudioLanguage = next.preferredAudioLanguage,
            movieAudioLanguage = next.movieAudioLanguage,
            seriesAudioLanguage = next.seriesAudioLanguage,
            animeAudioLanguage = next.animeAudioLanguage,
            audioLanguagePriorities = next.audioLanguagePriorities,
            effectiveAudioLanguages = next.effectiveAudioLanguages,
            subtitlesEnabled = next.subtitlesEnabled,
            subtitlesOnAudioFallback = next.subtitlesOnAudioFallback,
            preferredSubtitleLanguage = next.preferredSubtitleLanguage,
            subtitleFontScale = next.subtitleFontScale,
            subtitleBackground = next.subtitleBackground,
            subtitleTextColor = next.subtitleTextColor,
            subtitlePosition = next.subtitlePosition,
        )
        val exoPlayer = player as ExoPlayer
        val previousParameters = exoPlayer.trackSelectionParameters
        var parameters = previousParameters
        if (audioChanged) {
            manualAudioLanguage = null
            parameters = HavenTrackSelector.applyAudioPriority(parameters, activePreferences)
        }
        val before = HavenTrackSelector.extract(currentTracks, parameters)
        subtitlesRequestedEnabled = AudioSubtitlePolicy.subtitlesRequested(activePreferences, subtitleUserChoice,
            before.audioTracks.firstOrNull { it.selected }?.languageTag)
        val builder = parameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesRequestedEnabled)
            .setPreferredTextLanguage(preferredSubtitleLanguage)
        if (subtitleLanguageChanged) builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        parameters = builder.build()
        val available = before.subtitleTracks.filter { it.id != HavenTrackSelector.TRACK_OFF }
        if (subtitlesRequestedEnabled && (subtitleLanguageChanged || available.none { it.selected })) {
            val target = available.firstOrNull {
                it.languageTag?.substringBefore('-').equals(preferredSubtitleLanguage?.substringBefore('-'), ignoreCase = true)
            } ?: available.firstOrNull()
            if (target != null) parameters = HavenTrackSelector.applySubtitleTrack(parameters, currentTracks, target.id)
        }
        if (parameters != previousParameters) exoPlayer.trackSelectionParameters = parameters
        val snapshot = HavenTrackSelector.extract(currentTracks, parameters)
        updateState {
            copy(subtitlesEnabled = subtitlesRequestedEnabled && snapshot.subtitleTracks.any {
                it.id != HavenTrackSelector.TRACK_OFF && it.selected
            }, subtitleTracks = if (subtitlesRequestedEnabled) snapshot.subtitleTracks else snapshot.subtitleTracks.map {
                it.copy(selected = it.id == HavenTrackSelector.TRACK_OFF)
            })
        }
        val offset = SubtitleTiming.clamp(next.subtitleOffsetMs)
        if (subtitleOffsetMs.get().toInt() != offset) setSubtitleOffset(offset)
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        val exoPlayer = player as ExoPlayer
        if (enabled && _state.value.subtitleTracks.none { it.id != HavenTrackSelector.TRACK_OFF }) return
        subtitleUserChoice = enabled
        subtitlesRequestedEnabled = enabled
        if (enabled) {
            var builder = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setPreferredTextLanguage(preferredSubtitleLanguage)
            val tracks = _state.value.subtitleTracks
            val spanishTrack = tracks.firstOrNull {
                it.id != HavenTrackSelector.TRACK_OFF &&
                    (it.languageTag?.substringBefore('-').equals(preferredSubtitleLanguage?.substringBefore('-'), ignoreCase = true))
            }
            val alreadySelected = tracks.firstOrNull { it.selected && it.id != HavenTrackSelector.TRACK_OFF }
            val target = alreadySelected ?: spanishTrack ?: tracks.firstOrNull { it.id != HavenTrackSelector.TRACK_OFF }
            var params = builder.build()
            if (target != null) {
                params = HavenTrackSelector.applySubtitleTrack(params, currentTracks, target.id)
            }
            exoPlayer.trackSelectionParameters = params
            updateState {
                copy(
                    subtitlesEnabled = true,
                    subtitleTracks = if (target != null) {
                        subtitleTracks.map { it.copy(selected = it.id == target.id) }
                    } else {
                        subtitleTracks
                    },
                )
            }
        } else {
            exoPlayer.trackSelectionParameters = HavenTrackSelector.applySubtitleTrack(
                params = exoPlayer.trackSelectionParameters,
                tracks = currentTracks,
                optionId = HavenTrackSelector.TRACK_OFF,
            )
            updateState {
                copy(
                    subtitlesEnabled = false,
                    subtitleTracks = subtitleTracks.map { it.copy(selected = it.id == HavenTrackSelector.TRACK_OFF) },
                )
            }
        }
    }

    /** Manual session override; keep the one-argument signature for existing callback references. */
    fun setMaxVideoQuality(quality: VideoQualityPreference) = setMaxVideoQuality(quality, strictQualityLimit = false)

    /** Applies a live/network quality policy without replacing the current source. */
    fun setMaxVideoQuality(quality: VideoQualityPreference, strictQualityLimit: Boolean) {
        val exoPlayer = player as ExoPlayer
        activePreferences = activePreferences.copy(preferredQuality = quality, strictQualityLimit = strictQualityLimit)
        val parameters = HavenTrackSelector.applyQualityPreference(exoPlayer.trackSelectionParameters, quality)
        exoPlayer.trackSelectionParameters = parameters
        applyStrictQualityLimit(strictQualityLimit)
        updateState { copy(maxQuality = quality) }
        beginReconfiguration(exoPlayer, QUALITY_SETTLE_MS)
        triggerQualityReload(exoPlayer)
    }

    fun selectVideoQuality(optionId: String): Boolean {
        if (_state.value.isSwitchingPlayback) return false
        val option = _state.value.videoQualities.firstOrNull { it.id == optionId } ?: return false
        if (!activePreferences.strictQualityLimit && option.selected &&
            (option.heightPx == null || option.heightPx == _state.value.videoHeightPx)) return false
        val previous = currentSource ?: return false
        val checkpoint = checkpoint()
        val previousPreferences = snapshotPreferences()
        val previousParameters = player.trackSelectionParameters
        val oldTracks = currentTracks
        val exoPlayer = player as ExoPlayer
        val quality = VideoQualityPreference.fromVideoHeight(option.heightPx) ?: VideoQualityPreference.AUTO
        var parameters = HavenTrackSelector.applyQualityPreference(previousParameters, quality)
        if (optionId != HavenTrackSelector.TRACK_AUTO) {
            parameters = HavenTrackSelector.applyVideoQuality(parameters.buildUpon()
                .clearVideoSizeConstraints().clearViewportSizeConstraints()
                // A reloaded progressive source can publish new TrackGroup identities.
                // Keep the exact supported height as well as the native track override.
                .setMaxVideoSize(Int.MAX_VALUE, requireNotNull(option.heightPx)).build(), oldTracks, optionId)
        }
        // Apply the actual track before prepare(): paused playback may render only one frame.
        prepareSource(previous, autoPlay = checkpoint.playWhenReady, live = isLive, startPositionMs = checkpoint.startPositionMs,
            preferences = previousPreferences.copy(preferredQuality = quality, defaultPlaybackSpeed = checkpoint.speed,
                strictQualityLimit = false),
            selectionParameters = parameters, preserveSubtitleChoice = true)
        monitorPlaybackSwitch(previous, previousPreferences, checkpoint, previousParameters,
            changeMessage = "Cambiando calidad…") {
            val state = _state.value
            state.hasRenderedFirstFrame && state.videoHeightPx > 0 &&
                state.videoHeightPx == (option.heightPx ?: state.maxVideoHeightPx)
        }
        return true
    }

    private fun triggerQualityReload(exoPlayer: ExoPlayer) {
        if (!isLive) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            exoPlayer.seekTo(pos)
        }
    }

    fun selectAudioTrack(optionId: String): Boolean {
        val option = _state.value.audioTracks.firstOrNull { it.id == optionId } ?: return false
        if (option.selected || _state.value.isSwitchingPlayback) return false
        val exoPlayer = player as ExoPlayer
        val previousParameters = exoPlayer.trackSelectionParameters
        val checkpoint = checkpoint()
        val previous = currentSource ?: return false
        val previousPreferences = snapshotPreferences()
        manualAudioLanguage = option.languageTag
        exoPlayer.trackSelectionParameters = HavenTrackSelector.applyAudioTrack(
            params = exoPlayer.trackSelectionParameters,
            tracks = currentTracks,
            optionId = optionId,
        )
        monitorPlaybackSwitch(previous, previousPreferences, checkpoint, previousParameters) {
            _state.value.audioTracks.any { it.id == optionId && it.selected }
        }
        return true
    }

    /** A source must already belong to the same resolved movie/episode, never a new search result. */
    fun switchSource(source: StreamSource, preferences: PlaybackPreferences, expectedAudioLanguage: String? = null): Boolean {
        val previous = currentSource ?: return false
        if (isLive || source.url == previous.url || _state.value.isSwitchingPlayback) return false
        val checkpoint = checkpoint()
        val previousPreferences = snapshotPreferences()
        val previousParameters = player.trackSelectionParameters
        prepareSource(source, autoPlay = checkpoint.playWhenReady, live = false, startPositionMs = checkpoint.startPositionMs,
            preferences = preferences.copy(defaultPlaybackSpeed = checkpoint.speed), preserveSubtitleChoice = true)
        monitorPlaybackSwitch(previous, previousPreferences, checkpoint, previousParameters, expectedAudioLanguage) {
            _state.value.hasRenderedFirstFrame && _state.value.durationMs > 0L
        }
        return true
    }

    private fun checkpoint() = PlaybackCheckpoint(
        player.currentPosition, player.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
        player.playWhenReady, player.playbackParameters.speed,
    )

    private fun snapshotPreferences() = activePreferences.copy(
        preferredQuality = _state.value.maxQuality,
        preferredAudioLanguage = manualAudioLanguage ?: activePreferences.preferredAudioLanguage,
        effectiveAudioLanguages = manualAudioLanguage?.let { language ->
            listOf(language) + activePreferences.effectiveAudioLanguages.filterNot { it.equals(language, ignoreCase = true) }
        } ?: activePreferences.effectiveAudioLanguages,
        subtitlesEnabled = subtitleUserChoice ?: activePreferences.subtitlesEnabled,
        subtitleOffsetMs = subtitleOffsetMs.get().toInt(),
        preferredSubtitleLanguage = preferredSubtitleLanguage,
        defaultPlaybackSpeed = player.playbackParameters.speed,
    )

    private fun monitorPlaybackSwitch(
        previous: StreamSource,
        previousPreferences: PlaybackPreferences,
        checkpoint: PlaybackCheckpoint,
        previousParameters: androidx.media3.common.TrackSelectionParameters,
        expectedAudioLanguage: String? = null,
        changeMessage: String = "Cambiando audio o fuente…",
        hasApplied: () -> Boolean,
    ) {
        playbackSwitchJob?.cancel()
        reconfigureJob?.cancel()
        updateState { copy(isSwitchingPlayback = true, isReconfiguring = true, playbackChangeSucceeded = null,
            playbackChangeMessage = changeMessage) }
        playbackSwitchJob = scope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            val deadline = startedAt + PLAYBACK_SWITCH_TIMEOUT_MS
            var succeeded = false
            var incompatible = false
            var wrongLanguage = false
            var wrongLanguageSince = 0L
            var positionRetried = false
            var wrongPosition = false
            var wrongPositionSince = 0L
            while (SystemClock.elapsedRealtime() < deadline) {
                val snapshot = _state.value
                incompatible = !checkpoint.acceptsDuration(snapshot.durationMs)
                if (snapshot.error != null || snapshot.isStalled || incompatible) break
                if (hasApplied() && player.playbackState == Player.STATE_READY) {
                    if (!checkpoint.acceptsPosition(player.currentPosition, SystemClock.elapsedRealtime() - startedAt)) {
                        if (wrongPositionSince == 0L) wrongPositionSince = SystemClock.elapsedRealtime()
                        if (SystemClock.elapsedRealtime() - wrongPositionSince < 500L) {
                            delay(50L)
                            continue
                        }
                        if (!positionRetried && player.isCurrentMediaItemSeekable) {
                            positionRetried = true
                            wrongPositionSince = 0L
                            player.seekTo(checkpoint.startPositionMs)
                            delay(100L)
                            continue
                        }
                        wrongPosition = true
                        break
                    }
                    wrongPositionSince = 0L
                    val actual = audioLanguageCode(snapshot.audioTracks.firstOrNull { it.selected }?.languageTag)?.substringBefore('-')
                    val expected = audioLanguageCode(expectedAudioLanguage)?.substringBefore('-')
                    if (actual == null || expected == null || actual == expected) {
                        succeeded = true
                        break
                    }
                    if (wrongLanguageSince == 0L) wrongLanguageSince = SystemClock.elapsedRealtime()
                    if (SystemClock.elapsedRealtime() - wrongLanguageSince >= 500L) {
                        wrongLanguage = true
                        break
                    }
                }
                delay(100L)
            }
            if (succeeded) {
                activePreferences = snapshotPreferences()
                updateState { copy(isSwitchingPlayback = false, isReconfiguring = false, playbackChangeSucceeded = true,
                    playbackChangeMessage = "Cambio aplicado. Conservamos tu posición.") }
            } else {
                // Clear before setSource so restoring does not cancel this coroutine halfway through.
                playbackSwitchJob = null
                prepareSource(previous, autoPlay = checkpoint.playWhenReady, live = isLive, startPositionMs = checkpoint.startPositionMs,
                    preferences = previousPreferences.copy(defaultPlaybackSpeed = checkpoint.speed), selectionParameters = previousParameters,
                    preserveSubtitleChoice = true)
                playbackSwitchJob = coroutineContext[Job]
                updateState { copy(playbackChangeSucceeded = false, playbackChangeMessage = if (wrongPosition)
                    "La nueva fuente no pudo conservar el minuto. Volvimos a la anterior."
                    else if (wrongLanguage)
                    "Esta fuente no ofrece el idioma elegido. Volvimos a la anterior."
                    else if (incompatible)
                    "Esta versión tiene otra duración. Volvimos a la fuente anterior."
                    else "No se pudo aplicar el cambio. Volvimos a la fuente anterior.") }
            }
            delay(6_000L)
            updateState { copy(playbackChangeMessage = null) }
        }
    }

    /**
     * Marca la UI como «aplicando nueva configuración». Se limpia cuando Media3 vuelve a
     * READY o, como red de seguridad, al agotarse [settleMs]; así el aviso nunca se queda
     * pegado en equipos lentos.
     */
    private fun beginReconfiguration(exoPlayer: ExoPlayer, settleMs: Long) {
        reconfigureJob?.cancel()
        updateState { copy(isReconfiguring = true, error = null) }
        reconfigureJob = scope.launch {
            delay(settleMs)
            updateState {
                if (exoPlayer.playbackState == Player.STATE_READY) {
                    copy(isReconfiguring = false, isBuffering = false)
                } else {
                    copy(isReconfiguring = false)
                }
            }
        }
    }

    fun selectSubtitleTrack(optionId: String) {
        val selected = _state.value.subtitleTracks.firstOrNull { it.id == optionId } ?: return
        subtitleUserChoice = optionId != HavenTrackSelector.TRACK_OFF
        subtitlesRequestedEnabled = optionId != HavenTrackSelector.TRACK_OFF
        if (subtitlesRequestedEnabled) preferredSubtitleLanguage = selected.languageTag ?: preferredSubtitleLanguage
        val exoPlayer = player as ExoPlayer
        exoPlayer.trackSelectionParameters = HavenTrackSelector.applySubtitleTrack(
            params = exoPlayer.trackSelectionParameters,
            tracks = currentTracks,
            optionId = optionId,
        )
        val enabled = optionId != HavenTrackSelector.TRACK_OFF
        updateState {
            copy(
                subtitlesEnabled = enabled,
                subtitleTracks = subtitleTracks.map { it.copy(selected = it.id == optionId) },
            )
        }
    }

    fun play() {
        if (blockedByQualityLimit()) return
        updateState { copy(sleepTimerExpired = false, playbackChangeMessage = null) }
        player.playWhenReady = true
    }

    fun pause() {
        player.playWhenReady = false
    }

    /** Controla el audio del preview sin cambiar el volumen del reproductor principal. */
    fun setMuted(muted: Boolean) {
        this.muted = muted
        player.volume = if (muted) 0f else 1f
    }

    fun seekTo(positionMs: Long) {
        if (isLive) return
        val duration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
        val target = positionMs.coerceIn(0L, duration ?: Long.MAX_VALUE)
        player.seekTo(target)
        // Publish the requested position immediately instead of waiting for the 500 ms poll.
        updateState { copy(positionMs = target, isEnded = false) }
    }

    /** Reconecta un directo sin reconstruir el player. */
    fun reconnect(resetRetryBudget: Boolean = true) {
        if (resetRetryBudget) {
            liveRetryCount = 0
            liveStallAttempts = 0
            progressMonitor.reset()
            lastVideoFrameAtMs.set(0L)
        }
        val exoPlayer = player as ExoPlayer
        exoPlayer.seekToDefaultPosition()
        exoPlayer.prepare()
        if (isLive) exoPlayer.playWhenReady = true
    }

    /** Detiene la reproducción actual y limpia los ítems para evitar audio en segundo plano. */
    fun stop() {
        sleepDeadlineMs = null
        sleepDurationMinutes = null
        playbackSwitchJob?.cancel()
        playbackSwitchJob = null
        reconfigureJob?.cancel()
        player.playWhenReady = false
        player.stop()
        player.clearMediaItems()
        currentSource = null
        currentTracks = Tracks.EMPTY
        subtitleUserChoice = null
        manualAudioLanguage = null
        subtitlesRequestedEnabled = false
        subtitleOffsetMs.set(0L)
        updateState { PlayerState() }
    }

    fun release() {
        scope.cancel()
        player.release()
    }

    fun setSleepTimer(minutes: Int?) {
        sleepDeadlineMs = SleepTimer.deadline(timerClockMs(), minutes)
        sleepDurationMinutes = minutes.takeIf { sleepDeadlineMs != null }
        updateState { copy(sleepTimerRemainingMs = SleepTimer.remaining(sleepDeadlineMs, timerClockMs()),
            sleepTimerDurationMinutes = sleepDurationMinutes, sleepTimerExpired = false, playbackChangeMessage = null) }
    }

    private fun sourceFactory(headers: Map<String, String>, @Suppress("UNUSED_PARAMETER") format: StreamFormat): MediaSource.Factory {
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setDefaultRequestProperties(headers)
            .setUserAgent(headers["User-Agent"] ?: OkHttpFactory.DEFAULT_USER_AGENT)

        // DefaultMediaSourceFactory soporta HLS, DASH, MP4 Y fusiona subtítulos externos (.vtt / .srt) automáticamente
        return DefaultMediaSourceFactory(dataSourceFactory)
    }

    private fun applyStrictQualityLimit(strict: Boolean) {
        nativeTrackSelector.setParameters(
            nativeTrackSelector.parameters.buildUpon()
                .setExceedVideoConstraintsIfNecessary(!strict)
                .setExceedAudioConstraintsIfNecessary(true)
                .build(),
        )
    }

    private fun blockedByQualityLimit(): Boolean {
        val limit = activePreferences.preferredQuality.maxHeightPx ?: return false
        if (!activePreferences.strictQualityLimit) return false
        // Manifest evidence rejects higher-only progressive sources even during reconfiguration.
        if (HavenTrackSelector.hasOnlyVideoAboveLimit(currentTracks, limit)) return true
        // Rendered size can still describe buffered frames from the previous adaptive selection.
        // A real supported lower variant lets Media3 finish the switch without pausing playback.
        val videoGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
        val hasEligibleVideo = videoGroups.any { group ->
            (0 until group.length).any { index ->
                group.isTrackSupported(index) && group.getTrackFormat(index).height in 1..limit
            }
        }
        return videoGroups.isNotEmpty() && !hasEligibleVideo && !_state.value.isReconfiguring &&
            _state.value.videoHeightPx > limit
    }

    private fun qualityLimitMessage(limit: Int) =
        "Esta fuente solo ofrece video por encima de ${limit}p. Elige otra fuente o cambia la calidad para continuar."

    private fun updateState(transform: PlayerState.() -> PlayerState) {
        _state.update(transform)
    }

    private inner class PlayerListener(private val exoPlayer: ExoPlayer) : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            if (playing && blockedByQualityLimit()) {
                exoPlayer.pause()
                return
            }
            updateState {
                copy(
                    isPlaying = playing,
                    isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING,
                    isEnded = if (playing) false else isEnded,
                    error = if (playing) null else error,
                )
            }
        }

        override fun onRenderedFirstFrame() {
            if (blockedByQualityLimit()) return
            liveRetryCount = 0
            updateState {
                copy(
                    hasRenderedFirstFrame = true,
                    playbackErrorCount = 0,
                    error = null,
                )
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET } ?: 0L
            updateState {
                copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isEnded = playbackState == Player.STATE_ENDED,
                    isReconfiguring = if (isSwitchingPlayback || reconfigureJob?.isActive == true) {
                        isReconfiguring
                    } else if (playbackState == Player.STATE_READY) {
                        false
                    } else {
                        isReconfiguring
                    },
                    durationMs = duration,
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            currentTracks = tracks
            var snapshot = HavenTrackSelector.extract(tracks, exoPlayer.trackSelectionParameters)
            if (snapshot.audioTracks.isNotEmpty() &&
                snapshot.audioTracks.none { it.selected } &&
                exoPlayer.trackSelectionParameters.overrides.values.none { it.type == C.TRACK_TYPE_AUDIO }
            ) {
                val preferredLangs = activePreferences.nativeAudioPriority()
                val fallbackAudio = preferredLangs.firstNotNullOfOrNull { pref ->
                    snapshot.audioTracks.firstOrNull { track ->
                        track.languageTag?.substringBefore('-').equals(pref.substringBefore('-'), ignoreCase = true)
                    }
                } ?: snapshot.audioTracks.first()
                val audioParams = HavenTrackSelector.applyAudioTrack(
                    params = exoPlayer.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                        .build(),
                    tracks = tracks,
                    optionId = fallbackAudio.id,
                )
                if (audioParams != exoPlayer.trackSelectionParameters) {
                    exoPlayer.trackSelectionParameters = audioParams
                    snapshot = HavenTrackSelector.extract(tracks, audioParams)
                }
            }
            val limit = activePreferences.preferredQuality.maxHeightPx
            if (activePreferences.strictQualityLimit && limit != null && HavenTrackSelector.hasOnlyVideoAboveLimit(tracks, limit)) {
                // ExoPlayer can otherwise enter READY with just audio after rejecting every video.
                // Pause (keep the source/tracks) so a deliberate manual quality override can recover.
                exoPlayer.pause()
                updateState { copy(error = qualityLimitMessage(limit),
                    isBuffering = false, isStalled = false, hasRenderedFirstFrame = false,
                    videoQualities = snapshot.videoQualities, audioTracks = snapshot.audioTracks,
                    subtitleTracks = snapshot.subtitleTracks, tracksDetected = true,
                    maxVideoHeightPx = snapshot.maxVideoHeightPx, audioLanguageCount = snapshot.audioLanguageCount) }
                return
            }
            subtitlesRequestedEnabled = AudioSubtitlePolicy.subtitlesRequested(activePreferences, subtitleUserChoice,
                snapshot.audioTracks.firstOrNull { it.selected }?.languageTag)
            // Honor OFF even when an anime provider labels the source as subtitled.
            val available = snapshot.subtitleTracks.filter { it.id != HavenTrackSelector.TRACK_OFF }
            if (!subtitlesRequestedEnabled && C.TRACK_TYPE_TEXT !in exoPlayer.trackSelectionParameters.disabledTrackTypes) {
                exoPlayer.trackSelectionParameters = HavenTrackSelector.applySubtitleTrack(
                    exoPlayer.trackSelectionParameters, tracks, HavenTrackSelector.TRACK_OFF)
            }
            if (subtitlesRequestedEnabled && available.isNotEmpty() && available.none { it.selected }) {
                val target = available.firstOrNull {
                    it.languageTag?.substringBefore('-').equals(
                        preferredSubtitleLanguage?.substringBefore('-'), ignoreCase = true,
                    )
                } ?: available.first()
                val params = HavenTrackSelector.applySubtitleTrack(exoPlayer.trackSelectionParameters, tracks, target.id)
                if (params != exoPlayer.trackSelectionParameters) exoPlayer.trackSelectionParameters = params
            }
            updateState {
                copy(
                    tracksDetected = tracks.groups.isNotEmpty(),
                    subtitlesEnabled = subtitlesRequestedEnabled && snapshot.subtitleTracks.any { it.id != HavenTrackSelector.TRACK_OFF && it.selected },
                    videoQualities = snapshot.videoQualities,
                    audioTracks = snapshot.audioTracks,
                    subtitleTracks = if (subtitlesRequestedEnabled) snapshot.subtitleTracks else snapshot.subtitleTracks.map {
                        it.copy(selected = it.id == HavenTrackSelector.TRACK_OFF)
                    },
                    audioLanguageCount = snapshot.audioLanguageCount,
                    maxVideoHeightPx = snapshot.maxVideoHeightPx,
                )
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width <= 0 || videoSize.height <= 0) return
            val ratio = ((videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height)
                .coerceIn(0.4f, 3.5f)
            updateState { copy(videoAspectRatio = ratio, videoHeightPx = videoSize.height) }
            applyImageEnhancement(activePreferences.imageEnhancement, videoHeightPx = videoSize.height)
            val limit = activePreferences.preferredQuality.maxHeightPx
            if (limit != null && blockedByQualityLimit()) {
                exoPlayer.pause()
                updateState { copy(error = qualityLimitMessage(limit), isBuffering = false, hasRenderedFirstFrame = false) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val cleanMessage = when {
                error.message?.contains("Source error", ignoreCase = true) == true ->
                    "Señal no disponible en este momento"
                else -> error.message ?: "Error de reproducción"
            }
            updateState {
                copy(
                    error = cleanMessage,
                    isBuffering = false,
                    hasRenderedFirstFrame = false,
                    playbackErrorCount = playbackErrorCount + 1,
                )
            }
            if (isLive && liveRetryCount < MAX_LIVE_RETRIES) {
                liveRetryCount += 1
                scope.launch {
                    delay(LIVE_RETRY_DELAY_MS)
                    if (currentSource != null) reconnect(resetRetryBudget = false)
                }
            }
        }
    }

    companion object {
        private const val POSITION_INTERVAL_MS: Long = 500L
        private const val PLAYBACK_SWITCH_TIMEOUT_MS: Long = 20_000L
        private const val QUALITY_SETTLE_MS: Long = 1_400L
        private const val LIVE_RETRY_DELAY_MS: Long = 900L
        private const val MAX_LIVE_RETRIES = 2

        /** Buffer corto y techo de memoria para TV con 1.5–2 GB de RAM. */
        private fun tvLoadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 30_000, 2_000, 4_000)
            .setTargetBufferBytes(16 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
    }
}
