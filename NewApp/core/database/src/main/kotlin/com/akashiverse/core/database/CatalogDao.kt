package com.akashiverse.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Query("SELECT * FROM catalog_cache ORDER BY section_id, position")
    fun observeAll(): Flow<List<CatalogCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(items: List<CatalogCacheEntity>)

    @Query("UPDATE catalog_cache SET year = :year WHERE media_id = :mediaId AND (year IS NULL OR year = 0)")
    suspend fun updateReleaseYear(mediaId: String, year: Int)

    @Query("DELETE FROM catalog_cache")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(items: List<CatalogCacheEntity>) {
        clear()
        if (items.isNotEmpty()) upsert(items)
    }
}
