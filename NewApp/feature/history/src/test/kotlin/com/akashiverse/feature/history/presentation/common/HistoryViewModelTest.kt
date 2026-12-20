package com.akashiverse.feature.history.presentation.common

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.Season
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeCatalogRepository
import com.akashiverse.core.testing.fake.FakeLibraryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `resuelve titulo y poster desde cache de catalogo y desde detail`() = runTest {
        val catalog = FakeCatalogRepository(
            sections = listOf(
                CatalogSection(
                    id = "trending",
                    title = "Tendencias",
                    items = listOf(
                        MediaItem(
                            id = "peliapi:movie:10",
                            title = "Dune: Parte Dos",
                            posterUrl = "https://img/dune.jpg",
                            type = MediaType.MOVIE,
                        ),
                    ),
                ),
            ),
        ).apply {
            detailResult = Result.success(
                MediaDetail(
                    id = "peliapi:series:99",
                    title = "Solo Leveling",
                    posterUrl = "https://img/solo.jpg",
                    type = MediaType.ANIME,
                    seasons = listOf(
                        Season(
                            number = 2,
                            name = "Temporada 2",
                            episodes = listOf(
                                Episode(
                                    id = "peliapi:series:99:s2:e4",
                                    number = 4,
                                    season = 2,
                                    title = "Episodio 4",
                                ),
                            ),
                        ),
                    ),
                ),
            )
        }
        val library = FakeLibraryRepository(
            history = listOf(
                WatchProgress(
                    mediaId = "peliapi:movie:10",
                    positionMs = 30 * 60_000L,
                    durationMs = 120 * 60_000L,
                    updatedAt = 200L,
                ),
                WatchProgress(
                    mediaId = "peliapi:series:99",
                    episodeId = "peliapi:series:99:s2:e4",
                    positionMs = 10 * 60_000L,
                    durationMs = 24 * 60_000L,
                    updatedAt = 100L,
                ),
            ),
        )

        val viewModel = HistoryViewModel(library, catalog)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertEquals(2, state.items.size)

        val movie = state.items[0]
        assertEquals("Dune: Parte Dos", movie.title)
        assertEquals("https://img/dune.jpg", movie.posterUrl)
        assertNull(movie.episodeLabel)

        val anime = state.items[1]
        assertEquals("Solo Leveling", anime.title)
        assertEquals("https://img/solo.jpg", anime.posterUrl)
        assertEquals("Temporada 2 · Episodio 4", anime.episodeLabel)
    }

    @Test
    fun `fallback limpio de titulo y episodio cuando detail falla o catalog es null`() = runTest {
        val catalog = FakeCatalogRepository().apply {
            detailResult = Result.failure(IOException("sin red"))
        }
        val library = FakeLibraryRepository(
            history = listOf(
                WatchProgress(
                    mediaId = "peliapi:movie:spider-man-no-way-home",
                    episodeId = "ep-12",
                    positionMs = 60_000L,
                    durationMs = 0L,
                    updatedAt = 1L,
                ),
                WatchProgress(
                    mediaId = "peliapi:series:cyberpunk-edgerunners",
                    episodeId = "peliapi:series:cyberpunk-edgerunners:s1:e8",
                    positionMs = 120_000L,
                    durationMs = 1_500_000L,
                    updatedAt = 2L,
                ),
            ),
        )

        val viewModelWithFailure = HistoryViewModel(library, catalog)
        viewModelWithFailure.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val items = viewModelWithFailure.state.value.items
        assertEquals("Spider Man No Way Home", items[0].title)
        assertEquals("Episodio 12", items[0].episodeLabel)
        assertNull(items[0].remainingLabel)
        assertEquals(0f, items[0].progressFraction, 0.001f)
        assertFalse(items[0].isCompleted)

        assertEquals("Cyberpunk Edgerunners", items[1].title)
        assertEquals("Temporada 1 · Episodio 8", items[1].episodeLabel)

        val viewModelWithoutCatalog = HistoryViewModel(library)
        viewModelWithoutCatalog.state.launchIn(backgroundScope)
        advanceUntilIdle()
        assertEquals("Spider Man No Way Home", viewModelWithoutCatalog.state.value.items[0].title)
    }

    @Test
    fun `formatea tiempo restante y marca completado al superar noventa y cinco por ciento`() = runTest {
        val library = FakeLibraryRepository(
            history = listOf(
                // 30s restantes en 10 min => 95% exacto -> Completado
                WatchProgress("movie:exact95", positionMs = 570_000L, durationMs = 600_000L, updatedAt = 5L),
                // 30s restantes en 100 min => 99.5% -> Completado
                WatchProgress("movie:over95", positionMs = 5_970_000L, durationMs = 6_000_000L, updatedAt = 4L),
                // 30s restantes en 5 min => 90% -> Menos de 1 min
                WatchProgress("movie:under1m", positionMs = 270_000L, durationMs = 300_000L, updatedAt = 3L),
                // 25 min restantes
                WatchProgress("movie:mins", positionMs = 35 * 60_000L, durationMs = 60 * 60_000L, updatedAt = 2L),
                // 1h 30m restantes
                WatchProgress("movie:hours", positionMs = 30 * 60_000L, durationMs = 120 * 60_000L, updatedAt = 1L),
            ),
        )

        val viewModel = HistoryViewModel(library)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val items = viewModel.state.value.items
        assertTrue(items[0].isCompleted)
        assertEquals("Completado", items[0].remainingLabel)
        assertEquals(0.95f, items[0].progressFraction, 0.001f)

        assertTrue(items[1].isCompleted)
        assertEquals("Completado", items[1].remainingLabel)

        assertFalse(items[2].isCompleted)
        assertEquals("Menos de 1 min", items[2].remainingLabel)

        assertFalse(items[3].isCompleted)
        assertEquals("Quedan 25 min", items[3].remainingLabel)

        assertFalse(items[4].isCompleted)
        assertEquals("Quedan 1h 30m", items[4].remainingLabel)
    }

    @Test
    fun `remove elimina un elemento y clear vacia todo el historial`() = runTest {
        val library = FakeLibraryRepository(
            history = listOf(
                WatchProgress("movie:1", positionMs = 10_000L, durationMs = 100_000L, updatedAt = 1L),
                WatchProgress("movie:2", positionMs = 20_000L, durationMs = 100_000L, updatedAt = 2L),
            ),
        )

        val viewModel = HistoryViewModel(library)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()
        assertEquals(2, viewModel.state.value.items.size)

        viewModel.remove("movie:1")
        advanceUntilIdle()
        assertEquals(listOf("movie:2"), viewModel.state.value.items.map { it.progress.mediaId })

        viewModel.clear()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.isEmpty)
        assertTrue(viewModel.state.value.items.isEmpty())
    }
}
