package com.akashiverse.feature.detail.presentation.common

import androidx.lifecycle.SavedStateHandle
import com.akashiverse.core.domain.repository.ExploreRepository
import com.akashiverse.core.domain.usecase.DiscoverMediaUseCase
import com.akashiverse.core.domain.usecase.ResolveStreamUseCase
import com.akashiverse.core.domain.usecase.ToggleFavoriteUseCase
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.ExploreFeed
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.Season
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeCatalogRepository
import com.akashiverse.core.testing.fake.FakeLibraryRepository
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class DetailViewModelTest {
    @Test fun `marking an entire season never changes another season and can be undone`() = runTest {
        val episodes = listOf(Episode("series:dune:s1:e1", 1, 1, "Primero"), Episode("series:dune:s1:e2", 2, 1, "Segundo"))
        val catalog = FakeCatalogRepository().apply { detailResult = Result.success(series.copy(seasons = listOf(
            Season(1, "Temporada 1", episodes), Season(2, "Temporada 2", listOf(Episode("series:dune:s2:e1", 1, 2, "Otro")))))) }
        val library = FakeLibraryRepository()
        val model = viewModel(catalog, library)
        model.state.launchIn(backgroundScope)
        advanceUntilIdle()
        model.toggleSeasonWatched(1)
        advanceUntilIdle()
        assertEquals(episodes.map { it.id }.toSet(), model.state.value.completedEpisodes)
        model.toggleSeasonWatched(1)
        advanceUntilIdle()
        assertTrue(model.state.value.completedEpisodes.isEmpty())
    }

    @Test
    fun `una actualizacion de progreso no cambia la temporada elegida por el usuario`() = runTest {
        val catalog = FakeCatalogRepository().apply { detailResult = Result.success(series.copy(seasons = series.seasons +
            Season(number = 2, name = "Temporada 2", episodes = listOf(Episode("series:dune:s2:e1", 1, 2, "Segundo inicio"))))) }
        val library = FakeLibraryRepository()
        val model = viewModel(catalog, library)
        advanceUntilIdle()
        model.selectSeason(2)
        library.saveProgress(WatchProgress(series.id, "series:dune:s1:e1", 60_000L, 1_440_000L, 1L))
        advanceUntilIdle()
        assertEquals(2, model.state.value.selectedSeason)
        assertEquals("series:dune:s2:e1", model.state.value.primaryEpisode?.id)
    }

    @Test
    fun `una vista previa verificada llega sin bloquear el detalle`() = runTest {
        val catalog = FakeCatalogRepository().apply {
            detailResult = Result.success(series)
            previewResult = "https://cdn.example/verified.m4v"
        }
        val model = viewModel(catalog)
        advanceUntilIdle()
        assertEquals(catalog.previewResult, model.state.value.detail?.trailerUrl)
        assertFalse(model.state.value.isLoading)
    }

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val series = MediaDetail(
        id = "series:dune",
        title = "Dune",
        type = MediaType.SERIES,
        seasons = listOf(
            Season(
                number = 1,
                name = "Temporada 1",
                episodes = listOf(Episode("series:dune:s1:e1", 1, 1, "Piloto")),
            ),
        ),
    )

    private val hls = StreamSource(
        url = "https://cdn.example/hls/master.m3u8",
        quality = "1080p",
        format = StreamFormat.HLS,
    )

    private fun viewModel(
        catalog: FakeCatalogRepository = FakeCatalogRepository().apply {
            detailResult = Result.success(series)
            streamsResult = listOf(hls)
        },
        library: FakeLibraryRepository = FakeLibraryRepository(),
        mediaId: String = series.id,
    ) = DetailViewModel(
        savedStateHandle = SavedStateHandle(mapOf(DetailViewModel.ARG_MEDIA_ID to mediaId)),
        catalogRepository = catalog,
        libraryRepository = library,
        toggleFavoriteUseCase = ToggleFavoriteUseCase(library),
        resolveStreamUseCase = ResolveStreamUseCase(catalog),
    )

    @Test
    fun `carga el detalle y selecciona la primera temporada`() = runTest {
        val viewModel = viewModel()
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(series, state.detail)
        assertEquals(1, state.selectedSeason)
        assertEquals(1, state.seasons.size)
        assertFalse(state.isLoading)
        assertFalse(state.isFavorite)
        assertNull(state.error)
    }

    @Test
    fun `toggle favorito refleja el estado persistido`() = runTest {
        val viewModel = viewModel()
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.toggleFavorite()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.isFavorite)

        viewModel.toggleFavorite()
        advanceUntilIdle()
        assertFalse(viewModel.state.value.isFavorite)
    }

    @Test
    fun `resolver un episodio expone la primera fuente y se consume una vez`() = runTest {
        val viewModel = viewModel()
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.play("series:dune:s1:e1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf(hls), state.streams)
        assertEquals(hls, state.playbackRequest)
        assertFalse(state.isResolving)

        viewModel.consumePlaybackRequest()
        assertNull(viewModel.state.value.playbackRequest)
    }

    @Test
    fun `sin fuentes el detalle informa y no navega`() = runTest {
        val catalog = FakeCatalogRepository().apply {
            detailResult = Result.success(series)
            streamsResult = emptyList()
        }
        val viewModel = viewModel(catalog = catalog)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.play()
        advanceUntilIdle()

        assertNull(viewModel.state.value.playbackRequest)
        assertEquals("Contenido no disponible en este momento", viewModel.state.value.error)
    }

    @Test
    fun `un error de resolucion no deja playback pendiente`() = runTest {
        val catalog = FakeCatalogRepository().apply {
            detailResult = Result.success(series)
            streamsFailure = IOException("servidor caído")
        }
        val viewModel = viewModel(catalog = catalog)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.play()
        advanceUntilIdle()

        assertNull(viewModel.state.value.playbackRequest)
        assertEquals("servidor caído", viewModel.state.value.error)
        assertFalse(viewModel.state.value.isResolving)
    }

    @Test
    fun `sin mediaId expone error de navegacion`() = runTest {
        val viewModel = viewModel(mediaId = "")
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isLoading)
        assertEquals("Falta el identificador del contenido", viewModel.state.value.error)
    }

    @Test
    fun `contenido explore carga recomendaciones del mismo genero sin tocar catalogo normal`() = runTest {
        val exploreDetail = MediaDetail(
            id = "explore:abc123",
            title = "Video Adulto Demo",
            type = MediaType.MOVIE,
            genres = listOf("Latina", "Amateur"),
            providerId = "explore_xv",
        )
        val recItem = MediaItem(
            id = "explore:xn:xyz",
            title = "Latina Similar",
            type = MediaType.MOVIE,
            providerId = "explore_xn",
        )
        val catalog = FakeCatalogRepository().apply {
            detailResult = Result.success(exploreDetail)
        }
        val library = FakeLibraryRepository()
        val fakeExplore = object : ExploreRepository {
            var recommendationCalls = 0
            override suspend fun getCatalog(feed: ExploreFeed, page: Int, providerId: String?) =
                Result.success(emptyList<CatalogSection>())
            override suspend fun search(query: String, page: Int, feed: ExploreFeed, providerId: String?) =
                Result.success(emptyList<MediaItem>())
            override suspend fun getRecommendations(mediaId: String, genres: List<String>, title: String, limit: Int): Result<List<MediaItem>> {
                recommendationCalls++
                assertEquals(listOf("Latina", "Amateur"), genres)
                return Result.success(listOf(recItem))
            }
        }
        val vm = DetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(DetailViewModel.ARG_MEDIA_ID to exploreDetail.id)),
            catalogRepository = catalog,
            libraryRepository = library,
            toggleFavoriteUseCase = ToggleFavoriteUseCase(library),
            resolveStreamUseCase = ResolveStreamUseCase(catalog),
            discoverMediaUseCase = DiscoverMediaUseCase(catalog),
            searchMediaUseCase = null,
            exploreRepository = fakeExplore,
        )
        vm.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertEquals(1, fakeExplore.recommendationCalls)
        assertEquals(listOf(recItem), vm.state.value.recommendations)
    }

    @Test
    fun `contenido normal nunca llama a recomendaciones adultas de ExploreRepository`() = runTest {
        val catalog = FakeCatalogRepository().apply {
            detailResult = Result.success(series)
        }
        val library = FakeLibraryRepository()
        val fakeExplore = object : ExploreRepository {
            var recommendationCalls = 0
            override suspend fun getCatalog(feed: ExploreFeed, page: Int, providerId: String?) =
                Result.success(emptyList<CatalogSection>())
            override suspend fun search(query: String, page: Int, feed: ExploreFeed, providerId: String?) =
                Result.success(emptyList<MediaItem>())
            override suspend fun getRecommendations(mediaId: String, genres: List<String>, title: String, limit: Int): Result<List<MediaItem>> {
                recommendationCalls++
                return Result.success(emptyList())
            }
        }
        val vm = DetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(DetailViewModel.ARG_MEDIA_ID to series.id)),
            catalogRepository = catalog,
            libraryRepository = library,
            toggleFavoriteUseCase = ToggleFavoriteUseCase(library),
            resolveStreamUseCase = ResolveStreamUseCase(catalog),
            discoverMediaUseCase = DiscoverMediaUseCase(catalog),
            searchMediaUseCase = null,
            exploreRepository = fakeExplore,
        )
        vm.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertEquals(0, fakeExplore.recommendationCalls)
    }

    @Test
    fun `si ExploreRepository falla porque Explorar esta desactivado recomendaciones queda vacio`() = runTest {
        val exploreDetail = MediaDetail(
            id = "explore:abc123",
            title = "Video Adulto Demo",
            type = MediaType.MOVIE,
            genres = listOf("MILF"),
            providerId = "explore_xv",
        )
        val catalog = FakeCatalogRepository().apply {
            detailResult = Result.success(exploreDetail)
        }
        val library = FakeLibraryRepository()
        val disabledExplore = object : ExploreRepository {
            override suspend fun getCatalog(feed: ExploreFeed, page: Int, providerId: String?) =
                Result.failure<List<CatalogSection>>(IllegalStateException("Explorar está desactivado"))
            override suspend fun search(query: String, page: Int, feed: ExploreFeed, providerId: String?) =
                Result.failure<List<MediaItem>>(IllegalStateException("Explorar está desactivado"))
            override suspend fun getRecommendations(mediaId: String, genres: List<String>, title: String, limit: Int) =
                Result.failure<List<MediaItem>>(IllegalStateException("Explorar está desactivado"))
        }
        val vm = DetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf(DetailViewModel.ARG_MEDIA_ID to exploreDetail.id)),
            catalogRepository = catalog,
            libraryRepository = library,
            toggleFavoriteUseCase = ToggleFavoriteUseCase(library),
            resolveStreamUseCase = ResolveStreamUseCase(catalog),
            discoverMediaUseCase = DiscoverMediaUseCase(catalog),
            searchMediaUseCase = null,
            exploreRepository = disabledExplore,
        )
        vm.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertTrue(vm.state.value.recommendations.isEmpty())
    }
}
