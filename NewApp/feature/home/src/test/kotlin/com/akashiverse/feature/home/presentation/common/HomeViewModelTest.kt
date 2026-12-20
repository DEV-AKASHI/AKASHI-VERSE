package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.domain.usecase.GetHomeCatalogUseCase
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeCatalogRepository
import com.akashiverse.core.testing.fake.FakeLibraryRepository
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import com.akashiverse.core.model.recommendationKey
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

class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun finishedContentExplainsRecommendationsAndHiddenTitlesStayHidden() = runTest {
        val watched = MediaItem("watched", "Finished", type = MediaType.MOVIE, year = 2025)
        val mirror = watched.copy(id = "mirror")
        val hidden = MediaItem("hidden", "Not interested", type = MediaType.MOVIE)
        val fresh = MediaItem("fresh", "Next choice", type = MediaType.MOVIE)
        val catalog = FakeCatalogRepository(listOf(CatalogSection("movies", "Movies", listOf(mirror, watched, hidden, fresh))))
        val library = FakeLibraryRepository(history = listOf(WatchProgress(watched.id, positionMs = 99, durationMs = 100, updatedAt = 1)))
        catalog.detailResult = Result.success(com.akashiverse.core.model.MediaDetail(watched.id, watched.title,
            type = watched.type, relatedTitles = listOf(com.akashiverse.core.model.RelatedTitle(fresh.id, fresh.title))))
        val settings = FakeSettingsRepository()
        settings.setRecommendationHidden(hidden.recommendationKey(), true)
        val model = HomeViewModel(
            GetHomeCatalogUseCase(catalog),
            library,
            catalog,
            settings,
            computeDispatcher = null,
            forTest = true,
        )
        model.state.launchIn(backgroundScope)
        advanceUntilIdle()
        assertEquals("Finished", model.state.value.recommendationContextTitle)
        assertEquals(listOf(fresh), model.state.value.recommendedItems)
        settings.restoreHiddenRecommendations()
        advanceUntilIdle()
        assertTrue(model.state.value.recommendedItems.any { it.id == hidden.id })
    }

    @Test
    fun episodeUpdatesDoNotReplaceTheCatalogOrEnterTheHeroRanking() = runTest {
        val movie = MediaItem(id = "movie:catalog", title = "Catalog movie", type = MediaType.MOVIE, year = 2026)
        val update = MediaItem(id = "anime@jkanime:show:s1:e12", title = "Episode update", type = MediaType.ANIME,
            year = 2026, rating = 10.0)
        val sections = listOf(
            CatalogSection(id = "peliapi:episodes:anime", title = "Nuevos capítulos · Anime", items = listOf(update)),
            CatalogSection(id = "peliapi:movie", title = "Películas", items = listOf(movie)),
        )
        val viewModel = HomeViewModel(GetHomeCatalogUseCase(FakeCatalogRepository(sections)), FakeLibraryRepository())
        val subscription = viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertEquals(sections, viewModel.state.value.sections)
        assertEquals(listOf(movie), viewModel.state.value.heroItems)
        assertFalse(viewModel.state.value.topTenItems.any { it.second.id == update.id })
        subscription.cancel()
    }

    @Test
    fun `el hero se limita a cinco y continuar viendo resuelve el titulo`() = runTest {
        val items = (1..7).map { index ->
            MediaItem(id = "movie:$index", title = "Película $index", type = MediaType.MOVIE)
        }
        val catalog = FakeCatalogRepository(
            sections = listOf(CatalogSection(id = "trending", title = "Tendencias", items = items)),
        )
        val library = FakeLibraryRepository(
            history = listOf(
                WatchProgress("movie:2", positionMs = 60_000, durationMs = 600_000, updatedAt = 1L),
                WatchProgress("movie:6", positionMs = 10_000, durationMs = 600_000, updatedAt = 2L),
            ),
        )

        val viewModel = HomeViewModel(GetHomeCatalogUseCase(catalog), library)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(5, state.heroItems.size)
        assertEquals("Película 1", state.heroItems.first().title)
        assertEquals(listOf("Película 2", "Película 6"), state.continueWatching.map { it.title })
        assertFalse(state.isLoading)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun `un refresco fallido conserva el catalogo y expone el error`() = runTest {
        val sections = listOf(
            CatalogSection(
                id = "trending",
                title = "Tendencias",
                items = listOf(MediaItem("movie:1", "Uno", type = MediaType.MOVIE)),
            ),
        )
        val catalog = FakeCatalogRepository(sections = sections)
        val viewModel = HomeViewModel(GetHomeCatalogUseCase(catalog), FakeLibraryRepository())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        catalog.refreshFailure = IOException("sin red")
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("sin red", state.error)
        assertEquals(1, state.sections.size)
        assertFalse(state.isLoading)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun `el hero excluye peliculas antiguas como 1952 y rota estrenos recientes al refrescar`() = runTest {
        val currentYear = java.time.Year.now().value
        val classic = MediaItem(
            id = "movie:classic",
            title = "La reina africana",
            type = MediaType.MOVIE,
            year = 1952,
            rating = 9.9,
            posterUrl = "https://img.example/1952.jpg",
        )
        val freshMovies = (1..8).map { i ->
            MediaItem(
                id = "movie:new-$i",
                title = "Estreno Reciente $i",
                type = MediaType.MOVIE,
                year = currentYear,
                rating = 7.5,
                posterUrl = "https://img.example/new-$i.jpg",
            )
        }
        val catalog = FakeCatalogRepository(
            sections = listOf(CatalogSection("movies", "Películas", listOf(classic) + freshMovies)),
        )
        val viewModel = HomeViewModel(GetHomeCatalogUseCase(catalog), FakeLibraryRepository())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val initialHero = viewModel.state.value.heroItems
        assertEquals(5, initialHero.size)
        assertFalse(initialHero.any { it.id == classic.id })
        assertTrue(initialHero.all { it.year == currentYear })

        viewModel.refresh()
        advanceUntilIdle()

        val refreshedHero = viewModel.state.value.heroItems
        assertEquals(5, refreshedHero.size)
        assertFalse(refreshedHero.any { it.id == classic.id })
        assertFalse(refreshedHero.map { it.id } == initialHero.map { it.id })
    }

    @Test
    fun `top del momento combina clasicos anteriores con populares actuales fuera del top 10`() = runTest {
        val currentHits = (1..12).map { index ->
            MediaItem(
                id = "curr-$index",
                title = "Actual $index",
                type = MediaType.MOVIE,
                year = 2026,
                rating = 10.0 - index * 0.1,
            )
        }
        val classics = listOf(
            MediaItem(
                id = "classic-1",
                title = "Clásico 1",
                type = MediaType.ANIME,
                year = 2018,
                rating = 9.4,
            ),
            MediaItem(
                id = "classic-2",
                title = "Clásico 2",
                type = MediaType.SERIES,
                year = 2022,
                rating = 8.9,
            ),
        )
        val viewModel = HomeViewModel(
            GetHomeCatalogUseCase(
                FakeCatalogRepository(
                    sections = listOf(
                        CatalogSection(id = "mix", title = "Mix", items = currentHits + classics),
                    ),
                ),
            ),
            FakeLibraryRepository(),
        )
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val state = viewModel.state.value
        val momentIds = state.topOfMomentItems.map { it.id }
        assertTrue("Includes classics outside the Top 10", "classic-2" in momentIds)
        assertTrue("Secondary rows do not repeat the Top 10", momentIds.none { id -> state.topTenItems.any { it.second.id == id } })
        assertTrue("Debe incluir títulos actuales fuera del top 10", "curr-11" in momentIds && "curr-12" in momentIds)
    }

    @Test
    fun `sin catalogo ni historial el inicio queda vacio`() = runTest {
        val viewModel = HomeViewModel(
            GetHomeCatalogUseCase(FakeCatalogRepository()),
            FakeLibraryRepository(),
        )
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.isEmpty)
        assertTrue(state.heroItems.isEmpty())
        assertNull(state.error)
    }
}
