package com.akashiverse.feature.search.presentation.common

import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.usecase.DiscoverMediaUseCase
import com.akashiverse.core.domain.usecase.SearchMediaUseCase
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeCatalogRepository
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class SearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `empieza en idle`() = runTest {
        val viewModel = SearchViewModel(SearchMediaUseCase(FakeCatalogRepository()))
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertEquals(SearchUiState.Idle, viewModel.state.value)
        assertEquals(emptyList<String>(), viewModel.recentQueries.value)
        assertNull(viewModel.activeTypeFilter.value)
    }

    @Test
    fun `el debounce descarta consultas intermedias`() = runTest {
        val dune = MediaItem("movie:1", "Dune", type = MediaType.MOVIE)
        val catalog = FakeCatalogRepository().apply { searchResult = listOf(dune) }
        val viewModel = SearchViewModel(SearchMediaUseCase(catalog))
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.onQueryChange("du")
        advanceTimeBy(200)
        viewModel.onQueryChange("dune")
        advanceTimeBy(200)
        runCurrent()

        assertTrue(catalog.searchCalls.isEmpty())
        assertEquals(SearchUiState.Idle, viewModel.state.value)

        advanceUntilIdle()

        assertEquals(listOf("dune"), catalog.searchCalls)
        assertEquals(
            SearchUiState.Success(listOf(dune), availableTags = SearchViewModel.GENRE_TAGS),
            viewModel.state.value,
        )
        assertEquals(listOf("dune"), viewModel.recentQueries.value)
    }

    @Test
    fun `publica loading mientras consulta y luego error`() = runTest {
        val catalog = FakeCatalogRepository().apply {
            searchDelayMs = 500
            searchFailure = IOException("sin red")
        }
        val viewModel = SearchViewModel(SearchMediaUseCase(catalog))
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.onQueryChange("dune")
        advanceTimeBy(400)
        runCurrent()
        assertEquals(SearchUiState.Loading, viewModel.state.value)

        advanceUntilIdle()
        assertEquals(SearchUiState.Error("sin red"), viewModel.state.value)
    }

    @Test
    fun `sin coincidencias publica empty`() = runTest {
        val viewModel = SearchViewModel(SearchMediaUseCase(FakeCatalogRepository()))
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.onQueryChange("nada")
        advanceUntilIdle()

        assertEquals(SearchUiState.Empty, viewModel.state.value)
    }

    @Test
    fun `limpiar la consulta vuelve a idle`() = runTest {
        val viewModel = SearchViewModel(SearchMediaUseCase(FakeCatalogRepository()))
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.onQueryChange("dune")
        advanceUntilIdle()
        viewModel.clearQuery()
        advanceUntilIdle()

        assertEquals(SearchUiState.Idle, viewModel.state.value)
        assertEquals(listOf("dune"), viewModel.recentQueries.value)
    }

    @Test
    fun `recentQueries ignora textos cortos deduplica sin distincion de mayusculas y limita a 6`() = runTest {
        val viewModel = SearchViewModel(SearchMediaUseCase(FakeCatalogRepository()))

        viewModel.recordQuery("")
        viewModel.recordQuery(" ")
        viewModel.recordQuery("a")
        assertEquals(emptyList<String>(), viewModel.recentQueries.value)

        viewModel.recordQuery("Dune")
        viewModel.recordQuery("Naruto")
        viewModel.recordQuery("dune")
        assertEquals(listOf("dune", "Naruto"), viewModel.recentQueries.value)

        listOf("Batman", "One Piece", "Spider-Man", "Dragon Ball", "Inception").forEach {
            viewModel.recordQuery(it)
        }

        assertEquals(
            listOf("Inception", "Dragon Ball", "Spider-Man", "One Piece", "Batman", "dune"),
            viewModel.recentQueries.value,
        )
    }

    @Test
    fun `removeRecentQuery y clearRecentQueries actualizan el historial`() = runTest {
        val viewModel = SearchViewModel(SearchMediaUseCase(FakeCatalogRepository()))
        viewModel.recordQuery("Dune")
        viewModel.recordQuery("Batman")
        viewModel.recordQuery("Naruto")

        viewModel.removeRecentQuery("batman")
        assertEquals(listOf("Naruto", "Dune"), viewModel.recentQueries.value)

        viewModel.clearRecentQueries()
        assertEquals(emptyList<String>(), viewModel.recentQueries.value)
    }

    @Test
    fun `selectType actualiza activeTypeFilter y alterna sin romper idle cuando discoverMedia es null`() = runTest {
        val viewModel = SearchViewModel(SearchMediaUseCase(FakeCatalogRepository()))
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.selectType(MediaType.ANIME)
        advanceUntilIdle()

        assertEquals(MediaType.ANIME, viewModel.activeTypeFilter.value)
        assertEquals(SearchUiState.Idle, viewModel.state.value)

        viewModel.selectType(MediaType.ANIME)
        advanceUntilIdle()

        assertNull(viewModel.activeTypeFilter.value)
        assertEquals(SearchUiState.Idle, viewModel.state.value)
    }

    @Test
    fun `selectType filtra resultados activos y transiciona a success desde idle con discoverMedia`() = runTest {
        val movie = MediaItem("movie:1", "Dune", year = 2024, type = MediaType.MOVIE)
        val anime = MediaItem("anime:1", "Dune Anime", year = 2025, type = MediaType.ANIME)
        val catalog = DiscoverFakeCatalogRepository(
            FakeCatalogRepository().apply { searchResult = listOf(movie, anime) },
            discoverItems = listOf(movie, anime),
        )
        val viewModel = SearchViewModel(
            searchMedia = SearchMediaUseCase(catalog),
            discoverMedia = DiscoverMediaUseCase(catalog),
        )
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        // Desde Idle, seleccionar un tipo con DiscoverMediaUseCase pasa a Success filtrado
        viewModel.selectType(MediaType.MOVIE)
        advanceUntilIdle()

        assertEquals(MediaType.MOVIE, viewModel.activeTypeFilter.value)
        val discovered = viewModel.state.value as SearchUiState.Success
        assertEquals(listOf(movie), discovered.items)
        assertEquals(MediaType.MOVIE, discovered.selectedType)

        // Buscar por texto y cambiar a ANIME filtra la lista de búsqueda
        viewModel.onQueryChange("Dune")
        viewModel.selectType(MediaType.ANIME)
        advanceUntilIdle()

        val searched = viewModel.state.value as SearchUiState.Success
        assertEquals(listOf(anime), searched.items)
        assertEquals(MediaType.ANIME, searched.selectedType)
    }

    @Test
    fun `predictiveSuggestions actualiza por cada letra sin borrar resultados previos`() = runTest {
        val avengers = MediaItem("movie:1", "Avengers: Doomsday", year = 2026, type = MediaType.MOVIE)
        val avatar = MediaItem("movie:2", "Avatar", year = 2022, type = MediaType.MOVIE)
        val catalog = DiscoverFakeCatalogRepository(
            FakeCatalogRepository().apply {
                searchDelayMs = 400
                searchResult = listOf(avengers)
            },
            discoverItems = listOf(avengers, avatar),
        )
        val viewModel = SearchViewModel(
            searchMedia = SearchMediaUseCase(catalog),
            discoverMedia = DiscoverMediaUseCase(catalog),
        )
        viewModel.state.launchIn(backgroundScope)
        viewModel.predictiveSuggestions.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.onQueryChange("av")
        runCurrent()
        assertEquals(listOf(avengers, avatar), viewModel.predictiveSuggestions.value)

        viewModel.onQueryChange("aven")
        runCurrent()
        assertEquals(listOf(avengers), viewModel.predictiveSuggestions.value)

        // Tras el debounce muestra coincidencias instantáneas con isUpdating=true en vez de borrar la pantalla
        advanceTimeBy(SearchViewModel.DEBOUNCE_MS + 50)
        runCurrent()
        val updating = viewModel.state.value as SearchUiState.Success
        assertTrue(updating.isUpdating)
        assertEquals(listOf(avengers), updating.items)

        advanceUntilIdle()
        val finalState = viewModel.state.value as SearchUiState.Success
        assertEquals(false, finalState.isUpdating)
        assertEquals(listOf(avengers), finalState.items)
    }

    private class DiscoverFakeCatalogRepository(
        private val delegate: FakeCatalogRepository,
        private val discoverItems: List<MediaItem>,
    ) : CatalogRepository by delegate {
        override suspend fun discover(
            type: MediaType?,
            genre: String?,
            year: Int?,
            sort: String?,
            page: Int,
        ): Result<List<MediaItem>> = Result.success(
            discoverItems.filter { type == null || it.type == type },
        )
    }
}
