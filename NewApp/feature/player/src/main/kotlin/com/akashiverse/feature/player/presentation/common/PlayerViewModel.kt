package com.akashiverse.feature.player.presentation.common

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.ExploreRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.domain.usecase.ResolveStreamUseCase
import com.akashiverse.core.domain.usecase.SaveWatchProgressUseCase
import com.akashiverse.core.domain.usecase.ToggleFavoriteUseCase
import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.FavoriteKind
import com.akashiverse.core.model.ImageEnhancementMode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.qualityFor
import com.akashiverse.core.model.audioPriorityFor
import com.akashiverse.core.model.withNetworkPolicy
import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.network.PlaybackConnectionMonitor
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.TitlePlaybackOverride
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.model.audioLanguageCode
import com.akashiverse.core.model.recommendationKey
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.core.player.PlayerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Reproductor VOD sobre el controlador compartido. Reanuda desde el último punto guardado y
 * persiste el progreso periódicamente, al pausar y al salir para no perder avance.
 */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val resolveStreamUseCase: ResolveStreamUseCase,
    private val saveWatchProgressUseCase: SaveWatchProgressUseCase,
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val settingsRepository: SettingsRepository,
    private val controller: HavenPlayerController,
    private val exploreRepository: ExploreRepository? = null,
    private val connectionMonitor: PlaybackConnectionMonitor? = null,
) : ViewModel() {

    private val mediaId: String = savedStateHandle.get<String>(ARG_MEDIA_ID).orEmpty()
    private val initialEpisodeId: String? = savedStateHandle.get<String>(ARG_EPISODE_ID)
    private val title: String? = savedStateHandle.get<String>(ARG_TITLE)
    private val sessionProfileId = settingsRepository.currentProfileId
    private val enhancedSettings = !mediaId.startsWith("explore:")
    private val preferencesFlow get() = if (enhancedSettings) settingsRepository.publicPlaybackPreferences else settingsRepository.playbackPreferences
    private val overridesFlow get() = if (enhancedSettings) settingsRepository.publicTitlePlaybackOverrides else settingsRepository.titlePlaybackOverrides
    private suspend fun updateScopedPreferences(transform: (PlaybackPreferences) -> PlaybackPreferences) {
        if (enhancedSettings && settingsRepository.currentProfileId != sessionProfileId) return
        if (enhancedSettings) settingsRepository.updatePublicPlaybackPreferences(transform)
        else settingsRepository.updatePlaybackPreferences(transform)
    }
    private suspend fun setScopedTitleOverride(id: String, value: TitlePlaybackOverride?) {
        if (enhancedSettings && settingsRepository.currentProfileId != sessionProfileId) return
        if (enhancedSettings) settingsRepository.setPublicTitlePlaybackOverride(id, value)
        else settingsRepository.setTitlePlaybackOverride(id, value)
    }


    private val playback = MutableStateFlow(Playback(activeEpisodeId = initialEpisodeId))
    @Volatile
    private var markedCompleted = false
    private var recommendationsJob: Job? = null
    private var completedPlaybackKey: String? = null
    private var pendingAutoCompletion: PendingEpisodeCompletion? = null
    private var pendingCompletedProgress: WatchProgress? = null
    private var timerExpirySaved = false

    val state: StateFlow<PlayerUiState> = combine(controller.state, playback) { player, local ->
        val currentEpId = local.activeEpisodeId
        val baseTitle = local.detail?.title ?: title
        val currentEpisode = local.detail?.episodes?.firstOrNull { it.id == currentEpId }
        val episodeBadge = currentEpisode?.let { "T${it.season} · Cap. ${it.number}" } ?: currentEpId?.let { id ->
            Regex(":s(\\d+):e(\\d+)").find(id)?.let { m ->
                "T${m.groupValues[1]} · Cap. ${m.groupValues[2]}"
            }
        }
        val effectiveTitle = when {
            baseTitle == null -> episodeBadge
            episodeBadge != null && !baseTitle.contains("Cap.", ignoreCase = true) && !baseTitle.contains("T\\d+\\s*E\\d+".toRegex()) ->
                "$baseTitle · $episodeBadge"
            else -> baseTitle
        }
        val nextEp = computeNextEpisode(local.detail, currentEpId)
        PlayerUiState(
            isLoading = local.isLoading,
            title = effectiveTitle,
            detail = local.detail,
            similarItems = local.similarItems.filter { it.id !in local.hiddenRecommendations && it.recommendationKey() !in local.hiddenRecommendations }.take(12),
            recommendationsLoading = local.recommendationsLoading,
            recommendationsFailed = local.recommendationsFailed,
            recommendationFavoriteIds = local.recommendationFavoriteIds,
            hiddenRecommendationCount = local.hiddenRecommendations.count { it.startsWith(if (mediaId.startsWith("explore:")) "explore:" else "catalog:") },
            canUndoHiddenRecommendation = local.lastHiddenRecommendation != null,
            isFavorite = local.isFavorite,
            sources = local.sources,
            selectedIndex = local.selectedIndex,
            activeEpisodeId = local.activeEpisodeId,
            player = player,
            subtitleFontScale = local.subtitleFontScale,
            subtitleBackground = local.subtitleBackground,
            seekIncrementSeconds = local.seekIncrementSeconds,
            resumeBannerMs = if (local.resumeBannerMs >= 5_000L) local.resumeBannerMs else 0L,
            skipIntroButtonEnabled = local.skipIntroButtonEnabled,
            autoPlayNextEpisode = local.autoPlayNextEpisode,
            postPlaybackRecommendations = local.postPlaybackRecommendations,
            autoNextCountdownSeconds = local.autoNextCountdownSeconds,
            isEpisodic = (currentEpId != null || local.detail?.seasons?.isNotEmpty() == true) &&
                local.detail?.type != MediaType.MOVIE,
            nextEpisodeId = nextEp?.id,
            nextEpisodeLabel = nextEp?.let { "T${it.season} · Cap. ${it.number} — ${it.title}" },
            error = local.error,
            titleOverride = local.titleOverride,
            canSaveConfiguration = local.manualQuality != null || local.manualAudioLanguage != null || local.manualSubtitlesEnabled != null || local.manualSubtitleLanguage != null || local.manualSubtitleStyle != null,
            configurationScope = configurationScopeLabel(inferMediaType(mediaId)),
            configurationSaved = local.configurationSaved,
            enhancedSettings = enhancedSettings,
            settingsOrigin = when {
                local.manualQuality != null || local.manualAudioLanguage != null || local.manualSubtitlesEnabled != null || local.manualSubtitleLanguage != null || local.manualSubtitleStyle != null -> "Ajustes de esta reproducción"
                local.titleOverride != null -> "Configuración de este título"
                else -> "Preferencias de tu perfil"
            },
            preferredAudioLabel = local.effectivePreferences.preferredAudioLanguage,
            connectionNotice = local.connectionNotice,
            networkPolicyLabel = local.networkPolicyLabel,
            controlsTimeoutSeconds = local.effectivePreferences.controlsTimeoutSeconds,
            doubleTapSeekEnabled = local.effectivePreferences.doubleTapSeekEnabled,
            subtitleTextColor = local.effectivePreferences.subtitleTextColor,
            subtitlePosition = local.effectivePreferences.subtitlePosition,
            subtitleOffsetMs = local.effectivePreferences.subtitleOffsetMs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = PlayerUiState(),
    )

    private var prefetchedEpisodeId: String? = null
    private var prefetchedSources: List<com.akashiverse.core.model.StreamSource> = emptyList()

    private var sourceLoadJob: Job? = null
    private var configurationChangeJob: Job? = null
    private var stallJob: Job? = null
    private var prefetchJob: Job? = null

    init {
        if (enhancedSettings && connectionMonitor != null) viewModelScope.launch {
            var previousNetwork: PlaybackNetwork? = null
            connectionMonitor.status.map { it.network }.distinctUntilChanged().collect { network ->
                val changed = previousNetwork != null && previousNetwork != network
                previousNetwork = network
                if (!changed || network == PlaybackNetwork.OFFLINE || settingsRepository.currentProfileId != sessionProfileId ||
                    playback.value.manualQuality != null || !ownsSource(controller.state.value) || controller.state.value.isSwitchingPlayback) return@collect
                val current = controller.state.value
                val preferences = resolvePlaybackPreferences()
                if (preferences.preferredQuality != current.maxQuality) current.currentSource?.let { source ->
                    controller.setSource(source, autoPlay = controller.player.playWhenReady,
                        startPositionMs = controller.player.currentPosition.coerceAtLeast(0L),
                        preferences = preferences.copy(defaultPlaybackSpeed = controller.player.playbackParameters.speed))
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.activeProfile.drop(1).collect { profile ->
                if (profile.id != sessionProfileId) {
                    val outgoing = controller.state.value
                    sourceLoadJob?.cancel()
                    configurationChangeJob?.cancel()
                    prefetchJob?.cancel()
                    if (ownsSource(outgoing)) controller.stop()
                    playback.update { it.copy(isLoading = false, error = "El perfil cambió. Abre el contenido desde su ficha para continuar.") }
                    persistProgress(outgoing)
                }
            }
        }
        viewModelScope.launch {
            controller.state.collect { snapshot ->
                if (settingsRepository.currentProfileId != sessionProfileId) return@collect
                if (snapshot.currentSource != null && playback.value.sources.none {
                        ownsPlaybackSource(it, snapshot.currentSource) }) return@collect
                if (enhancedSettings && snapshot.error != null) connectionMonitor?.recordIssue(sessionProfileId, "La reproducción se interrumpió")
                if (snapshot.sleepTimerExpired && !timerExpirySaved) {
                    timerExpirySaved = true
                    persistProgress(snapshot)
                } else if (!snapshot.sleepTimerExpired) timerExpirySaved = false
                if (!snapshot.isSwitchingPlayback) {
                    val restoredIndex = playback.value.sources.indexOfFirst { it.url == snapshot.currentSource?.url }
                    if (restoredIndex >= 0 && restoredIndex != playback.value.selectedIndex) {
                        playback.update { it.copy(selectedIndex = restoredIndex) }
                    }
                }
                val pending = pendingAutoCompletion
                if (!snapshot.isSwitchingPlayback && pending != null && pending.hasStarted(playback.value.activeEpisodeId,
                        playback.value.sources.getOrNull(playback.value.selectedIndex), snapshot)) {
                    val completedProgress = pendingCompletedProgress
                    pendingAutoCompletion = null
                    pendingCompletedProgress = null
                    libraryRepository.markEpisodeWatched(mediaId, pending.previousEpisodeId, completed = true, profileId = sessionProfileId)
                    completedProgress?.let { saveWatchProgressUseCase(it) }
                }
                if (snapshot.isPlaying) completedPlaybackKey = null
                val completionKey = playback.value.activeEpisodeId ?: mediaId
                if (!snapshot.isSwitchingPlayback && snapshot.isEnded && snapshot.hasRenderedFirstFrame && completedPlaybackKey != completionKey &&
                    snapshot.currentSource?.url == playback.value.sources.getOrNull(playback.value.selectedIndex)?.url) {
                    completedPlaybackKey = completionKey
                    persistProgress(snapshot)
                }
                if (snapshot.isStalled && !snapshot.isLive && !playback.value.isLoading && playback.value.error == null) {
                    if (!tryFallbackServerOnError()) {
                        controller.pause()
                        playback.update { it.copy(error = "Esta fuente no entrega video correctamente. Prueba otro servidor o revisa tu conexión.") }
                    }
                }
            }
        }
        viewModelScope.launch {
            libraryRepository.observeFavorites().collect { favorites ->
                playback.update { it.copy(recommendationFavoriteIds = favorites.map { favorite -> favorite.id }.toSet(),
                    isFavorite = favorites.any { favorite -> favorite.id == mediaId }) }
            }
        }
        viewModelScope.launch {
            settingsRepository.hiddenRecommendations.collect { hidden -> playback.update { it.copy(hiddenRecommendations = hidden) } }
        }
        load()
        loadDetail()
        viewModelScope.launch {
            while (isActive) {
                delay(PROGRESS_INTERVAL_MS)
                persistProgressIfPlaying()
                maybePrefetchNextEpisode()
            }
        }
    }

    private fun maybePrefetchNextEpisode() {
        if (settingsRepository.currentProfileId != sessionProfileId || !ownsSource(controller.state.value)) return
        val current = state.value
        val nextId = current.nextEpisodeId ?: return
        if (!current.autoPlayNextEpisode || nextId == prefetchedEpisodeId) return
        val dur = current.player.durationMs
        if (dur <= 15_000L || current.player.positionMs < (dur * 0.80).toLong()) return
        prefetchedEpisodeId = nextId
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch {
            resolveEpisodeSources(nextId).onSuccess { sources ->
                if (sources.isNotEmpty() && prefetchedEpisodeId == nextId) {
                    prefetchedSources = sources
                }
            }
        }
    }

    private fun loadDetail() {
        if (mediaId.isBlank()) return
        viewModelScope.launch {
            val favorite = libraryRepository.isFavorite(mediaId)
            playback.update { it.copy(isFavorite = favorite) }
            catalogRepository.detail(mediaId).onSuccess { detail ->
                playback.update { it.copy(detail = detail) }
                loadSimilar(detail)
            }.onFailure {
                playback.update { it.copy(recommendationsLoading = false, recommendationsFailed = true) }
            }
        }
    }

    private fun loadSimilar(detail: MediaDetail) {
        recommendationsJob?.cancel()
        recommendationsJob = viewModelScope.launch {
            playback.update { it.copy(recommendationsLoading = true, recommendationsFailed = false) }
            try {
            val result = withTimeoutOrNull(8000L) { if (detail.id.startsWith("explore:")) {
                exploreRepository?.getRecommendations(
                    mediaId = detail.id,
                    genres = detail.genres,
                    title = detail.title,
                    limit = 12,
                )
            } else {
                val primaryGenre = detail.genres.firstOrNull()
                catalogRepository.discover(
                    type = detail.type,
                    genre = primaryGenre,
                    sort = "rating",
                    page = 1,
                )
            } }
            val cached = if (detail.id.startsWith("explore:")) emptyList() else {
                withTimeoutOrNull(1000L) { catalogRepository.observeHome().first().filterNot { it.id.contains(":episodes:") }.flatMap { it.items } }.orEmpty()
            }
            val related = detail.relatedTitles.map { MediaItem(id = it.id, title = it.title, posterUrl = it.posterUrl, year = it.year, type = it.type) }
            val history = libraryRepository.observeHistory().first()
            // Hidden choices are filtered in the exposed state so Undo and Reset can restore them immediately.
            val selected = selectPostPlaybackRecommendations(detail, related + result?.getOrDefault(emptyList()).orEmpty() + cached,
                history, playback.value.recommendationFavoriteIds, emptySet(), limit = 48)
            playback.update { it.copy(similarItems = selected, recommendationsLoading = false,
                recommendationsFailed = selected.isEmpty() && (result == null || result.isFailure)) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { playback.update { it.copy(recommendationsLoading = false, recommendationsFailed = true) } }
        }
    }

    fun retryRecommendations() {
        playback.value.detail?.let(::loadSimilar) ?: loadDetail()
    }

    fun toggleRecommendationFavorite(id: String) {
        val item = playback.value.similarItems.firstOrNull { it.id == id } ?: return
        viewModelScope.launch { toggleFavoriteUseCase(Favorite(id = item.id, kind = FavoriteKind.VOD, title = item.title, imageUrl = item.posterUrl)) }
    }

    fun hideRecommendation(id: String) {
        val item = playback.value.similarItems.firstOrNull { it.id == id } ?: return
        val key = item.recommendationKey()
        playback.update { it.copy(lastHiddenRecommendation = key) }
        viewModelScope.launch { settingsRepository.setRecommendationHidden(key, true) }
    }

    fun undoHiddenRecommendation() {
        val key = playback.value.lastHiddenRecommendation ?: return
        playback.update { it.copy(lastHiddenRecommendation = null) }
        viewModelScope.launch { settingsRepository.setRecommendationHidden(key, false) }
    }

    fun restoreRecommendations() {
        playback.update { it.copy(lastHiddenRecommendation = null) }
        viewModelScope.launch { settingsRepository.restoreHiddenRecommendations() }
    }

    fun replay() {
        markedCompleted = false
        completedPlaybackKey = null
        controller.seekTo(0L)
        controller.play()
    }

    fun toggleFavorite() {
        val detail = playback.value.detail ?: return
        viewModelScope.launch {
            toggleFavoriteUseCase(
                Favorite(
                    id = detail.id,
                    kind = FavoriteKind.VOD,
                    title = detail.title,
                    imageUrl = detail.posterUrl,
                ),
            )
            playback.update { it.copy(isFavorite = libraryRepository.isFavorite(detail.id)) }
        }
    }

    fun load(preserveCurrentPosition: Boolean = false) {
        if (settingsRepository.currentProfileId != sessionProfileId) return
        val outgoing = controller.state.value
        val recover = preserveCurrentPosition && ownsSource(outgoing)
        val recoveryPosition = if (recover) controller.player.currentPosition.coerceAtLeast(outgoing.positionMs) else null
        val recoveryPlay = controller.player.playWhenReady
        val recoverySpeed = controller.player.playbackParameters.speed
        configurationChangeJob?.cancel()
        val targetId = playback.value.activeEpisodeId
        if (mediaId.isBlank() && targetId.isNullOrBlank()) {
            playback.update { it.copy(isLoading = false, error = MISSING_ID) }
            return
        }
        sourceLoadJob?.cancel()
        sourceLoadJob = viewModelScope.launch {
            playback.update { it.copy(isLoading = true, error = null) }
            val resolvedPrefs = resolvePlaybackPreferences()
            val effectivePrefs = if (recover) resolvedPrefs.copy(defaultPlaybackSpeed = recoverySpeed) else resolvedPrefs
            val resumeMs = recoveryPosition ?: if (effectivePrefs.rememberPlaybackPosition) resolveResumePositionMs() else 0L
            resolveEpisodeSources(targetId ?: mediaId).fold(
                onSuccess = { rawSources ->
                    val sources = prioritizePlaybackSources(rawSources, effectivePrefs)
                    val first = sources.firstOrNull()
                    if (first == null) {
                        playback.update { it.copy(isLoading = false, error = NO_SOURCES) }
                    } else {
                        playback.update {
                            it.copy(
                                isLoading = false,
                                sources = sources,
                                selectedIndex = 0,
                                triedSourceIndices = setOf(0),
                                subtitleFontScale = effectivePrefs.subtitleFontScale,
                                subtitleBackground = effectivePrefs.subtitleBackground,
                                seekIncrementSeconds = effectivePrefs.seekIncrementSeconds,
                                resumeBannerMs = if (resumeMs >= 5_000L) resumeMs else 0L,
                                skipIntroButtonEnabled = effectivePrefs.skipIntroButtonEnabled,
                                autoPlayNextEpisode = effectivePrefs.autoPlayNextEpisode,
                                postPlaybackRecommendations = effectivePrefs.postPlaybackRecommendations,
                                autoNextCountdownSeconds = effectivePrefs.autoNextCountdownSeconds,
                                error = null,
                            )
                        }
                        controller.setMuted(false)
                        controller.setSource(
                            source = first,
                            autoPlay = if (recover) recoveryPlay else true,
                            startPositionMs = resumeMs,
                            preferences = effectivePrefs,
                        )
                        if (kotlin.math.abs(effectivePrefs.defaultPlaybackSpeed - 1.0f) > 0.01f) {
                            controller.setPlaybackSpeed(effectivePrefs.defaultPlaybackSpeed)
                        }
                    }
                },
                onFailure = { error ->
                    if (enhancedSettings) connectionMonitor?.recordIssue(sessionProfileId, "No se pudo conectar con la fuente")
                    playback.update {
                        it.copy(isLoading = false, error = error.message ?: RESOLVE_ERROR)
                    }
                },
            )
        }
    }

    /** Cambio de servidor/fuente: reutiliza el player, conserva posición y permite guardar el idioma para el título. */
    fun selectSource(index: Int) {
        val source = playback.value.sources.getOrNull(index) ?: return
        if (index == playback.value.selectedIndex || controller.state.value.isSwitchingPlayback) return
        configurationChangeJob?.cancel()
        configurationChangeJob = viewModelScope.launch {
            val prefs = resolvePlaybackPreferences()
            val requestedLanguage = audioLanguageCode(source.language)
            if (!controller.switchSource(source, prefs.copy(
                    preferredAudioLanguage = requestedLanguage ?: prefs.preferredAudioLanguage,
                    effectiveAudioLanguages = requestedLanguage?.let { listOf(it) } ?: prefs.effectiveAudioLanguages),
                    expectedAudioLanguage = requestedLanguage)) return@launch
            playback.update {
                it.copy(
                    selectedIndex = index,
                    triedSourceIndices = setOf(index),
                    configurationSaved = false,
                    error = null,
                )
            }
            val applied = controller.state.first { !it.isSwitchingPlayback }
            if (applied.currentSource?.url == source.url) {
                playback.update { it.copy(manualAudioLanguage =
                    applied.audioTracks.firstOrNull { track -> track.selected }?.languageTag
                        ?: it.manualAudioLanguage) }
            }
        }
    }

    fun selectVideoQuality(optionId: String) {
        if (controller.state.value.isSwitchingPlayback) return
        val option = controller.state.value.videoQualities.firstOrNull { it.id == optionId } ?: return
        if (!controller.selectVideoQuality(optionId)) return
        configurationChangeJob?.cancel()
        configurationChangeJob = viewModelScope.launch {
            val applied = controller.state.first { !it.isSwitchingPlayback }
            if (applied.playbackChangeSucceeded == true) {
                playback.update { it.copy(manualQuality = VideoQualityPreference.fromVideoHeight(option.heightPx)
                    ?: VideoQualityPreference.AUTO, configurationSaved = false) }
            }
        }
    }

    fun setSleepTimer(minutes: Int?) { controller.setSleepTimer(minutes) }

    fun updateSubtitleStyle(style: TitlePlaybackOverride) {
        if (!enhancedSettings || controller.state.value.isSwitchingPlayback) return
        val current = playback.value.effectivePreferences
        val updated = current.copy(
            subtitleFontScale = style.subtitleFontScale?.coerceIn(0.75f, 1.75f) ?: current.subtitleFontScale,
            subtitleBackground = style.subtitleBackground ?: current.subtitleBackground,
            subtitleTextColor = style.subtitleTextColor ?: current.subtitleTextColor,
            subtitlePosition = style.subtitlePosition ?: current.subtitlePosition,
            subtitleOffsetMs = style.subtitleOffsetMs?.coerceIn(-10_000, 10_000) ?: current.subtitleOffsetMs)
        controller.setSubtitleOffset(updated.subtitleOffsetMs)
        playback.update { it.copy(effectivePreferences = updated, subtitleFontScale = updated.subtitleFontScale,
            subtitleBackground = updated.subtitleBackground, configurationSaved = false,
            manualSubtitleStyle = TitlePlaybackOverride(subtitleFontScale = updated.subtitleFontScale,
                subtitleBackground = updated.subtitleBackground, subtitleTextColor = updated.subtitleTextColor,
                subtitlePosition = updated.subtitlePosition, subtitleOffsetMs = updated.subtitleOffsetMs)) }
    }

    fun saveConfigurationGlobally() {
        if (controller.state.value.isSwitchingPlayback) return
        val session = playback.value
        viewModelScope.launch {
            val effective = resolvePlaybackPreferences()
            updateScopedPreferences { current ->
                val audio = session.manualAudioLanguage ?: effective.preferredAudioLanguage
                current.copy(preferredQuality = effective.preferredQuality,
                    movieAudioLanguage = if (inferMediaType(mediaId) == MediaType.MOVIE) audio else current.movieAudioLanguage,
                    seriesAudioLanguage = if (inferMediaType(mediaId) == MediaType.SERIES) audio else current.seriesAudioLanguage,
                    animeAudioLanguage = if (inferMediaType(mediaId) == MediaType.ANIME) audio else current.animeAudioLanguage,
                    audioLanguagePriorities = if ((session.manualAudioLanguage != null || session.titleOverride?.audioLanguage != null) &&
                        inferMediaType(mediaId) != null && audio != null) {
                        val type = requireNotNull(inferMediaType(mediaId))
                        val priority = if (audio == "original") listOf("original") else
                            (listOf(audio) + current.audioPriorityFor(type).filterNot { code -> code == audio || code == "original" }).take(4) + "original"
                        current.audioLanguagePriorities + (type to priority)
                    } else current.audioLanguagePriorities,
                    subtitlesEnabled = effective.subtitlesEnabled, preferredSubtitleLanguage = effective.preferredSubtitleLanguage,
                    subtitleFontScale = effective.subtitleFontScale, subtitleBackground = effective.subtitleBackground,
                    subtitleTextColor = effective.subtitleTextColor, subtitlePosition = effective.subtitlePosition,
                    subtitleOffsetMs = effective.subtitleOffsetMs)
            }
            setScopedTitleOverride(mediaId, null)
            playback.update { it.copy(titleOverride = null, manualQuality = null, manualAudioLanguage = null,
                manualSubtitlesEnabled = null, manualSubtitleLanguage = null, manualSubtitleStyle = null, configurationSaved = true) }
            delay(CONFIGURATION_CONFIRM_MS)
            playback.update { it.copy(configurationSaved = false) }
        }
    }

    fun setMaxVideoQuality(quality: VideoQualityPreference) {
        if (controller.state.value.isSwitchingPlayback) return
        controller.setMaxVideoQuality(quality)
        playback.update { it.copy(manualQuality = quality, configurationSaved = false) }
    }

    fun selectAudioTrack(optionId: String) {
        if (optionId.startsWith(SOURCE_AUDIO_PREFIX)) {
            optionId.removePrefix(SOURCE_AUDIO_PREFIX).toIntOrNull()?.let(::selectSource)
            return
        }
        val option = controller.state.value.audioTracks.firstOrNull { it.id == optionId } ?: return
        if (!controller.selectAudioTrack(optionId)) return
        configurationChangeJob?.cancel()
        configurationChangeJob = viewModelScope.launch {
            val applied = controller.state.first { !it.isSwitchingPlayback }
            if (applied.playbackChangeSucceeded == true && applied.audioTracks.any { it.id == optionId && it.selected }) {
                playback.update { it.copy(manualAudioLanguage = option.languageTag, configurationSaved = false) }
            }
        }
    }

    /**
     * Fija la calidad/idioma elegidos para **todo** el título. Si es una serie o anime,
     * el override se guarda contra el `mediaId` del contenedor y se reaplica en cada episodio.
     */
    fun saveConfigurationForTitle() {
        if (controller.state.value.isSwitchingPlayback) return
        if (mediaId.isBlank()) return
        val manual = playback.value
        val override = TitlePlaybackOverride(
            audioLanguage = manual.manualAudioLanguage ?: manual.titleOverride?.audioLanguage,
            preferredQuality = manual.manualQuality ?: manual.titleOverride?.preferredQuality,
            subtitlesEnabled = manual.manualSubtitlesEnabled ?: manual.titleOverride?.subtitlesEnabled,
            subtitleLanguage = manual.manualSubtitleLanguage ?: manual.titleOverride?.subtitleLanguage,
            subtitleFontScale = manual.manualSubtitleStyle?.subtitleFontScale ?: manual.titleOverride?.subtitleFontScale,
            subtitleBackground = manual.manualSubtitleStyle?.subtitleBackground ?: manual.titleOverride?.subtitleBackground,
            subtitleTextColor = manual.manualSubtitleStyle?.subtitleTextColor ?: manual.titleOverride?.subtitleTextColor,
            subtitlePosition = manual.manualSubtitleStyle?.subtitlePosition ?: manual.titleOverride?.subtitlePosition,
            subtitleOffsetMs = manual.manualSubtitleStyle?.subtitleOffsetMs ?: manual.titleOverride?.subtitleOffsetMs,
        )
        if (override.isEmpty) return
        viewModelScope.launch {
            setScopedTitleOverride(mediaId, override)
            playback.update {
                it.copy(
                    titleOverride = override,
                    manualQuality = null,
                    manualAudioLanguage = null,
                    manualSubtitlesEnabled = null,
                    manualSubtitleLanguage = null,
                    manualSubtitleStyle = null,
                    configurationSaved = true,
                )
            }
            delay(CONFIGURATION_CONFIRM_MS)
            playback.update { it.copy(configurationSaved = false) }
        }
    }

    /** Devuelve el título a las preferencias globales. */
    fun clearTitleConfiguration() {
        if (controller.state.value.isSwitchingPlayback) return
        if (mediaId.isBlank()) return
        viewModelScope.launch {
            setScopedTitleOverride(mediaId, null)
            playback.update {
                it.copy(
                    titleOverride = null,
                    manualQuality = null,
                    manualAudioLanguage = null,
                    manualSubtitlesEnabled = null,
                    manualSubtitleLanguage = null,
                    manualSubtitleStyle = null,
                    configurationSaved = false,
                )
            }
            val global = resolvePlaybackPreferences()
            val current = controller.state.value
            current.currentSource?.let { source ->
                controller.setSource(
                    source = source,
                    autoPlay = controller.player.playWhenReady,
                    startPositionMs = current.positionMs,
                    preferences = global,
                )
            }
        }
    }

    fun selectSubtitleTrack(optionId: String) {
        if (controller.state.value.isSwitchingPlayback) return
        val track = controller.state.value.subtitleTracks.firstOrNull { it.id == optionId } ?: return
        controller.selectSubtitleTrack(optionId)
        playback.update {
            it.copy(
                manualSubtitlesEnabled = optionId != "off",
                manualSubtitleLanguage = track.languageTag ?: it.manualSubtitleLanguage,
                configurationSaved = false,
            )
        }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        if (controller.state.value.isSwitchingPlayback) return
        if (enabled && controller.state.value.subtitleTracks.none { it.id != "off" }) return
        controller.setSubtitlesEnabled(enabled)
        playback.update { it.copy(manualSubtitlesEnabled = enabled, configurationSaved = false) }
    }

    fun setPlaybackSpeed(speed: Float) {
        if (controller.state.value.isSwitchingPlayback) return
        controller.setPlaybackSpeed(speed)
    }

    fun setImageEnhancement(mode: ImageEnhancementMode) {
        controller.setImageEnhancement(mode)
        viewModelScope.launch {
            updateScopedPreferences { it.copy(imageEnhancement = mode) }
        }
    }

    fun playEpisode(targetEpisodeId: String) = switchEpisode(targetEpisodeId, automatic = false)

    fun playAutomaticNextEpisode(targetEpisodeId: String) {
        if (controller.state.value.sleepTimerExpired) return
        if (computeNextEpisode(playback.value.detail, playback.value.activeEpisodeId)?.id != targetEpisodeId) return
        switchEpisode(targetEpisodeId, automatic = true)
    }

    private fun switchEpisode(targetEpisodeId: String, automatic: Boolean) {
        if (controller.state.value.isSwitchingPlayback) return
        configurationChangeJob?.cancel()
        val outgoingId = playback.value.activeEpisodeId
        val outgoing = controller.state.value
        pendingAutoCompletion = if (automatic && outgoingId != null && outgoingId != targetEpisodeId &&
            outgoing.hasRenderedFirstFrame && outgoing.error == null) PendingEpisodeCompletion(outgoingId, targetEpisodeId) else null
        pendingCompletedProgress = pendingAutoCompletion?.let {
            if (outgoing.durationMs > 0) WatchProgress(mediaId, outgoingId, outgoing.durationMs,
                outgoing.durationMs, System.currentTimeMillis(), profileId = sessionProfileId) else null
        }
        sourceLoadJob?.cancel()
        sourceLoadJob = viewModelScope.launch {
            markedCompleted = false
            completedPlaybackKey = null
            controller.stop()
            playback.update {
                it.copy(
                    activeEpisodeId = targetEpisodeId,
                    isLoading = true,
                    error = null,
                    resumeBannerMs = 0L,
                    configurationSaved = false,
                )
            }
            val effectivePrefs = resolvePlaybackPreferences()
            val cached = if (targetEpisodeId == prefetchedEpisodeId && prefetchedSources.isNotEmpty()) {
                Result.success(prefetchedSources)
            } else {
                resolveEpisodeSources(targetEpisodeId)
            }
            prefetchedEpisodeId = null
            prefetchedSources = emptyList()
            cached.fold(
                onSuccess = { rawSources ->
                    val sources = prioritizePlaybackSources(rawSources, effectivePrefs)
                    val first = sources.firstOrNull()
                    if (first == null) {
                        playback.update { it.copy(isLoading = false, error = NO_SOURCES) }
                    } else {
                        playback.update {
                            it.copy(
                                isLoading = false,
                                sources = sources,
                                selectedIndex = 0,
                                triedSourceIndices = setOf(0),
                                subtitleFontScale = effectivePrefs.subtitleFontScale,
                                subtitleBackground = effectivePrefs.subtitleBackground,
                                autoPlayNextEpisode = effectivePrefs.autoPlayNextEpisode,
                                autoNextCountdownSeconds = effectivePrefs.autoNextCountdownSeconds,
                                error = null,
                            )
                        }
                        controller.setMuted(false)
                        controller.setSource(
                            source = first,
                            autoPlay = true,
                            startPositionMs = 0L,
                            preferences = effectivePrefs,
                        )
                    }
                },
                onFailure = { error ->
                    playback.update {
                        it.copy(isLoading = false, error = error.message ?: RESOLVE_ERROR)
                    }
                },
            )
        }
    }

    /** Evita que un proveedor lento deje el overlay de carga indefinidamente. */
    private suspend fun resolveEpisodeSources(episodeId: String): Result<List<StreamSource>> =
        withTimeoutOrNull(SOURCE_RESOLVE_TIMEOUT_MS) {
            resolveStreamUseCase(episodeId)
        } ?: Result.failure(IllegalStateException(SOURCE_TIMEOUT))

    /**
     * Combina preferencias globales + override del título. El override manda siempre:
     * si el usuario fijó japonés y 1080p para un anime, todos sus episodios arrancan así.
     */
    private suspend fun resolvePlaybackPreferences(): PlaybackPreferences {
        val global = preferencesFlow.first()
        val override = if (mediaId.isBlank()) {
            null
        } else {
            overridesFlow.first()[mediaId]
        }
        playback.update { it.copy(titleOverride = override) }
        val session = playback.value
        val base = global.withTitleOverride(override, inferMediaType(mediaId))
        val style = session.manualSubtitleStyle
        val effective = base.copy(
            preferredQuality = session.manualQuality ?: base.preferredQuality,
            preferredAudioLanguage = session.manualAudioLanguage ?: base.preferredAudioLanguage,
            effectiveAudioLanguages = session.manualAudioLanguage?.let { listOf(it) } ?: base.effectiveAudioLanguages,
            subtitlesEnabled = session.manualSubtitlesEnabled ?: base.subtitlesEnabled,
            preferredSubtitleLanguage = session.manualSubtitleLanguage ?: base.preferredSubtitleLanguage,
            subtitleFontScale = style?.subtitleFontScale ?: base.subtitleFontScale,
            subtitleBackground = style?.subtitleBackground ?: base.subtitleBackground,
            subtitleTextColor = style?.subtitleTextColor ?: base.subtitleTextColor,
            subtitlePosition = style?.subtitlePosition ?: base.subtitlePosition,
            subtitleOffsetMs = style?.subtitleOffsetMs ?: base.subtitleOffsetMs,
        )
        val network = connectionMonitor?.currentNetwork() ?: PlaybackNetwork.OTHER
        val resolved = if (enhancedSettings && session.manualQuality == null) effective.withNetworkPolicy(network) else effective.copy(strictQualityLimit = false)
        playback.update { it.copy(effectivePreferences = resolved, subtitleFontScale = resolved.subtitleFontScale,
            subtitleBackground = resolved.subtitleBackground, networkPolicyLabel = if (enhancedSettings) {
                val name = when (network) {
                    PlaybackNetwork.WIFI -> "Wi-Fi"
                    PlaybackNetwork.MOBILE -> "Datos móviles"
                    PlaybackNetwork.TV -> "TV"
                    PlaybackNetwork.OFFLINE -> "Sin conexión de red"
                    PlaybackNetwork.OTHER -> "Conexión actual"
                }
                "$name · ${if (session.manualQuality != null) "Calidad manual" else "Límite de tu perfil"}: ${resolved.preferredQuality.label}"
            } else null, connectionNotice = if (enhancedSettings && global.warnOnMobileData && network == PlaybackNetwork.MOBILE)
                "Usando datos móviles · " + resolved.preferredQuality.label else null) }
        return resolved
    }

    private fun inferMediaType(id: String): MediaType? = when {
        id.contains(":anime:", ignoreCase = true) || id.startsWith("anime", ignoreCase = true) -> MediaType.ANIME
        id.contains(":series:", ignoreCase = true) || id.startsWith("series", ignoreCase = true) -> MediaType.SERIES
        id.contains(":movie:", ignoreCase = true) || id.startsWith("movie", ignoreCase = true) -> MediaType.MOVIE
        else -> null
    }

    fun togglePlayPause() {
        val snapshot = controller.state.value
        if (snapshot.isPlaying) {
            controller.pause()
            viewModelScope.launch { persistProgress(snapshot) }
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        controller.seekTo(positionMs)
    }

    fun retry() {
        // Resolve again: signed URLs can expire, and the previous source may have been rejected.
        load(preserveCurrentPosition = true)
    }

    fun stopPlayback() {
        configurationChangeJob?.cancel()
        sourceLoadJob?.cancel()
        prefetchJob?.cancel()
        stallJob?.cancel()
        val snapshot = controller.state.value
        if (settingsRepository.currentProfileId != sessionProfileId || !ownsSource(snapshot)) return
        if (mediaId.isNotBlank() && snapshot.durationMs > 0L && snapshot.positionMs >= MIN_PROGRESS_MS) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                persistProgress(snapshot)
            }
        }
        controller.stop()
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }

    private suspend fun resolveResumePositionMs(): Long {
        if (mediaId.isBlank()) return 0L
        return computeResumePositionMs(libraryRepository.getProgress(mediaId), playback.value.activeEpisodeId)
    }

    private suspend fun persistProgressIfPlaying() {
        val current = controller.state.value
        if (!current.isPlaying || settingsRepository.currentProfileId != sessionProfileId || !ownsSource(current)) return
        persistProgress(current)
    }

    private fun ownsSource(snapshot: PlayerState): Boolean =
        ownsPlaybackSource(playback.value.sources.getOrNull(playback.value.selectedIndex), snapshot.currentSource)

    private suspend fun persistProgress(snapshot: PlayerState) {
        if (!ownsSource(snapshot) || snapshot.isSwitchingPlayback || mediaId.isBlank() || snapshot.durationMs <= 0L || snapshot.positionMs < MIN_PROGRESS_MS) {
            return
        }
        val activeEpId = playback.value.activeEpisodeId
        saveWatchProgressUseCase(
            WatchProgress(
                mediaId = mediaId,
                episodeId = activeEpId,
                positionMs = snapshot.positionMs,
                durationMs = snapshot.durationMs,
                updatedAt = System.currentTimeMillis(),
                profileId = sessionProfileId,
            ),
        )
        if (!markedCompleted && !activeEpId.isNullOrBlank() && isEpisodeCompleted(snapshot.positionMs, snapshot.durationMs)) {
            markedCompleted = true
            libraryRepository.markEpisodeWatched(mediaId, activeEpId, completed = true, profileId = sessionProfileId)
        }
    }

    /** Reintento inteligente: prueba el siguiente servidor disponible antes de mostrar error definitivo. */
    fun tryFallbackServerOnError(): Boolean {
        if (settingsRepository.currentProfileId != sessionProfileId) return false
        if (controller.state.value.isSwitchingPlayback) return true // Transaction owns recovery.
        val outgoing = controller.state.value
        val keepPosition = controller.player.currentPosition.coerceAtLeast(outgoing.positionMs)
        val keepPlaying = controller.player.playWhenReady
        val keepSpeed = controller.player.playbackParameters.speed
        val local = playback.value
        if (local.triedSourceIndices.size >= MAX_AUTO_SOURCE_RETRIES + 1) return false
        val nextIndex = local.sources.indices.firstOrNull { it !in local.triedSourceIndices } ?: return false
        val nextSource = local.sources.getOrNull(nextIndex) ?: return false
        playback.update {
            it.copy(
                selectedIndex = nextIndex,
                triedSourceIndices = it.triedSourceIndices + nextIndex,
                error = null,
            )
        }
        viewModelScope.launch {
            val prefs = resolvePlaybackPreferences()
            if (settingsRepository.currentProfileId != sessionProfileId) return@launch
            controller.setSource(
                source = nextSource,
                autoPlay = keepPlaying,
                startPositionMs = keepPosition.coerceAtLeast(0L),
                preferences = prefs.copy(defaultPlaybackSpeed = keepSpeed),
            )
        }
        return true
    }

    private fun computeNextEpisode(detail: MediaDetail?, currentEpId: String?): com.akashiverse.core.model.Episode? {
        val episodes = detail?.seasons?.sortedBy { it.number }?.flatMap { it.episodes.sortedBy { episode -> episode.number } }
            ?.distinctBy { it.id }?.takeIf { it.isNotEmpty() }
            ?: detail?.episodes.orEmpty()
        if (episodes.isEmpty()) return null
        if (currentEpId.isNullOrBlank()) return episodes.getOrNull(1)
        val idx = episodes.indexOfFirst { it.id == currentEpId }
        return if (idx >= 0) episodes.getOrNull(idx + 1) else null
    }

    private data class Playback(
        val activeEpisodeId: String? = null,
        val isLoading: Boolean = true,
        val detail: MediaDetail? = null,
        val isFavorite: Boolean = false,
        val similarItems: List<MediaItem> = emptyList(),
        val recommendationsLoading: Boolean = true,
        val recommendationsFailed: Boolean = false,
        val recommendationFavoriteIds: Set<String> = emptySet(),
        val hiddenRecommendations: Set<String> = emptySet(),
        val lastHiddenRecommendation: String? = null,
        val sources: List<StreamSource> = emptyList(),
        val selectedIndex: Int = 0,
        val triedSourceIndices: Set<Int> = emptySet(),
        val subtitleFontScale: Float = 1.0f,
        val subtitleBackground: com.akashiverse.core.model.SubtitleBackgroundStyle =
            com.akashiverse.core.model.SubtitleBackgroundStyle.SEMI_TRANSPARENT,
        val seekIncrementSeconds: Int = 10,
        val resumeBannerMs: Long = 0L,
        val skipIntroButtonEnabled: Boolean = true,
        val autoPlayNextEpisode: Boolean = true,
        val postPlaybackRecommendations: Boolean = true,
        val autoNextCountdownSeconds: Int = 15,
        val error: String? = null,
        val titleOverride: TitlePlaybackOverride? = null,
        val manualQuality: VideoQualityPreference? = null,
        val manualSubtitlesEnabled: Boolean? = null,
        val manualSubtitleLanguage: String? = null,
        val manualAudioLanguage: String? = null,
        val configurationSaved: Boolean = false,
        val manualSubtitleStyle: TitlePlaybackOverride? = null,
        val effectivePreferences: PlaybackPreferences = PlaybackPreferences(),
        val connectionNotice: String? = null,
        val networkPolicyLabel: String? = null,
    )

    companion object {
        const val ARG_MEDIA_ID = "mediaId"
        const val ARG_EPISODE_ID = "episodeId"
        const val ARG_TITLE = "title"

        private const val PROGRESS_INTERVAL_MS = 5_000L
        private const val MIN_PROGRESS_MS = 1_000L
        private const val RESUME_MIN_MS = 5_000L
        private const val RESUME_MAX_RATIO = 0.95
        private const val COMPLETED_RATIO = 0.90
        private const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        private const val MAX_AUTO_SOURCE_RETRIES = 2
        private const val SOURCE_RESOLVE_TIMEOUT_MS = 42_000L
        private const val CONFIGURATION_CONFIRM_MS = 2_500L
        private const val MISSING_ID = "Falta el identificador del contenido"
        private const val NO_SOURCES = "Contenido no disponible en este momento"
        private const val SOURCE_TIMEOUT = "El servidor tardó demasiado en responder. Prueba otro servidor."
        private const val RESOLVE_ERROR = "No pudimos iniciar la reproducción en este momento"

        internal fun isEpisodeCompleted(positionMs: Long, durationMs: Long): Boolean =
            durationMs > 0L && positionMs >= (durationMs * COMPLETED_RATIO).toLong()

        /** Texto del alcance real del override, para no prometer «toda la serie» en una película. */
        internal fun configurationScopeLabel(type: MediaType?): String = when (type) {
            MediaType.MOVIE -> "esta película"
            MediaType.SERIES -> "toda la serie"
            MediaType.ANIME -> "todo el anime"
            MediaType.LIVE, null -> "este contenido"
        }

        internal fun computeResumePositionMs(
            saved: WatchProgress?,
            currentEpisodeId: String?,
        ): Long {
            if (saved == null) return 0L
            if (currentEpisodeId != null && saved.episodeId != null && saved.episodeId != currentEpisodeId) {
                return 0L
            }
            if (saved.positionMs < RESUME_MIN_MS) return 0L
            if (saved.durationMs > 0L && saved.positionMs >= (saved.durationMs * RESUME_MAX_RATIO)) {
                return 0L
            }
            return saved.positionMs
        }
    }
}
