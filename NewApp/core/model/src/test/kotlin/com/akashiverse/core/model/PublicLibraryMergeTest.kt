package com.akashiverse.core.model

import org.junit.Assert.*
import org.junit.Test

class PublicLibraryMergeTest {
    @Test fun actualProviderIdsRetainTheirProviderAndEpisodeIdentity() {
        listOf("movie:film", "series@pelisplus:show:s2:e4", "anime@animeflv:show:s1:e1", "peliapi:movie:legacy")
            .forEach { assertTrue(it, isPortableMediaId(it)) }
        listOf("explore:movie:secret", "EXPLORE:anime:secret", "live:channel", "https://video.example/movie")
            .forEach { assertFalse(it, isPortableMediaId(it)) }
    }
    private val a = PortableFavorite("peliapi:movie:a", "A")
    private val b = PortableFavorite("peliapi:movie:b", "B")
    @Test fun firstPairMergesLibrariesWithoutDeletingEitherDevicesFavorites() {
        val result = mergePublicLibraries(PublicLibrarySnapshot(), PublicLibrarySnapshot(favorites = listOf(a)),
            PublicLibrarySnapshot(favorites = listOf(b)))
        assertEquals(listOf(a, b), result.favorites)
    }
    @Test fun deletionsFromBothDevicesPropagateAndNewLocalChangesSurvive() {
        val base = PublicLibrarySnapshot(favorites = listOf(a, b))
        assertTrue(mergePublicLibraries(base, base.copy(favorites = listOf(b)), base.copy(favorites = listOf(a))).favorites.isEmpty())
        val updated = b.copy(title = "Updated while syncing")
        assertEquals(listOf(updated), mergePublicLibraries(base, base.copy(favorites = listOf(updated)), PublicLibrarySnapshot()).favorites)
    }
    @Test fun remoteProgressAndWatchedStateReplaceUnchangedLocalRecords() {
        val old = PortableProgress("peliapi:series:x", "peliapi:series:x:s1:e1", 5000, 60000, 1)
        val base = PublicLibrarySnapshot(history = listOf(old))
        val remote = base.copy(history = listOf(old.copy(positionMs = 30000, updatedAt = 2)),
            watched = listOf(PortableWatchedEpisode(old.mediaId, old.episodeId!!)))
        assertEquals(remote, mergePublicLibraries(base, base, remote))
    }
    @Test fun privateCatalogAndStreamUrlsCannotEnterThePortableLibrary() {
        val result = PublicLibrarySnapshot(favorites = listOf(a, a.copy(id = "explore:movie:secret"),
            a.copy(id = "https://stream.example/video"))).normalized()
        assertEquals(listOf(a), result.favorites)
    }
}
