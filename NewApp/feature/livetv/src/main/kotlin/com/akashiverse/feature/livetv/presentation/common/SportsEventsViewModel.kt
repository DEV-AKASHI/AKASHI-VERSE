package com.akashiverse.feature.livetv.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.domain.repository.SportsRepository
import com.akashiverse.core.model.SportsAgendaEvent
import com.akashiverse.core.model.SportsSignalOption
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.network.PlaybackConnectionMonitor
import com.akashiverse.core.player.HavenPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel exclusivo de la sección Deportes.
 * Consume /api/v1/sports/events y /api/v1/sports/resolve sin mezclarse con IptvRepository.
 */
@HiltViewModel
class SportsEventsViewModel @Inject constructor(
    private val sportsRepository: SportsRepository,
    private val controller: HavenPlayerController,
    settingsRepository: SettingsRepository? = null,
    connectionMonitor: PlaybackConnectionMonitor? = null,
) : ViewModel() {

    private val rawEvents = MutableStateFlow<List<SportsAgendaEvent>>(emptyList())
    private val uiInternal = MutableStateFlow(InternalState())
    private var selectionJob: Job? = null
    private val livePlayback = PublicLivePlayback(
        viewModelScope, controller, settingsRepository, connectionMonitor,
        onInvalidated = {
            selectionJob?.cancel()
            clearPlayback()
        },
    )

    val state: StateFlow<SportsEventsUiState> = combine(
        rawEvents,
        uiInternal,
        livePlayback.player,
        livePlayback.preferences,
    ) { events, internal, playerState, preferences ->
        val leagues = events
            .mapNotNull { it.league?.trim()?.takeIf { l -> l.isNotEmpty() } }
            .distinct()
            .sorted()
        val query = normalize(internal.searchQuery)
        val filtered = events.filter { ev ->
            val matchesLeague = internal.selectedLeague == null ||
                ev.league.equals(internal.selectedLeague, ignoreCase = true)
            val matchesQuery = query.isEmpty() ||
                normalize(ev.title).contains(query) ||
                normalize(ev.league.orEmpty()).contains(query)
            matchesLeague && matchesQuery
        }
        SportsEventsUiState(
            isLoading = internal.isLoading,
            events = filtered,
            leagues = leagues,
            selectedLeague = internal.selectedLeague,
            searchQuery = internal.searchQuery,
            agendaDateLabel = internal.agendaDateLabel,
            expandedEventId = internal.expandedEventId,
            activeEventId = internal.activeEventId,
            activeSignalId = internal.activeSignalId,
            activeSignalTitle = internal.activeSignalTitle,
            resolvingSignalId = internal.resolvingSignalId,
            player = playerState,
            error = internal.error ?: playerState.error,
            playbackPreferences = preferences,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SportsEventsUiState(),
    )

    init {
        loadAgenda()
    }

    fun loadAgenda() {
        viewModelScope.launch {
            uiInternal.update { it.copy(isLoading = true, error = null) }
            sportsRepository.getAgenda().fold(
                onSuccess = { events ->
                    val localized = events.map(::localizeEventTime)
                    val dateLabel = localized.firstOrNull { !it.date.isNullOrBlank() }?.date
                        ?.let(::formatAgendaDate)
                    rawEvents.value = localized
                    uiInternal.update {
                        it.copy(
                            isLoading = false,
                            agendaDateLabel = dateLabel,
                        )
                    }
                },
                onFailure = { err ->
                    uiInternal.update {
                        it.copy(
                            isLoading = false,
                            error = err.message ?: "No se pudo cargar la agenda deportiva",
                        )
                    }
                },
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        uiInternal.update { it.copy(searchQuery = query) }
    }

    fun selectLeague(league: String?) {
        uiInternal.update { current ->
            val next = if (current.selectedLeague == league) null else league
            current.copy(selectedLeague = next)
        }
    }

    fun toggleEvent(eventId: String) {
        uiInternal.update { current ->
            val next = if (current.expandedEventId == eventId) null else eventId
            current.copy(expandedEventId = next)
        }
    }

    fun selectSignal(event: SportsAgendaEvent, signal: SportsSignalOption) {
        selectionJob?.cancel()
        val requestedProfile = livePlayback.currentProfileId()
        selectionJob = viewModelScope.launch {
            uiInternal.update {
                it.copy(
                    resolvingSignalId = signal.id,
                    activeEventId = event.id,
                    activeSignalId = signal.id,
                    activeSignalTitle = "${event.title} · ${signal.label}",
                    error = null,
                )
            }

            val direct = signal.directStreamUrl?.takeIf { it.isNotBlank() }
            if (direct != null) {
                if (!livePlayback.play(StreamSource(url = direct, format = direct.toStreamFormat()), requestedProfile)) {
                    clearPlayback()
                    return@launch
                }
                uiInternal.update { it.copy(resolvingSignalId = null) }
                return@launch
            }

            val embed = signal.embedUrl?.takeIf { it.isNotBlank() }
            if (embed == null) {
                uiInternal.update {
                    it.copy(
                        resolvingSignalId = null,
                        error = "Esta señal no tiene enlace disponible. Prueba otra opción del evento.",
                    )
                }
                return@launch
            }

            sportsRepository.resolveSignal(embed).fold(
                onSuccess = { source ->
                    coroutineContext.ensureActive()
                    if (!livePlayback.play(source, requestedProfile)) {
                        clearPlayback()
                        return@launch
                    }
                    uiInternal.update { it.copy(resolvingSignalId = null, error = null) }
                },
                onFailure = { err ->
                    coroutineContext.ensureActive()
                    uiInternal.update {
                        it.copy(
                            resolvingSignalId = null,
                            error = err.message ?: "No se pudo abrir ${signal.label}. Prueba otra señal del evento.",
                        )
                    }
                },
            )
        }
    }

    fun retryActiveSignal() {
        val current = uiInternal.value
        val evId = current.activeEventId ?: return
        val sigId = current.activeSignalId ?: return
        val event = rawEvents.value.firstOrNull { it.id == evId } ?: return
        val signal = event.options.firstOrNull { it.id == sigId } ?: return
        selectSignal(event, signal)
    }

    fun stopPlayback() {
        selectionJob?.cancel()
        livePlayback.stop()
        clearPlayback()
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }

    private fun clearPlayback() {
        uiInternal.update {
            it.copy(
                activeEventId = null,
                activeSignalId = null,
                activeSignalTitle = null,
                resolvingSignalId = null,
                error = null,
            )
        }
    }

    private fun localizeEventTime(event: SportsAgendaEvent): SportsAgendaEvent {
        val iso = event.startTimeIso ?: return event
        return runCatching {
            val zoned = Instant.parse(iso).atZone(ZoneId.systemDefault())
            val localTime = zoned.format(DateTimeFormatter.ofPattern("HH:mm"))
            val localDate = zoned.format(DateTimeFormatter.ISO_LOCAL_DATE)
            event.copy(time = localTime, date = localDate)
        }.getOrDefault(event)
    }

    private fun formatAgendaDate(isoDate: String): String = runCatching {
        val parsed = java.time.LocalDate.parse(isoDate)
        parsed.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-MX")))
    }.getOrDefault(isoDate)

    private fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(DIACRITICS_REGEX, "").trim()
    }

    private fun String.toStreamFormat(): StreamFormat = when {
        contains(".mpd", ignoreCase = true) -> StreamFormat.DASH
        contains(".mp4", ignoreCase = true) -> StreamFormat.MP4
        else -> StreamFormat.HLS
    }

    private data class InternalState(
        val isLoading: Boolean = true,
        val searchQuery: String = "",
        val selectedLeague: String? = null,
        val agendaDateLabel: String? = null,
        val expandedEventId: String? = null,
        val activeEventId: String? = null,
        val activeSignalId: String? = null,
        val activeSignalTitle: String? = null,
        val resolvingSignalId: String? = null,
        val error: String? = null,
    )

    private companion object {
        val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    }
}
