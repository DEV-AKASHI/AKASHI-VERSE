package com.akashiverse.core.data

import com.akashiverse.core.data.di.PeliapiConfig
import com.akashiverse.core.data.di.ProviderBootstrap
import com.akashiverse.core.database.CatalogCacheEntity
import com.akashiverse.core.database.CatalogDao
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.PlaylistSource
import com.akashiverse.core.model.ProviderInfo
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.testing.fake.FakeIptvRepository
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import com.akashiverse.iptv.source.PlaylistSourceRepository
import com.akashiverse.providers.api.ContentProvider
import com.akashiverse.providers.explore.ExploreProvider
import com.akashiverse.providers.registry.ProviderRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Test
import kotlin.test.assertEquals

class CatalogRepositoryImplTest {

    @Test
    fun `streams prioriza idioma Latino desde StreamSource language antes que calidad`() = runTest {
        val sources = listOf(
            StreamSource(
                url = "https://cdn.example.com/sub.m3u8",
                quality = "1080p",
                format = StreamFormat.HLS,
                language = "Subtitulado",
            ),
            StreamSource(
                url = "https://cdn.example.com/lat.m3u8",
                quality = "720p",
                format = StreamFormat.HLS,
                language = "Latino",
            ),
        )
        val fakeProvider = object : ContentProvider {
            override val info: ProviderInfo = ProviderInfo(id = "peliapi", name = "Peliapi")
            override suspend fun getHomeCatalog(): Result<List<CatalogSection>> = Result.success(emptyList())
            override suspend fun search(query: String, page: Int): Result<List<MediaItem>> = Result.success(emptyList())
            override suspend fun getDetail(mediaId: String): Result<MediaDetail> = error("no usado")
            override suspend fun getStreamSources(episodeIdOrMediaId: String): Result<List<StreamSource>> =
                Result.success(sources)
        }

        val registry = ProviderRegistry(listOf(fakeProvider))
        val settings = FakeSettingsRepository(
            initialPlayback = PlaybackPreferences(
                preferredAudioLanguage = "es",
                movieAudioLanguage = "es",
            ),
        )
        val okHttp = OkHttpClient()
        val bootstrap = ProviderBootstrap(
            config = PeliapiConfig(settings),
            registry = registry,
            iptvRepository = FakeIptvRepository(),
            playlistSources = object : PlaylistSourceRepository {
                override suspend fun load(source: PlaylistSource) = Result.success(emptyList<com.akashiverse.core.model.Channel>())
            },
            okHttpClient = okHttp,
            json = Json { ignoreUnknownKeys = true },
        )
        val repo = CatalogRepositoryImpl(
            registry = registry,
            catalogDao = object : CatalogDao {
                override fun observeAll(): Flow<List<CatalogCacheEntity>> = flowOf(emptyList())
                override suspend fun upsert(items: List<CatalogCacheEntity>) = Unit
                override suspend fun updateReleaseYear(mediaId: String, year: Int) = Unit
                override suspend fun clear() = Unit
            },
            exploreProvider = ExploreProvider(okHttp),
            settingsRepository = settings,
            providerBootstrap = bootstrap,
        )

        val prioritized = repo.streams("peliapi:movie:demo").getOrThrow()

        assertEquals(2, prioritized.size)
        assertEquals("Latino", prioritized.first().language)
        assertEquals("720p", prioritized.first().quality)
    }
}
