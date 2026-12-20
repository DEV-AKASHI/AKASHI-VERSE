package com.akashiverse.providers.peliapi

import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeUpdatesTest {
    @Test
    fun updatesRetainEpisodeIdentityAndProviderOrderWithoutRequiringARecentReleaseYear() = runBlocking {
        val api = Proxy.newProxyInstance(PeliapiApi::class.java.classLoader, arrayOf(PeliapiApi::class.java)) { _, method, _ ->
            when (method.name) {
                "latestEpisodes" -> ApiEnvelope(success = true, data = CatalogDto(items = listOf(
                    MediaItemDto(slug = "old-show", title = "Old Show", type = "anime", provider = "jkanime",
                        year = 2010, episodeNumber = 5, seasonNumber = 2),
                    MediaItemDto(slug = "other", title = "Other", type = "anime", provider = "jkanime",
                        episodeNumber = 1000, seasonNumber = 1),
                    MediaItemDto(slug = "not-an-episode", title = "Catalog only", type = "anime"),
                )))
                "recent", "catalog" -> ApiEnvelope(success = true, data = CatalogDto())
                else -> throw AssertionError(method.name)
            }
        } as PeliapiApi
        val sections = PeliapiProvider(api).getHomeCatalog().getOrThrow()
        assertEquals("Nuevos capítulos · Anime", sections.single().title)
        assertEquals(listOf("anime@jkanime:old-show:s2:e5", "anime@jkanime:other:s1:e1000"), sections.single().items.map { it.id })
    }

    @Test
    fun aCatalogCardWithoutAnEpisodeNumberCannotBecomeANewChapter() {
        assertNull(PeliapiMapper.episodeUpdate(MediaItemDto(slug = "show", title = "Show", type = "series")))
    }
}
