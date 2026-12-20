package com.akashiverse.core.testing.fake

import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.WatchProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Fake en memoria para tests de favoritos e historial. */
class FakeLibraryRepository(
    favorites: List<Favorite> = emptyList(),
    history: List<WatchProgress> = emptyList(),
) : LibraryRepository {

    private val favoriteState = MutableStateFlow(favorites)
    private val historyState = MutableStateFlow(history)
    private val completedEpisodesState = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    override fun observeFavorites(): Flow<List<Favorite>> = favoriteState

    override suspend fun isFavorite(id: String): Boolean = favoriteState.value.any { it.id == id }

    override suspend fun toggleFavorite(favorite: Favorite) {
        favoriteState.value = if (isFavorite(favorite.id)) {
            favoriteState.value.filterNot { it.id == favorite.id }
        } else {
            favoriteState.value + favorite
        }
    }

    override suspend fun removeFavorite(id: String) {
        favoriteState.value = favoriteState.value.filterNot { it.id == id }
    }

    override fun observeHistory(): Flow<List<WatchProgress>> = historyState

    override suspend fun getProgress(mediaId: String): WatchProgress? =
        historyState.value.firstOrNull { it.mediaId == mediaId }

    override suspend fun saveProgress(progress: WatchProgress) {
        historyState.value = listOf(progress) + historyState.value.filterNot { it.mediaId == progress.mediaId }
    }

    override suspend fun removeProgress(mediaId: String) {
        historyState.value = historyState.value.filterNot { it.mediaId == mediaId }
    }

    override suspend fun clearHistory() {
        historyState.value = emptyList()
    }

    override fun observeCompletedEpisodes(mediaId: String): Flow<Set<String>> =
        completedEpisodesState.map { it[mediaId].orEmpty() }

    override suspend fun markEpisodeWatched(mediaId: String, episodeId: String, completed: Boolean, profileId: String?) {
        val current = completedEpisodesState.value[mediaId].orEmpty()
        val updated = if (completed) current + episodeId else current - episodeId
        completedEpisodesState.value = completedEpisodesState.value + (mediaId to updated)
    }
}
