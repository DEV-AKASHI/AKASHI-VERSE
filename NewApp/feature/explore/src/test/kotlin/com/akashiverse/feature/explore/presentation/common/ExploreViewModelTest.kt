package com.akashiverse.feature.explore.presentation.common

import com.akashiverse.core.domain.repository.ExploreRepository
import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.ExploreFeed
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `explore categories, providers and actors are populated`() {
        assertTrue(ExploreViewModel.EXPLORE_CATEGORIES.isNotEmpty())
        assertTrue(ExploreViewModel.EXPLORE_ACTORS.isNotEmpty())
        assertEquals(5, ExploreViewModel.EXPLORE_PROVIDERS.size)
        assertEquals("explore_ph", ExploreViewModel.EXPLORE_PROVIDERS.first().first)
        assertTrue(ExploreViewModel.EXPLORE_PROVIDERS.any { it.first == "explore_je" })
        assertTrue(ExploreSortOrder.UHD_4K in ExploreSortOrder.entries)
    }

    @Test
    fun `explore ready state preserves sort order, provider and filters`() {
        val items = listOf(
            MediaItem(id = "1", title = "Alfa", type = MediaType.MOVIE, year = 2026),
        )
        val state = ExploreUiState.Ready(
            items = items,
            selectedCategory = "Latina",
            selectedActor = "Mia Khalifa",
            selectedProvider = "explore_ep",
            sortOrder = ExploreSortOrder.MOST_VIEWED,
        )
        assertEquals("Latina", state.selectedCategory)
        assertEquals("Mia Khalifa", state.selectedActor)
        assertEquals("explore_ep", state.selectedProvider)
        assertEquals(ExploreSortOrder.MOST_VIEWED, state.sortOrder)
        assertEquals(1, state.items.size)
    }

    @Test
    fun `cuando explore esta desactivado emite Disabled y no llama al repositorio`() = runTest {
        val settings = FakeSettingsRepository(exploreEnabled = false)
        val repository = FakeExploreRepository()
        val viewModel = ExploreViewModel(repository, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertEquals(ExploreUiState.Disabled, viewModel.state.value)
        assertTrue(repository.catalogCalls.isEmpty())
    }

    @Test
    fun `cuando hay PIN inicia en PinLocked desbloquea y re-bloquea con lockNow`() = runTest {
        val settings = FakeSettingsRepository(exploreEnabled = true, initialPin = "1234")
        val repository = FakeExploreRepository(
            catalog = listOf(
                CatalogSection(
                    id = "explore-best",
                    title = "Lo mejor ahora",
                    items = listOf(MediaItem(id = "v1", title = "Video Uno", type = MediaType.MOVIE)),
                ),
            ),
        )
        val viewModel = ExploreViewModel(repository, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertEquals(ExploreUiState.PinLocked(), viewModel.state.value)

        viewModel.submitPin("0000")
        advanceUntilIdle()
        assertEquals(ExploreUiState.PinLocked(error = "PIN incorrecto"), viewModel.state.value)

        viewModel.submitPin("1234")
        advanceUntilIdle()
        val ready = viewModel.state.value as ExploreUiState.Ready
        assertTrue(ready.isPinConfigured)
        assertEquals(1, ready.items.size)
        assertEquals(ExploreFeed.TOP_DAY, repository.catalogCalls.first().first)

        viewModel.lockNow()
        advanceUntilIdle()
        assertEquals(ExploreUiState.PinLocked(), viewModel.state.value)
    }

    @Test
    fun `sin PIN configurado expone isPinConfigured false, carga BEST y pagina el inicio`() = runTest {
        val settings = FakeSettingsRepository(exploreEnabled = true, initialPin = null)
        val repository = FakeExploreRepository(
            catalogPages = mapOf(
                (ExploreFeed.TOP_DAY to 1) to listOf(
                    MediaItem(id = "v1", title = "Mejor 1", type = MediaType.MOVIE, providerId = "explore_xv"),
                ),
                (ExploreFeed.TOP_DAY to 2) to listOf(
                    MediaItem(id = "v2", title = "Mejor 2", type = MediaType.MOVIE, providerId = "explore_ep"),
                ),
                (ExploreFeed.RECENT to 1) to listOf(
                    MediaItem(id = "v3", title = "Reciente 1", type = MediaType.MOVIE, providerId = "explore_xn"),
                ),
            ),
        )
        val viewModel = ExploreViewModel(repository, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val ready = viewModel.state.value as ExploreUiState.Ready
        assertFalse(ready.isPinConfigured)
        assertTrue(ready.canLoadMore)
        assertEquals(listOf("v1"), ready.items.map { it.id })

        viewModel.loadMore()
        advanceUntilIdle()
        val afterPage2 = viewModel.state.value as ExploreUiState.Ready
        assertEquals(listOf("v1", "v2"), afterPage2.items.map { it.id })

        viewModel.setSortOrder(ExploreSortOrder.RECENT)
        advanceUntilIdle()
        val recentState = viewModel.state.value as ExploreUiState.Ready
        assertEquals(ExploreSortOrder.RECENT, recentState.sortOrder)
        assertEquals(listOf("v3"), recentState.items.map { it.id })

        viewModel.selectProvider("explore_ep")
        advanceUntilIdle()
        assertEquals("explore_ep", repository.catalogCalls.last().third)
    }

    @Test
    fun `busqueda y loadMore paginan resultados sin duplicados`() = runTest {
        val settings = FakeSettingsRepository(exploreEnabled = true)
        val page1 = listOf(
            MediaItem(id = "v1", title = "Latina Uno", type = MediaType.MOVIE),
            MediaItem(id = "v2", title = "Latina Dos", type = MediaType.MOVIE),
        )
        val page2 = listOf(
            MediaItem(id = "v2", title = "Latina Dos", type = MediaType.MOVIE),
            MediaItem(id = "v3", title = "Latina Tres", type = MediaType.MOVIE),
        )
        val repository = FakeExploreRepository(
            searchPages = mapOf(
                1 to page1,
                2 to page2,
                3 to listOf(MediaItem(id = "v3", title = "Latina Tres", type = MediaType.MOVIE)),
            ),
        )
        val viewModel = ExploreViewModel(repository, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.onQueryChange("latina")
        advanceUntilIdle()

        val afterSearch = viewModel.state.value as ExploreUiState.Ready
        assertFalse(afterSearch.isSearching)
        assertTrue(afterSearch.canLoadMore)
        assertEquals(listOf("v1", "v2"), afterSearch.items.map { it.id })
        assertEquals(listOf("latina" to 1), repository.searchCalls.filter { it.first == "latina" })

        viewModel.loadMore()
        advanceUntilIdle()

        val afterPage2 = viewModel.state.value as ExploreUiState.Ready
        assertFalse(afterPage2.isLoadingMore)
        assertTrue(afterPage2.canLoadMore)
        assertEquals(listOf("v1", "v2", "v3"), afterPage2.items.map { it.id })
        assertEquals(listOf("latina" to 1, "latina" to 2), repository.searchCalls.filter { it.first == "latina" })

        viewModel.loadMore()
        advanceUntilIdle()

        val afterPage3 = viewModel.state.value as ExploreUiState.Ready
        assertFalse(afterPage3.isLoadingMore)
        assertFalse(afterPage3.canLoadMore)
        assertEquals(listOf("v1", "v2", "v3"), afterPage3.items.map { it.id })
    }

    @Test
    fun `hub de explorar puebla top 10, recomendaciones y cambia categoria recomendada`() = runTest {
        val settings = FakeSettingsRepository(exploreEnabled = true)
        val topDay = (1..12).map { i ->
            MediaItem(id = "day-$i", title = "Top Dia $i", type = MediaType.MOVIE, rating = 9.0)
        }
        val best = listOf(MediaItem(id = "best-1", title = "Mejor 4K", type = MediaType.MOVIE, rating = 9.8))
        val repository = FakeExploreRepository(
            catalogPages = mapOf(
                (ExploreFeed.TOP_DAY to 1) to topDay,
                (ExploreFeed.BEST to 1) to best,
                (ExploreFeed.TOP_WEEK to 1) to listOf(MediaItem(id = "wk-1", title = "Semana 1", type = MediaType.MOVIE)),
                (ExploreFeed.MOST_VIEWED to 1) to listOf(MediaItem(id = "mv-1", title = "Visto 1", type = MediaType.MOVIE)),
            ),
            searchPages = mapOf(
                1 to listOf(MediaItem(id = "cat-1", title = "Categoria HD", type = MediaType.MOVIE)),
            ),
        )
        val viewModel = ExploreViewModel(repository, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val hub = viewModel.state.value as ExploreUiState.Ready
        assertTrue(hub.showHubSections)
        assertEquals(10, hub.top10Items.size)
        assertTrue(hub.recommendedItems.isNotEmpty())
        assertTrue(hub.topWeekItems.isNotEmpty())
        assertTrue(hub.mostViewedItems.isNotEmpty())
        assertTrue(hub.bestOfBestItems.isNotEmpty())
        assertEquals(listOf("cat-1"), hub.categoryRecItems.map { it.id })

        viewModel.selectRecommendationCategory("4K")
        advanceUntilIdle()
        val updated = viewModel.state.value as ExploreUiState.Ready
        assertEquals("4K", updated.selectedRecCategory)
        assertTrue(repository.searchCalls.any { it.first == "4K" && it.second == 1 })
    }

    private class FakeExploreRepository(
        private val catalog: List<CatalogSection> = emptyList(),
        private val catalogPages: Map<Pair<ExploreFeed, Int>, List<MediaItem>> = emptyMap(),
        private val searchPages: Map<Int, List<MediaItem>> = emptyMap(),
    ) : ExploreRepository {
        val catalogCalls = mutableListOf<Triple<ExploreFeed, Int, String?>>()
        val searchCalls = mutableListOf<Pair<String, Int>>()

        override suspend fun getCatalog(
            feed: ExploreFeed,
            page: Int,
            providerId: String?,
        ): Result<List<CatalogSection>> {
            catalogCalls += Triple(feed, page, providerId)
            val paged = catalogPages[feed to page]
            return if (paged != null) {
                Result.success(listOf(CatalogSection(id = "feed", title = "Feed", items = paged)))
            } else {
                Result.success(catalog)
            }
        }

        override suspend fun search(
            query: String,
            page: Int,
            feed: ExploreFeed,
            providerId: String?,
        ): Result<List<MediaItem>> {
            searchCalls += query to page
            return Result.success(searchPages[page].orEmpty())
        }

        override suspend fun getRecommendations(
            mediaId: String,
            genres: List<String>,
            title: String,
            limit: Int,
        ): Result<List<MediaItem>> = Result.success(emptyList())
    }
}
