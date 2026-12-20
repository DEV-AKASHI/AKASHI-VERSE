package com.akashiverse.core.data

import com.akashiverse.core.model.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class LibrarySyncWireTest {
    @Test fun roundTripKeepsActualProviderIdsAndExactPlaybackPosition() {
        val media = "anime@animeflv:slime"
        val episode = "$media:s2:e4"
        val expected = PublicLibrarySnapshot(
            favorites = listOf(PortableFavorite(media, "Slime", "https://example.com/poster.jpg")),
            history = listOf(PortableProgress(media, episode, 300_000, 1_200_000, 50)),
            watched = listOf(PortableWatchedEpisode(media, episode)),
        )
        assertEquals(expected, LibrarySyncWire.decode(LibrarySyncWire.encode(expected)))
    }
    @Test fun responsesCannotImportPrivateRecordsOrCredentialedImages() {
        val raw = """{"favorites":[{"id":"movie:ok","title":"OK","imageUrl":"https://example.com/poster?token=secret"},{"id":"explore:movie:private","title":"Private"}],"history":[],"watched":[],"pin":"1234"}"""
        val clean = LibrarySyncWire.decode(Json.parseToJsonElement(raw))
        assertEquals(listOf(PortableFavorite("movie:ok", "OK")), clean.favorites)
        assertFalse(LibrarySyncWire.encode(clean).toString().contains("1234"))
    }
    @Test fun malformedOrUnboundedProgressIsRejected() {
        val raw = """{"favorites":[],"history":[{"mediaId":"series:show","positionMs":-1,"durationMs":10,"updatedAt":1}],"watched":[]}"""
        assertTrue(runCatching { LibrarySyncWire.decode(Json.parseToJsonElement(raw)) }.isFailure)
        assertTrue(runCatching { LibrarySyncWire.decode(buildJsonObject {}) }.isFailure)
    }
}
