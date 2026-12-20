package com.akashiverse.feature.livetv.presentation.common

import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.core.player.PlayerState
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeIptvRepository
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveTvViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val anime1 = Channel(
        id = "anime-1",
        name = "Anime One",
        url = "https://stream.test/anime1.m3u8",
        group = "Anime",
    )
    private val anime2 = Channel(
        id = "anime-2",
        name = "Anime Two",
        url = "https://stream.test/anime2.m3u8",
        group = "Anime",
    )
    private val news1 = Channel(
        id = "news-1",
        name = "Noticias 24h",
        url = "https://stream.test/news1.m3u8",
        group = "Noticias",
    )

    private fun createController(
        playerState: MutableStateFlow<PlayerState> = MutableStateFlow(PlayerState()),
    ): HavenPlayerController = mockk(relaxed = true) {
        every { state } returns playerState
        every { setSource(any(), any(), any(), any(), any()) } answers {
            playerState.value = PlayerState(
                currentSource = firstArg(),
                isLive = thirdArg(),
                maxQuality = arg<PlaybackPreferences>(4).preferredQuality,
            )
        }
    }

    @Test
    fun `selectGroup filtra canales del grupo seleccionado y vuelve a todos con null`() = runTest {
        val repository = FakeIptvRepository(channels = listOf(anime1, anime2, news1))
        val viewModel = LiveTvViewModel(repository, createController())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertNull(viewModel.state.value.selectedGroupId)
        assertEquals(3, viewModel.state.value.channels.size)

        viewModel.selectGroup("Anime")
        advanceUntilIdle()

        assertEquals("Anime", viewModel.state.value.selectedGroupId)
        assertEquals(listOf("anime-1", "anime-2"), viewModel.state.value.channels.map { it.id })

        viewModel.selectGroup(null)
        advanceUntilIdle()

        assertNull(viewModel.state.value.selectedGroupId)
        assertEquals(3, viewModel.state.value.channels.size)
    }

    @Test
    fun `zapping respeta el filtro de grupo activo`() = runTest {
        val repository = FakeIptvRepository(channels = listOf(anime1, anime2, news1))
        val viewModel = LiveTvViewModel(repository, createController())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.selectGroup("Anime")
        advanceUntilIdle()

        viewModel.playChannel(anime1)
        advanceUntilIdle()
        assertEquals("anime-1", viewModel.state.value.currentChannelId)

        viewModel.nextChannel()
        advanceUntilIdle()
        assertEquals("anime-2", viewModel.state.value.currentChannelId)

        viewModel.nextChannel()
        advanceUntilIdle()
        assertEquals("anime-1", viewModel.state.value.currentChannelId)
    }

    @Test
    fun `errores consecutivos menores al umbral mantienen el canal actual`() = runTest {
        val playerState = MutableStateFlow(PlayerState())
        val controller = createController(playerState)
        val repository = FakeIptvRepository(channels = listOf(anime1, anime2))
        val viewModel = LiveTvViewModel(repository, controller)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.playChannel(anime1)
        advanceUntilIdle()

        playerState.value = playerState.value.copy(playbackErrorCount = 2, error = "Timeout")
        advanceUntilIdle()

        assertEquals("anime-1", viewModel.state.value.currentChannelId)
        assertEquals(listOf("anime-1", "anime-2"), viewModel.state.value.channels.map { it.id })
    }

    @Test
    fun `tres errores consecutivos ocultan el canal fallido y saltan al siguiente`() = runTest {
        val playerState = MutableStateFlow(PlayerState())
        val controller = createController(playerState)
        val repository = FakeIptvRepository(channels = listOf(anime1, anime2, news1))
        val viewModel = LiveTvViewModel(repository, controller)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.playChannel(anime1)
        advanceUntilIdle()

        playerState.value = playerState.value.copy(playbackErrorCount = 3, error = "Stream caido")
        advanceUntilIdle()

        assertEquals("anime-1", viewModel.state.value.currentChannelId)
        assertTrue(viewModel.state.value.channels.any { it.id == "anime-1" })
        verify(exactly = 0) { controller.setSource(match { it.url == anime2.url }, any(), any(), any(), any()) }
    }

    @Test
    fun `un error temporal conserva el ultimo canal para poder reintentar`() = runTest {
        val playerState = MutableStateFlow(PlayerState())
        val controller = createController(playerState)
        val repository = FakeIptvRepository(channels = listOf(news1))
        val viewModel = LiveTvViewModel(repository, controller)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.playChannel(news1)
        advanceUntilIdle()

        playerState.value = playerState.value.copy(playbackErrorCount = 3, error = "Sin señal")
        advanceUntilIdle()

        assertEquals("news-1", viewModel.state.value.currentChannelId)
        assertEquals(1, viewModel.state.value.channels.size)
        verify(exactly = 0) { controller.stop() }
    }

    @Test
    fun `los errores de red no ocultan canales en SettingsRepository`() = runTest {
        val playerState = MutableStateFlow(PlayerState())
        val controller = createController(playerState)
        val repository = FakeIptvRepository(channels = listOf(anime1, anime2))
        val settings = RecordingHiddenChannelsSettingsRepository()
        val viewModel = LiveTvViewModel(repository, controller, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.playChannel(anime1)
        advanceUntilIdle()

        playerState.value = playerState.value.copy(playbackErrorCount = 3, error = "Error de red")
        advanceUntilIdle()

        assertTrue(settings.hiddenFlow.value.isEmpty())
        assertEquals("anime-1", viewModel.state.value.currentChannelId)
        assertEquals(listOf("anime-1", "anime-2"), viewModel.state.value.channels.map { it.id })
    }

    @Test
    fun `channel selection applies public live preferences and profile switch clears its view`() = runTest {
        val fixture = LiveControllerFixture()
        val settings = PublicLiveTestSettings(PlaybackPreferences(
            preferredQuality = VideoQualityPreference.P720,
            defaultPlaybackSpeed = 2f,
            controlsTimeoutSeconds = 9,
        ))
        val viewModel = LiveTvViewModel(FakeIptvRepository(channels = listOf(anime1)), fixture.controller, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()
        viewModel.playChannel(anime1)
        advanceUntilIdle()

        assertEquals(anime1.id, viewModel.state.value.currentChannelId)
        assertEquals(9, viewModel.state.value.playbackPreferences.controlsTimeoutSeconds)
        verify { fixture.controller.setSource(match { it.url == anime1.url }, true, true, 0L,
            match { it.preferredQuality == VideoQualityPreference.P720 && it.defaultPlaybackSpeed == 1f && !it.autoPlayNextEpisode }) }

        fixture.state.value = PlayerState(currentSource = StreamSource("https://stream.test/movie.mp4", format = StreamFormat.MP4))
        settings.createProfile("Otro perfil")
        advanceUntilIdle()

        assertNull(viewModel.state.value.currentChannelId)
        assertNull(viewModel.state.value.player.currentSource)
        verify(exactly = 0) { fixture.controller.stop() }
        viewModel.stopPlayback()
        verify(exactly = 0) { fixture.controller.stop() }
    }

    @Test
    fun `playChannel con canal hibrido no invoca ExoPlayer y mantiene canal activo`() = runTest {
        val hybrid = Channel(
            id = "openplayer:espn",
            name = "ESPN",
            url = "https://openplayer.sbs/e/channel/espn",
            group = "Deportes",
            headers = mapOf("X-Haven-Playback" to "embed"),
        )
        val controller = createController()
        val viewModel = LiveTvViewModel(FakeIptvRepository(channels = listOf(anime1, hybrid)), controller)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        assertTrue(hybrid.isHybridEmbed)
        assertFalse(anime1.isHybridEmbed)

        viewModel.playChannel(hybrid)
        advanceUntilIdle()

        assertEquals(hybrid.id, viewModel.state.value.currentChannelId)
        assertEquals(hybrid, viewModel.state.value.currentChannel)
        assertNull(viewModel.state.value.error)
        verify(exactly = 0) { controller.setSource(any(), any(), any(), any(), any()) }
    }

    private class RecordingHiddenChannelsSettingsRepository(
        private val delegate: FakeSettingsRepository = FakeSettingsRepository(),
    ) : SettingsRepository by delegate {
        val hiddenFlow = MutableStateFlow<Set<String>>(emptySet())

        override val hiddenChannels: Flow<Set<String>> = hiddenFlow

        override suspend fun hideChannel(channelId: String) {
            hiddenFlow.update { it + channelId }
        }

        override suspend fun restoreHiddenChannels() {
            hiddenFlow.value = emptySet()
        }
    }
}
