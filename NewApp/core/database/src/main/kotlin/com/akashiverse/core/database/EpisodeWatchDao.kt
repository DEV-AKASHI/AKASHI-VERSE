package com.akashiverse.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EpisodeWatchDao {
    @Query("SELECT episodeId FROM episode_watch WHERE mediaId = :mediaId AND completed = 1")
    fun observeCompletedIds(mediaId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: EpisodeWatchEntity)

    @Query("DELETE FROM episode_watch WHERE mediaId = :mediaId AND episodeId = :episodeId")
    suspend fun delete(mediaId: String, episodeId: String)
}
