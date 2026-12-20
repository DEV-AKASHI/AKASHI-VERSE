package com.akashiverse.core.data

import com.akashiverse.core.database.*
import com.akashiverse.core.model.*
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ProfileLibraryTest {
    private val settings = FakeSettingsRepository()
    private val favorites = object : FavoriteDao {
        val rows = MutableStateFlow<List<FavoriteEntity>>(emptyList())
        override fun observeAll() = rows
        override suspend fun exists(id: String) = rows.value.any { it.id == id }
        override suspend fun upsert(entity: FavoriteEntity) { rows.value = rows.value.filterNot { it.id == entity.id } + entity }
        override suspend fun delete(id: String) { rows.value = rows.value.filterNot { it.id == id } }
    }
    private val history = object : WatchHistoryDao {
        val rows = MutableStateFlow<List<WatchHistoryEntity>>(emptyList())
        override fun observeAll() = rows
        override suspend fun get(mediaId: String) = rows.value.firstOrNull { it.mediaId == mediaId }
        override suspend fun upsert(entity: WatchHistoryEntity) { rows.value = rows.value.filterNot { it.mediaId == entity.mediaId } + entity }
        override suspend fun delete(mediaId: String) { rows.value = rows.value.filterNot { it.mediaId == mediaId } }
        override suspend fun clear() { rows.value = emptyList() }
    }
    private val episodes = object : EpisodeWatchDao {
        val rows = MutableStateFlow<List<EpisodeWatchEntity>>(emptyList())
        override fun observeCompletedIds(mediaId: String) = rows.map { all -> all.filter { it.mediaId == mediaId && it.completed }.map { it.episodeId } }
        override suspend fun upsert(entity: EpisodeWatchEntity) { rows.value = rows.value.filterNot { it.mediaId == entity.mediaId && it.episodeId == entity.episodeId } + entity }
        override suspend fun delete(mediaId: String, episodeId: String) { rows.value = rows.value.filterNot { it.mediaId == mediaId && it.episodeId == episodeId } }
    }
    private val repository = LibraryRepositoryImpl(favorites, history, episodes, settings)
    private fun progress(position: Long, id: String = "movie:one", profile: String? = null) =
        WatchProgress(id, positionMs = position, durationMs = 900_000, updatedAt = position, profileId = profile)

    @Test fun `principal preserves legacy ids and new profiles start empty`() = runTest {
        history.upsert(EntityMappers.progress(progress(300_000)))
        assertEquals(300_000L, repository.getProgress("movie:one")?.positionMs)
        settings.createProfile("Familia")
        assertNull(repository.getProgress("movie:one"))
        assertTrue(repository.observeHistory().first().isEmpty())
        settings.selectProfile(ViewerProfile.DEFAULT_ID)
        assertEquals("movie:one", repository.observeHistory().first().single().mediaId)
    }
    @Test fun `progress and clearing are isolated including delayed session writes`() = runTest {
        repository.saveProgress(progress(300_000))
        settings.createProfile("Otro")
        repository.saveProgress(progress(60_000))
        repository.saveProgress(progress(310_000, profile = ViewerProfile.DEFAULT_ID))
        assertEquals(60_000L, repository.getProgress("movie:one")?.positionMs)
        repository.clearHistory()
        assertNull(repository.getProgress("movie:one"))
        settings.selectProfile(ViewerProfile.DEFAULT_ID)
        assertEquals(310_000L, repository.getProgress("movie:one")?.positionMs)
    }
    @Test fun `favorites watched episodes and public private namespace remain separate`() = runTest {
        val favorite = Favorite("series:one", FavoriteKind.VOD, "Una serie")
        repository.toggleFavorite(favorite)
        repository.markEpisodeWatched("series:one", "s1:e1", true)
        settings.createProfile("Otra persona")
        assertFalse(repository.isFavorite(favorite.id))
        assertTrue(repository.observeCompletedEpisodes("series:one").first().isEmpty())
        repository.toggleFavorite(favorite)
        repository.removeFavorite(favorite.id)
        repository.saveProgress(progress(10_000, "explore:private"))
        assertTrue(repository.observeHistory().first().isEmpty())
        settings.selectProfile(ViewerProfile.DEFAULT_ID)
        assertEquals(favorite.id, repository.observeFavorites().first().single().id)
        assertEquals(setOf("s1:e1"), repository.observeCompletedEpisodes("series:one").first())
    }
    @Test fun `profile ids cannot share prefix or decode each others public ids`() {
        val stored = ProfileLibraryKey.encode("p10", "movie:one")
        assertNull(ProfileLibraryKey.decode("p1", stored))
        assertNull(ProfileLibraryKey.decode(ViewerProfile.DEFAULT_ID, stored))
        assertEquals("movie:one", ProfileLibraryKey.decode("p10", stored))
        assertEquals("Nombre de prueba", ViewerProfile.cleanName(" Nombre   de prueba "))
    }
}
