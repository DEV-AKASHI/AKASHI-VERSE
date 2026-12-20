package com.akashiverse.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        WatchHistoryEntity::class,
        PlaylistSourceEntity::class,
        ChannelEntity::class,
        CatalogCacheEntity::class,
        EpisodeWatchEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class HavenDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun iptvDao(): IptvDao
    abstract fun catalogDao(): CatalogDao
    abstract fun episodeWatchDao(): EpisodeWatchDao
    abstract fun librarySyncDao(): LibrarySyncDao
}
