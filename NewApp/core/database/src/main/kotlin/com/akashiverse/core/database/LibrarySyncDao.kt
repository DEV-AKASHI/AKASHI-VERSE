package com.akashiverse.core.database

import androidx.room3.*

/** Atomic application of a public-library merge. No schema or table is added. */
@Dao
interface LibrarySyncDao {
    @Query("SELECT * FROM episode_watch WHERE completed = 1")
    suspend fun allWatched(): List<EpisodeWatchEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putFavorites(items: List<FavoriteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putHistory(items: List<WatchHistoryEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putWatched(items: List<EpisodeWatchEntity>)
    @Query("DELETE FROM favorites WHERE id = :id") suspend fun removeFavorite(id: String)
    @Query("DELETE FROM watch_history WHERE mediaId = :id") suspend fun removeHistory(id: String)
    @Query("DELETE FROM episode_watch WHERE mediaId = :mediaId AND episodeId = :episodeId")
    suspend fun removeWatched(mediaId: String, episodeId: String)

    @Transaction
    suspend fun applyMerge(favorites: List<FavoriteEntity>, history: List<WatchHistoryEntity>, watched: List<EpisodeWatchEntity>,
        removedFavorites: List<String>, removedHistory: List<String>, removedWatched: List<EpisodeWatchEntity>) {
        removedFavorites.forEach { removeFavorite(it) }; removedHistory.forEach { removeHistory(it) }
        removedWatched.forEach { removeWatched(it.mediaId, it.episodeId) }
        putFavorites(favorites); putHistory(history); putWatched(watched)
    }
}
