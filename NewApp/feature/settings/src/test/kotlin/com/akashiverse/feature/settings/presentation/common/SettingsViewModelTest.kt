package com.akashiverse.feature.settings.presentation.common

import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeIptvRepository
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import com.akashiverse.core.model.VideoQualityPreference
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @Test fun `reset affects general preferences without deleting title overrides or profiles`() = runTest {
        val settings = FakeSettingsRepository(initialPlayback = com.akashiverse.core.model.PlaybackPreferences(
            preferredQuality = VideoQualityPreference.P480, subtitlesEnabled = true),
            initialTitleOverrides = mapOf("movie:one" to com.akashiverse.core.model.TitlePlaybackOverride(audioLanguage = "en")))
        settings.createProfile("Familia")
        val model = SettingsViewModel(settings, FakeIptvRepository())
        model.state.launchIn(backgroundScope)
        advanceUntilIdle()
        model.resetPlaybackPreferences()
        advanceUntilIdle()
        assertEquals(VideoQualityPreference.AUTO, model.state.value.playback.preferredQuality)
        assertFalse(model.state.value.playback.subtitlesEnabled)
        assertEquals(2, model.state.value.profiles.size)
        assertEquals("Familia", model.state.value.activeProfile.name)
        assertEquals(1, settings.titlePlaybackOverrides.first().size)
    }

    @Test fun `profile creation selection and invalid duplicate give a clear result`() = runTest {
        val settings = FakeSettingsRepository()
        val model = SettingsViewModel(settings, FakeIptvRepository())
        model.state.launchIn(backgroundScope)
        model.createProfile("Invitado")
        advanceUntilIdle()
        assertEquals("Invitado", model.state.value.activeProfile.name)
        model.selectProfile(com.akashiverse.core.model.ViewerProfile.DEFAULT_ID)
        advanceUntilIdle()
        assertEquals("Principal", model.state.value.activeProfile.name)
        model.createProfile("Invitado")
        advanceUntilIdle()
        assertEquals(2, model.state.value.profiles.size)
        assertTrue(model.state.value.message != null)
    }

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun postPlaybackCanBeDisabledWithoutChangingEpisodeAutoplay() = runTest {
        val settings = FakeSettingsRepository()
        val model = SettingsViewModel(settings, FakeIptvRepository())
        model.state.launchIn(backgroundScope)
        advanceUntilIdle()
        model.setPostPlaybackRecommendations(false)
        advanceUntilIdle()
        assertFalse(model.state.value.playback.postPlaybackRecommendations)
        assertTrue(model.state.value.playback.autoPlayNextEpisode)
        model.setPostPlaybackRecommendations(true)
        advanceUntilIdle()
        assertTrue(model.state.value.playback.postPlaybackRecommendations)
    }

    @Test
    fun `explorar inicia desactivado y sin pin`() = runTest {
        val viewModel = SettingsViewModel(FakeSettingsRepository(), FakeIptvRepository())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.exploreEnabled)
        assertFalse(state.pinConfigured)
        assertFalse(state.pinPromptVisible)
        assertNull(state.pinError)
        assertTrue(state.sources.isEmpty())
    }

    @Test
    fun `activar explorar sin pin no pide verificacion`() = runTest {
        val settings = FakeSettingsRepository()
        val viewModel = SettingsViewModel(settings, FakeIptvRepository())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.setExploreEnabled(true)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.exploreEnabled)
        assertFalse(viewModel.state.value.pinPromptVisible)
    }

    @Test
    fun `con pin configurado hace falta verificarlo antes de activar`() = runTest {
        val settings = FakeSettingsRepository(initialPin = "1234")
        val viewModel = SettingsViewModel(settings, FakeIptvRepository())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.setExploreEnabled(true)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.exploreEnabled)
        assertTrue(viewModel.state.value.pinPromptVisible)
        assertTrue(viewModel.state.value.pinConfigured)

        viewModel.submitPin("0000")
        advanceUntilIdle()

        assertFalse(viewModel.state.value.exploreEnabled)
        assertEquals("PIN incorrecto", viewModel.state.value.pinError)

        viewModel.submitPin("1234")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.exploreEnabled)
        assertFalse(viewModel.state.value.pinPromptVisible)
        assertNull(viewModel.state.value.pinError)
        assertEquals(listOf(true), settings.exploreChanges)
    }

    @Test
    fun `cancelar el dialogo mantiene explorar desactivado`() = runTest {
        val viewModel = SettingsViewModel(FakeSettingsRepository(initialPin = "1234"), FakeIptvRepository())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.setExploreEnabled(true)
        advanceUntilIdle()
        viewModel.cancelPinPrompt()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.exploreEnabled)
        assertFalse(viewModel.state.value.pinPromptVisible)
    }

    @Test
    fun `un pin con formato invalido no se guarda`() = runTest {
        val settings = FakeSettingsRepository()
        val viewModel = SettingsViewModel(settings, FakeIptvRepository())
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.configurePin("12")
        advanceUntilIdle()

        assertEquals("El PIN debe tener entre 4 y 6 dígitos", viewModel.state.value.pinError)
        assertFalse(viewModel.state.value.pinConfigured)

        viewModel.configurePin("1234")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.pinConfigured)
        assertEquals("PIN guardado", viewModel.state.value.message)
    }

    @Test
    fun `agregar una fuente la persiste y la refresca`() = runTest {
        val iptv = FakeIptvRepository().apply { refreshResult = Result.success(3) }
        val viewModel = SettingsViewModel(FakeSettingsRepository(), iptv)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.addSource("Lista personal", "https://example.test/lista.m3u")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(1, state.sources.size)
        assertEquals("Lista personal", state.sources.first().name)
        assertEquals(1, iptv.refreshCalls.size)
        assertEquals("Fuente agregada: 3 canales", state.message)
    }

    @Test
    fun `agregar una fuente recomendada usa el id estable del catalogo`() = runTest {
        val iptv = FakeIptvRepository().apply { refreshResult = Result.success(5) }
        val viewModel = SettingsViewModel(FakeSettingsRepository(), iptv)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.addRecommendedSource("iptv-org:mx")
        advanceUntilIdle()

        val state = viewModel.state.value
        val source = state.sources.single()
        assertEquals("iptv-org:mx", source.id)
        assertEquals("https://iptv-org.github.io/iptv/countries/mx.m3u", source.url)
        assertEquals(listOf("iptv-org:mx"), iptv.refreshCalls)
        assertEquals("«iptv-org · México» agregada: 5 canales", state.message)
        assertTrue(state.recommendedSources.any { it.id == "iptv-org:mx" })
    }

    @Test
    fun `rechaza fuentes sin url http`() = runTest {
        val iptv = FakeIptvRepository()
        val viewModel = SettingsViewModel(FakeSettingsRepository(), iptv)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.addSource("Lista", "ftp://example.test/lista.m3u")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.sources.isEmpty())
        assertTrue(iptv.refreshCalls.isEmpty())
        assertEquals("La URL debe empezar por http:// o https://", viewModel.state.value.message)
    }

    @Test
    fun `quitar una fuente la elimina del estado`() = runTest {
        val iptv = FakeIptvRepository()
        val viewModel = SettingsViewModel(FakeSettingsRepository(), iptv)
        viewModel.state.launchIn(backgroundScope)
        advanceUntilIdle()

        viewModel.addSource("Lista", "https://example.test/lista.m3u")
        advanceUntilIdle()
        val sourceId = viewModel.state.value.sources.single().id

        viewModel.removeSource(sourceId)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.sources.isEmpty())
    }
}
