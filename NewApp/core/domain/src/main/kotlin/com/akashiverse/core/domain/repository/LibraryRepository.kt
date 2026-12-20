package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.WatchProgress
import kotlinx.coroutines.flow.Flow

/** «Mi lista» y «Continuar viendo». */
interface LibraryRepository {
    suspend fun deleteProfileLibrary(profileId: String) { error("No se pudo eliminar la biblioteca del perfil") }
    suspend fun exportPublicLibrary(profileId: String): com.akashiverse.core.model.PublicLibrarySnapshot =
        error("Sincronización no disponible")
    suspend fun mergePublicLibrary(baseLocal: com.akashiverse.core.model.PublicLibrarySnapshot,
        incoming: com.akashiverse.core.model.PublicLibrarySnapshot, profileId: String) {
        error("Sincronización no disponible")
    }
    fun observeFavorites(): Flow<List<Favorite>>
    suspend fun isFavorite(id: String): Boolean
    suspend fun toggleFavorite(favorite: Favorite)
    suspend fun removeFavorite(id: String)
    suspend fun updateFavorite(favorite: Favorite) {
        removeFavorite(favorite.id)
        toggleFavorite(favorite)
    }
    fun observeHistory(): Flow<List<WatchProgress>>
    suspend fun getProgress(mediaId: String): WatchProgress?
    suspend fun saveProgress(progress: WatchProgress)
    suspend fun removeProgress(mediaId: String)
    suspend fun clearHistory()
    fun observeCompletedEpisodes(mediaId: String): Flow<Set<String>>
    suspend fun markEpisodeWatched(mediaId: String, episodeId: String, completed: Boolean, profileId: String? = null)
    suspend fun markEpisodesWatched(mediaId: String, episodeIds: List<String>, completed: Boolean) {
        episodeIds.distinct().forEach { markEpisodeWatched(mediaId, it, completed) }
    }
}
