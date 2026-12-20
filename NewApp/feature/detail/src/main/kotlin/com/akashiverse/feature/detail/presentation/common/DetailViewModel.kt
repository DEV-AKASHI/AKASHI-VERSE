package com.akashiverse.feature.detail.presentation.common

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.ExploreRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.usecase.DiscoverMediaUseCase
import com.akashiverse.core.domain.usecase.ResolveStreamUseCase
import com.akashiverse.core.domain.usecase.SearchMediaUseCase
import com.akashiverse.core.domain.usecase.ToggleFavoriteUseCase
import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.FavoriteKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Detalle de una obra: temporadas, favorito y resolución de fuentes directas para Media3. */
@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val resolveStreamUseCase: ResolveStreamUseCase,
    private val discoverMediaUseCase: DiscoverMediaUseCase? = null,
    private val searchMediaUseCase: SearchMediaUseCase? = null,
    private val exploreRepository: ExploreRepository? = null,
    private val settingsRepository: com.akashiverse.core.domain.repository.SettingsRepository? = null,
) : ViewModel() {

    constructor(
        savedStateHandle: SavedStateHandle,
        catalogRepository: CatalogRepository,
        libraryRepository: LibraryRepository,
        toggleFavoriteUseCase: ToggleFavoriteUseCase,
        resolveStreamUseCase: ResolveStreamUseCase,
    ) : this(savedStateHandle, catalogRepository, libraryRepository, toggleFavoriteUseCase, resolveStreamUseCase, null, null, null)

    private val mediaId: String = savedStateHandle.get<String>(ARG_MEDIA_ID).orEmpty()
    private var seasonSelectedByUser = false
    private var previewJob: Job? = null

    private val _state = MutableStateFlow(
        DetailUiState(isLoading = mediaId.isNotBlank()),
    )
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    init {
        if (!mediaId.startsWith("explore:")) viewModelScope.launch {
            settingsRepository?.publicPlaybackPreferences?.collect { prefs -> _state.update { it.copy(playbackPreferences = prefs) } }
        }
        if (mediaId.isBlank()) {
            _state.update { it.copy(isLoading = false, error = MISSING_ID) }
        } else {
            viewModelScope.launch {
                libraryRepository.observeCompletedEpisodes(mediaId).collect { completed ->
                    _state.update {
                        it.copy(
                            completedEpisodes = completed,
                            isMovieWatched = mediaId in completed,
                        )
                    }
                }
            }
            viewModelScope.launch {
                libraryRepository.observeHistory().collect { history ->
                    val progress = history.firstOrNull { it.mediaId == mediaId }
                    _state.update { current ->
                        val epId = progress?.episodeId
                        val seasonFromProgress = epId?.let { id ->
                            current.detail?.seasons?.firstOrNull { s -> s.episodes.any { it.id == id } }?.number
                        }
                        current.copy(
                            inProgressEpisodeId = epId,
                            resumePositionMs = progress?.positionMs ?: 0L,
                            selectedSeason = if (seasonSelectedByUser) current.selectedSeason else seasonFromProgress ?: current.selectedSeason,
                        )
                    }
                }
            }
            load()
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            catalogRepository.detail(mediaId).fold(
                onSuccess = { detail ->
                    val favorite = libraryRepository.isFavorite(detail.id)
                    val progress = libraryRepository.getProgress(detail.id)
                    val inProgressSeason = progress?.episodeId?.let { epId ->
                        detail.seasons.firstOrNull { s -> s.episodes.any { it.id == epId } }?.number
                    }
                    _state.update {
                        it.copy(
                            isLoading = false,
                            detail = detail,
                            selectedSeason = it.selectedSeason?.takeIf { number -> seasonSelectedByUser && detail.seasons.any { season -> season.number == number } }
                                ?: inProgressSeason ?: detail.seasons.firstOrNull { season -> season.episodes.any { it.id.startsWith("${detail.id}:s") } }?.number ?: detail.seasons.firstOrNull()?.number,
                            isFavorite = favorite,
                            inProgressEpisodeId = progress?.episodeId,
                            resumePositionMs = progress?.positionMs ?: 0L,
                        )
                    }
                    previewJob?.cancel()
                    if (!isExploreMedia(detail.id) && directTrailerSource(detail.trailerUrl.orEmpty()) == null) {
                        previewJob = launch {
                            try {
                                val preview = withTimeoutOrNull(8500L) { catalogRepository.previewUrl(detail.title, detail.type, detail.year) }
                                if (preview != null && directTrailerSource(preview) != null) {
                                    _state.update { current -> if (current.detail?.id == detail.id)
                                        current.copy(detail = current.detail.copy(trailerUrl = preview)) else current }
                                }
                            } catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { /* Artwork and playback remain available without a verified trailer. */ }
                        }
                    }
                    if (isExploreMedia(detail.id)) {
                        val exploreRepo = exploreRepository
                        if (exploreRepo != null) {
                            launch {
                                exploreRepo.getRecommendations(
                                    mediaId = detail.id,
                                    genres = detail.genres,
                                    title = detail.title,
                                    limit = 16,
                                ).onSuccess { items ->
                                    val filtered = items.filter { it.id != detail.id }
                                    _state.update { it.copy(recommendations = filtered) }
                                }
                            }
                        }
                    } else if (discoverMediaUseCase != null) {
                        launch {
                            val genresToQuery = detail.genres.take(2).ifEmpty { listOf(null) }
                            val collected = linkedMapOf<String, com.akashiverse.core.model.MediaItem>()
                            for (genre in genresToQuery) {
                                discoverMediaUseCase(
                                    type = detail.type,
                                    genre = genre,
                                    page = 1,
                                ).onSuccess { items ->
                                    for (item in items) {
                                        if (item.id != detail.id) {
                                            collected.putIfAbsent(item.id, item)
                                        }
                                    }
                                }
                                if (collected.size >= 16) break
                            }
                            val targetGenres = detail.genres.map { it.lowercase() }.toSet()
                            val sorted = collected.values
                                .sortedWith(
                                    compareByDescending<com.akashiverse.core.model.MediaItem> {
                                        if (it.type == detail.type) 1 else 0
                                    }
                                        .thenByDescending { item ->
                                            val words = item.title.lowercase().split(" ").toSet()
                                            targetGenres.count { g -> words.contains(g) }
                                        }
                                        .thenByDescending { it.rating ?: 0.0 }
                                        .thenByDescending { it.year ?: 0 },
                                )
                                .take(12)
                            _state.update { it.copy(recommendations = sorted) }
                        }
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(isLoading = false, error = error.userMessage(DETAIL_ERROR)) }
                },
            )
        }
    }

    fun selectSeason(number: Int) {
        if (_state.value.seasons.none { it.number == number }) return
        seasonSelectedByUser = true
        _state.update { it.copy(selectedSeason = number) }
    }

    fun setFranchiseOrder(order: FranchiseSortOrder) {
        _state.update { it.copy(franchiseOrder = order) }
    }

    fun openPersonFilmography(personName: String) {
        val clean = personName.trim()
        if (clean.isEmpty()) return
        _state.update {
            it.copy(personFilmography = PersonFilmographyUi(personName = clean, isLoading = true))
        }
        viewModelScope.launch {
            if (isExploreMedia(mediaId)) {
                val exploreRepo = exploreRepository
                if (exploreRepo == null) {
                    _state.update {
                        it.copy(
                            personFilmography = PersonFilmographyUi(
                                personName = clean,
                                isLoading = false,
                                error = "Búsqueda no disponible en Explorar",
                            ),
                        )
                    }
                    return@launch
                }
                exploreRepo.search(clean, page = 1).fold(
                    onSuccess = { items ->
                        _state.update {
                            it.copy(
                                personFilmography = PersonFilmographyUi(
                                    personName = clean,
                                    isLoading = false,
                                    items = items.filter { m -> m.id != mediaId },
                                ),
                            )
                        }
                    },
                    onFailure = { err ->
                        _state.update {
                            it.copy(
                                personFilmography = PersonFilmographyUi(
                                    personName = clean,
                                    isLoading = false,
                                    error = err.message ?: "Sin resultados para $clean",
                                ),
                            )
                        }
                    },
                )
                return@launch
            }

            val useCase = searchMediaUseCase
            if (useCase == null) {
                _state.update {
                    it.copy(
                        personFilmography = PersonFilmographyUi(
                            personName = clean,
                            isLoading = false,
                            error = "Búsqueda de filmografía no disponible",
                        ),
                    )
                }
                return@launch
            }
            useCase(clean, page = 1).fold(
                onSuccess = { items ->
                    _state.update {
                        it.copy(
                            personFilmography = PersonFilmographyUi(
                                personName = clean,
                                isLoading = false,
                                items = items.filter { m -> m.id != mediaId },
                            ),
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            personFilmography = PersonFilmographyUi(
                                personName = clean,
                                isLoading = false,
                                error = err.message ?: "Sin resultados para $clean",
                            ),
                        )
                    }
                },
            )
        }
    }

    private fun isExploreMedia(id: String): Boolean = id.startsWith("explore:")

    fun closePersonFilmography() {
        _state.update { it.copy(personFilmography = null) }
    }

    fun toggleFavorite() {
        val detail = _state.value.detail ?: return
        viewModelScope.launch {
            toggleFavoriteUseCase(
                Favorite(
                    id = detail.id,
                    kind = FavoriteKind.VOD,
                    title = detail.title,
                    imageUrl = detail.posterUrl,
                ),
            )
            _state.update { it.copy(isFavorite = libraryRepository.isFavorite(detail.id)) }
        }
    }

    fun toggleMovieWatched() {
        if (mediaId.isBlank()) return
        val currentlyWatched = _state.value.isMovieWatched
        viewModelScope.launch {
            libraryRepository.markEpisodeWatched(mediaId, mediaId, completed = !currentlyWatched)
        }
    }

    fun toggleEpisodeWatched(episodeId: String) {
        if (mediaId.isBlank() || episodeId.isBlank()) return
        val currentlyWatched = episodeId in _state.value.completedEpisodes
        viewModelScope.launch {
            libraryRepository.markEpisodeWatched(mediaId, episodeId, completed = !currentlyWatched)
        }
    }

    fun toggleSeasonWatched(number: Int) {
        val episodes = _state.value.detail?.seasons?.firstOrNull { it.number == number }?.episodes.orEmpty()
        if (episodes.isEmpty()) return
        val completed = !episodes.all { it.id in _state.value.completedEpisodes }
        viewModelScope.launch { libraryRepository.markEpisodesWatched(mediaId, episodes.map { it.id }, completed) }
    }

    /** Resuelve fuentes del episodio (o de la obra si es película) y deja la primera lista. */
    fun play(episodeId: String? = null) {
        val targetId = episodeId ?: mediaId
        viewModelScope.launch {
            _state.update { it.copy(isResolving = true, streams = emptyList(), error = null) }
            resolveStreamUseCase(targetId).fold(
                onSuccess = { sources ->
                    _state.update {
                        it.copy(
                            isResolving = false,
                            streams = sources,
                            playbackRequest = sources.firstOrNull(),
                            error = if (sources.isEmpty()) NO_SOURCES else null,
                        )
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(isResolving = false, error = error.userMessage(RESOLVE_ERROR))
                    }
                },
            )
        }
    }

    fun consumePlaybackRequest() {
        _state.update { it.copy(playbackRequest = null) }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    private fun Throwable.userMessage(fallback: String): String = message ?: fallback

    companion object {
        const val ARG_MEDIA_ID = "mediaId"

        private const val MISSING_ID = "Falta el identificador del contenido"
        private const val DETAIL_ERROR = "No se pudo cargar el detalle"
        private const val RESOLVE_ERROR = "No pudimos iniciar la reproducción en este momento"
        private const val NO_SOURCES = "Contenido no disponible en este momento"
    }
}
