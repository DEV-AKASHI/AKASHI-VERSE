package com.akashiverse.core.data

import com.akashiverse.core.database.EpisodeWatchDao
import com.akashiverse.core.database.EpisodeWatchEntity
import com.akashiverse.core.database.FavoriteDao
import com.akashiverse.core.database.WatchHistoryDao
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.ProfileLibraryKey
import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.model.*
import com.akashiverse.core.database.LibrarySyncDao
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val favoriteDao: FavoriteDao,
    private val historyDao: WatchHistoryDao,
    private val episodeWatchDao: EpisodeWatchDao,
    private val settingsRepository: SettingsRepository,
    private val syncDao: LibrarySyncDao? = null,
) : LibraryRepository {
    private val writes = Mutex()

    override fun observeFavorites(): Flow<List<Favorite>> =
        settingsRepository.activeProfile.flatMapLatest { profile ->
            favoriteDao.observeAll().map { rows -> rows.mapNotNull { row ->
                ProfileLibraryKey.decode(profile.id, row.id)?.let { id -> EntityMappers.favorite(row).copy(id = id) }
            } }
        }

    private fun storageId(id: String) = ProfileLibraryKey.encode(settingsRepository.currentProfileId, id)
    override suspend fun isFavorite(id: String): Boolean = favoriteDao.exists(storageId(id))

    override suspend fun toggleFavorite(favorite: Favorite) {
        val id = storageId(favorite.id)
        writes.withLock {
        val scoped = favorite.copy(id = id)
        if (favoriteDao.exists(scoped.id)) {
            favoriteDao.delete(scoped.id)
        } else {
            favoriteDao.upsert(EntityMappers.favorite(scoped, System.currentTimeMillis()))
        }
    
        }
    }

    override suspend fun removeFavorite(id: String) {
        val scoped = storageId(id)
        writes.withLock { favoriteDao.delete(scoped) }
    }
    override suspend fun updateFavorite(favorite: Favorite) {
        val scoped = storageId(favorite.id)
        writes.withLock {
            favoriteDao.upsert(EntityMappers.favorite(favorite.copy(id = scoped), System.currentTimeMillis()))
        }
    }

    override fun observeHistory(): Flow<List<WatchProgress>> =
        settingsRepository.activeProfile.flatMapLatest { profile -> historyDao.observeAll().map { rows ->
            rows.mapNotNull { row -> ProfileLibraryKey.decode(profile.id, row.mediaId)
                ?.takeUnless { it.startsWith(EXPLORE_PREFIX) }?.let { id -> EntityMappers.progress(row).copy(mediaId = id) } }
        }
        }

    override suspend fun getProgress(mediaId: String): WatchProgress? =
        historyDao.get(storageId(mediaId))?.let { EntityMappers.progress(it).copy(mediaId = mediaId) }

    override suspend fun saveProgress(progress: WatchProgress) {
        val scoped = ProfileLibraryKey.encode(progress.profileId ?: settingsRepository.currentProfileId, progress.mediaId)
        writes.withLock { historyDao.upsert(EntityMappers.progress(progress.copy(mediaId = scoped))) }
    }

    override suspend fun removeProgress(mediaId: String) {
        val scoped = storageId(mediaId)
        writes.withLock { historyDao.delete(scoped) }
    }

    override suspend fun clearHistory() {
        val profileId = settingsRepository.currentProfileId
        writes.withLock {
        historyDao.observeAll().first().filter { ProfileLibraryKey.decode(profileId, it.mediaId) != null }
            .forEach { historyDao.delete(it.mediaId) }
    
        }
    }

    override fun observeCompletedEpisodes(mediaId: String): Flow<Set<String>> =
        settingsRepository.activeProfile.flatMapLatest { profile ->
            episodeWatchDao.observeCompletedIds(ProfileLibraryKey.encode(profile.id, mediaId)).map { it.toSet() }
        }

    override suspend fun markEpisodeWatched(mediaId: String, episodeId: String, completed: Boolean, profileId: String?) {
        val scopedId = ProfileLibraryKey.encode(profileId ?: settingsRepository.currentProfileId, mediaId)
        writes.withLock {
        if (completed) {
            episodeWatchDao.upsert(
                EpisodeWatchEntity(
                    mediaId = scopedId,
                    episodeId = episodeId,
                    completed = true,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        } else {
            episodeWatchDao.delete(scopedId, episodeId)
        }
    
        }
    }

    override suspend fun markEpisodesWatched(mediaId: String, episodeIds: List<String>, completed: Boolean) {
        val profileId = settingsRepository.currentProfileId
        episodeIds.distinct().forEach { markEpisodeWatched(mediaId, it, completed, profileId) }
    }

    override suspend fun exportPublicLibrary(profileId: String): PublicLibrarySnapshot = writes.withLock {
        exportUnlocked(profileId)
    }

    override suspend fun deleteProfileLibrary(profileId: String) = writes.withLock {
        require(profileId != ViewerProfile.DEFAULT_ID) { "El perfil principal conserva tu biblioteca original" }
        val favoriteIds = favoriteDao.observeAll().first().filter { ProfileLibraryKey.decode(profileId, it.id) != null }.map { it.id }
        val historyIds = historyDao.observeAll().first().filter { ProfileLibraryKey.decode(profileId, it.mediaId) != null }.map { it.mediaId }
        val watched = checkNotNull(syncDao).allWatched().filter { ProfileLibraryKey.decode(profileId, it.mediaId) != null }
        syncDao.applyMerge(emptyList(), emptyList(), emptyList(), favoriteIds, historyIds, watched)
    }

    private suspend fun exportUnlocked(profileId: String): PublicLibrarySnapshot {
        val favorites = favoriteDao.observeAll().first().mapNotNull { row ->
            val id = ProfileLibraryKey.decode(profileId, row.id) ?: return@mapNotNull null
            val item = EntityMappers.favorite(row)
            if (item.kind != FavoriteKind.VOD || !isPortableMediaId(id)) return@mapNotNull null
            val image = item.imageUrl?.takeIf { raw -> runCatching { java.net.URI(raw).let {
                it.scheme == "https" && it.userInfo == null && it.query == null && it.fragment == null
            } }.getOrDefault(false) }
            PortableFavorite(id, item.title, image)
        }
        val history = historyDao.observeAll().first().mapNotNull { row ->
            val id = ProfileLibraryKey.decode(profileId, row.mediaId) ?: return@mapNotNull null
            if (!isPortableMediaId(id)) return@mapNotNull null
            val progress = EntityMappers.progress(row)
            PortableProgress(id, progress.episodeId, progress.positionMs, progress.durationMs, progress.updatedAt)
        }
        val watched = syncDao?.allWatched().orEmpty().mapNotNull { row ->
            ProfileLibraryKey.decode(profileId, row.mediaId)?.takeIf(::isPortableMediaId)?.let {
                PortableWatchedEpisode(it, row.episodeId)
            }
        }
        return PublicLibrarySnapshot(favorites, history, watched).normalized()
    }

    override suspend fun mergePublicLibrary(baseLocal: PublicLibrarySnapshot, incoming: PublicLibrarySnapshot, profileId: String) {
        writes.withLock {
            val current = exportUnlocked(profileId)
            val merged = mergePublicLibraries(baseLocal, current, incoming)
            if (merged == current) return@withLock
            fun scoped(id: String) = ProfileLibraryKey.encode(profileId, id)
            val favoriteRows = favoriteDao.observeAll().first().associateBy { it.id }
            val favorites = merged.favorites.map { item ->
                val old = favoriteRows[scoped(item.id)]?.let(EntityMappers::favorite)
                EntityMappers.favorite(Favorite(scoped(item.id), FavoriteKind.VOD, item.title,
                    item.imageUrl ?: old?.imageUrl, group = old?.group), System.currentTimeMillis())
            }
            val history = merged.history.map { item -> EntityMappers.progress(WatchProgress(scoped(item.mediaId), item.episodeId,
                item.positionMs, item.durationMs, item.updatedAt)) }
            val watched = merged.watched.map { com.akashiverse.core.database.EpisodeWatchEntity(scoped(it.mediaId),
                it.episodeId, true, System.currentTimeMillis()) }
            val removedFavorites = current.favorites.filter { old -> merged.favorites.none { it.id == old.id } }.map { scoped(it.id) }
            val removedHistory = current.history.filter { old -> merged.history.none { it.mediaId == old.mediaId } }.map { scoped(it.mediaId) }
            val removedWatched = current.watched.filter { it !in merged.watched }.map {
                com.akashiverse.core.database.EpisodeWatchEntity(scoped(it.mediaId), it.episodeId, true, 0)
            }
            val dao = checkNotNull(syncDao) { "Sincronización no disponible" }
            dao.applyMerge(favorites, history, watched, removedFavorites, removedHistory, removedWatched)
        }
    }

    private companion object {
        const val EXPLORE_PREFIX = "explore:"
    }
}
