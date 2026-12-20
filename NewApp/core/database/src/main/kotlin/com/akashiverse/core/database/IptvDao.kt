package com.akashiverse.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface IptvDao {
    @Query("SELECT * FROM playlist_sources ORDER BY name")
    fun observeSources(): Flow<List<PlaylistSourceEntity>>

    @Query("SELECT * FROM iptv_channels ORDER BY CASE WHEN source_id = 'peliapi:tv' THEN 0 ELSE 1 END, name ASC")
    fun observeAllChannels(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM iptv_channels WHERE group_title = :group ORDER BY CASE WHEN source_id = 'peliapi:tv' THEN 0 ELSE 1 END, name ASC")
    fun observeChannelsByGroup(group: String): Flow<List<ChannelEntity>>

    @Query("SELECT DISTINCT group_title FROM iptv_channels WHERE group_title IS NOT NULL")
    fun observeGroups(): Flow<List<String>>

    @Query("SELECT * FROM playlist_sources WHERE id = :id")
    suspend fun getSource(id: String): PlaylistSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSource(entity: PlaylistSourceEntity)

    @Query("DELETE FROM playlist_sources WHERE id = :id")
    suspend fun deleteSource(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannels(channels: List<ChannelEntity>)

    @Query("DELETE FROM iptv_channels WHERE source_id = :sourceId")
    suspend fun deleteChannels(sourceId: String)

    @Transaction
    suspend fun replaceChannels(sourceId: String, channels: List<ChannelEntity>) {
        deleteChannels(sourceId)
        if (channels.isNotEmpty()) upsertChannels(channels)
    }
}
