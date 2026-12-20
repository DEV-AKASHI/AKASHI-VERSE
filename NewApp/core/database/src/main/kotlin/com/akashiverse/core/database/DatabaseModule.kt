package com.akashiverse.core.database

import android.content.Context
import androidx.room3.Room
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    private const val DATABASE_NAME = "haven.db"

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `episode_watch` (" +
                    "`mediaId` TEXT NOT NULL, " +
                    "`episodeId` TEXT NOT NULL, " +
                    "`completed` INTEGER NOT NULL, " +
                    "`updated_at` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`mediaId`, `episodeId`))",
            )
        }
    }

    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "ALTER TABLE `iptv_channels` ADD COLUMN `headers` TEXT NOT NULL DEFAULT ''",
            )
        }
    }

    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `catalog_cache` ADD COLUMN `backdrop_url` TEXT")
            connection.execSQL("ALTER TABLE `catalog_cache` ADD COLUMN `overview` TEXT")
            connection.execSQL("ALTER TABLE `catalog_cache` ADD COLUMN `rating` REAL")
            connection.execSQL("ALTER TABLE `catalog_cache` ADD COLUMN `year` INTEGER")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): HavenDatabase =
        Room.databaseBuilder(context, HavenDatabase::class.java, DATABASE_NAME)
            .setDriver(BundledSQLiteDriver())
            .addMigrations(MIGRATION_1_2)
            .addMigrations(MIGRATION_2_3)
            .addMigrations(MIGRATION_3_4)
            .build()

    @Provides
    fun provideFavoriteDao(database: HavenDatabase): FavoriteDao = database.favoriteDao()

    @Provides
    fun provideWatchHistoryDao(database: HavenDatabase): WatchHistoryDao = database.watchHistoryDao()

    @Provides
    fun provideIptvDao(database: HavenDatabase): IptvDao = database.iptvDao()

    @Provides
    fun provideCatalogDao(database: HavenDatabase): CatalogDao = database.catalogDao()

    @Provides
    fun provideEpisodeWatchDao(database: HavenDatabase): EpisodeWatchDao = database.episodeWatchDao()

    @Provides
    fun provideLibrarySyncDao(database: HavenDatabase): LibrarySyncDao = database.librarySyncDao()
}
