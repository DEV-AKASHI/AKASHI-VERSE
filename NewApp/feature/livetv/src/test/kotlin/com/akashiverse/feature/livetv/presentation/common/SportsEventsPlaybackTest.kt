package com.akashiverse.feature.livetv.presentation.common

import com.akashiverse.core.domain.repository.SportsRepository
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.SportsAgendaEvent
import com.akashiverse.core.model.SportsSignalOption
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SportsEventsPlaybackTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val direct = SportsSignalOption("direct", "Directo", directStreamUrl = "https://stream.test/direct.m3u8")
    private val embed = SportsSignalOption("embed", "Alternativa", embedUrl = "https://signal.test/embed")
    private val event = SportsAgendaEvent("event", "Partido", time = "12:00", options = listOf(direct, embed))
    private val resolved = StreamSource("https://stream.test/resolved.m3u8", format = StreamFormat.HLS)

    private fun repository() = mockk<SportsRepository> {
        coEvery { getAgenda() } returns Result.success(listOf(event))
        coEvery { resolveSignal(any()) } returns Result.success(resolved)
    }

    @Test
    fun `both direct and resolved sports signals apply public live preferences`() = runTest {
        val settings = PublicLiveTestSettings(PlaybackPreferences(
            preferredQuality = VideoQualityPreference.P720,
            defaultPlaybackSpeed = 2f,
            subtitlesEnabled = true,
            controlsTimeoutSeconds = 8,
        ))
        val fixture = LiveControllerFixture()
        val viewModel = SportsEventsViewModel(repository(), fixture.controller, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.selectSignal(event, direct)
        advanceUntilIdle()
        assertEquals(direct.id, viewModel.state.value.activeSignalId)
        assertEquals(8, viewModel.state.value.playbackPreferences.controlsTimeoutSeconds)
        verify { fixture.controller.setSource(match { it.url == direct.directStreamUrl }, true, true, 0L,
            match { it.preferredQuality == VideoQualityPreference.P720 && it.defaultPlaybackSpeed == 1f &&
                !it.autoPlayNextEpisode && it.subtitlesEnabled }) }

        viewModel.selectSignal(event, embed)
        advanceUntilIdle()
        assertEquals(embed.id, viewModel.state.value.activeSignalId)
        verify { fixture.controller.setSource(resolved, true, true, 0L,
            match { it.preferredQuality == VideoQualityPreference.P720 && it.defaultPlaybackSpeed == 1f &&
                !it.autoPlayNextEpisode && it.subtitlesEnabled }) }

        settings.publicPreferences.value = settings.publicPreferences.value.copy(controlsTimeoutSeconds = 12)
        advanceUntilIdle()
        assertEquals(12, viewModel.state.value.playbackPreferences.controlsTimeoutSeconds)
        verify(exactly = 2) { fixture.controller.setSource(any(), any(), any(), any(), any()) }
        viewModel.stopPlayback()
    }

    @Test
    fun `profile switch cancels pending signal and clears the old sports view`() = runTest {
        val result = CompletableDeferred<Result<StreamSource>>()
        val repository = repository()
        coEvery { repository.resolveSignal(any()) } coAnswers { result.await() }
        val settings = PublicLiveTestSettings()
        val fixture = LiveControllerFixture()
        val viewModel = SportsEventsViewModel(repository, fixture.controller, settings)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.selectSignal(event, embed)
        runCurrent()
        assertEquals(embed.id, viewModel.state.value.resolvingSignalId)
        settings.createProfile("Otro perfil")
        runCurrent()
        result.complete(Result.success(resolved))
        advanceUntilIdle()

        assertFalse(viewModel.state.value.hasActivePlayback)
        assertNull(viewModel.state.value.activeSignalTitle)
        assertNull(viewModel.state.value.resolvingSignalId)
        assertNull(viewModel.state.value.player.currentSource)
        verify(exactly = 0) { fixture.controller.setSource(any(), any(), any(), any(), any()) }
        verify(exactly = 0) { fixture.controller.stop() }
    }

    @Test
    fun `stopping cancels an in flight signal resolution`() = runTest {
        val result = CompletableDeferred<Result<StreamSource>>()
        val repository = repository()
        coEvery { repository.resolveSignal(any()) } coAnswers { result.await() }
        val fixture = LiveControllerFixture()
        val viewModel = SportsEventsViewModel(repository, fixture.controller)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.selectSignal(event, embed)
        runCurrent()
        viewModel.stopPlayback()
        result.complete(Result.success(resolved))
        advanceUntilIdle()

        assertFalse(viewModel.state.value.hasActivePlayback)
        verify(exactly = 0) { fixture.controller.setSource(any(), any(), any(), any(), any()) }
    }
}
