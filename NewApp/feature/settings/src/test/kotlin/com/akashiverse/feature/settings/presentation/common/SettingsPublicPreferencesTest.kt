package com.akashiverse.feature.settings.presentation.common

import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.PlaybackSettingsSection
import com.akashiverse.core.model.SubtitlePosition
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.ViewerProfile
import com.akashiverse.core.model.resetSection
import com.akashiverse.core.network.PlaybackConnectionMonitor
import com.akashiverse.core.network.PlaybackConnectionStatus
import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeIptvRepository
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import com.akashiverse.feature.settings.ApiConnectionProbe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsPublicPreferencesTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test fun `generic preferences and resets affect only public preferences of active profile`() = runTest {
        val settings = FakeSettingsRepository()
        val legacy = settings.playbackPreferences.first()
        val model = SettingsViewModel(settings, FakeIptvRepository())
        model.state.launchIn(backgroundScope)
        advanceUntilIdle()
        model.updatePreferences { it.copy(reduceMotion = true, subtitlePosition = SubtitlePosition.TOP) }
        advanceUntilIdle()
        val customized = model.state.value.playback
        assertTrue(customized.reduceMotion)
        assertEquals(SubtitlePosition.TOP, customized.subtitlePosition)
        model.resetSection(PlaybackSettingsSection.APPEARANCE)
        advanceUntilIdle()
        assertEquals(customized.resetSection(PlaybackSettingsSection.APPEARANCE), model.state.value.playback)
        settings.createProfile("Otro")
        advanceUntilIdle()
        model.setPreferredQuality(VideoQualityPreference.P480)
        advanceUntilIdle()
        model.resetPlaybackPreferences()
        advanceUntilIdle()
        assertEquals(VideoQualityPreference.AUTO, model.state.value.playback.preferredQuality)
        settings.selectProfile(ViewerProfile.DEFAULT_ID)
        advanceUntilIdle()
        assertEquals(SubtitlePosition.TOP, model.state.value.playback.subtitlePosition)
        assertEquals(legacy, settings.playbackPreferences.first())
    }

    @Test fun `legacy audio selectors remove only their own priority entry`() = runTest {
        val settings = FakeSettingsRepository(initialPlayback = PlaybackPreferences(
            audioLanguagePriorities = mapOf(
                MediaType.MOVIE to listOf("ja", "en"),
                MediaType.SERIES to listOf("en", "es"),
                MediaType.ANIME to listOf("ja", "es"),
            ),
        ))
        val model = SettingsViewModel(settings, FakeIptvRepository())
        model.state.launchIn(backgroundScope)
        advanceUntilIdle()
        model.setMovieAudioLanguage("es")
        advanceUntilIdle()
        assertEquals("es", model.state.value.playback.audioLanguageFor(MediaType.MOVIE))
        assertFalse(MediaType.MOVIE in model.state.value.playback.audioLanguagePriorities)
        assertTrue(MediaType.SERIES in model.state.value.playback.audioLanguagePriorities)
        model.setSeriesAudioLanguage("ja")
        model.setAnimeAudioLanguage(null)
        advanceUntilIdle()
        assertEquals("ja", model.state.value.playback.audioLanguageFor(MediaType.SERIES))
        assertNull(model.state.value.playback.audioLanguageFor(MediaType.ANIME))
        assertTrue(model.state.value.playback.audioLanguagePriorities.isEmpty())
        assertEquals(3, settings.playbackPreferences.first().audioLanguagePriorities.size)
    }

    @Test fun `monitor label and last issue follow the selected profile`() = runTest {
        val settings = FakeSettingsRepository()
        val issues = MutableStateFlow(mapOf(ViewerProfile.DEFAULT_ID to "La reproducción se interrumpió"))
        val monitor = mockk<PlaybackConnectionMonitor>()
        every { monitor.status } returns flowOf(PlaybackConnectionStatus(PlaybackNetwork.WIFI, "Wi-Fi", false, false, false))
        every { monitor.lastPlaybackIssues } returns issues
        val model = SettingsViewModel(settings, FakeIptvRepository(), connectionMonitor = monitor)
        model.state.launchIn(backgroundScope)
        advanceUntilIdle()
        assertEquals("Wi-Fi", model.state.value.networkLabel)
        assertEquals("La reproducción se interrumpió", model.state.value.lastPlaybackIssue)
        settings.createProfile("Otro")
        advanceUntilIdle()
        assertNull(model.state.value.lastPlaybackIssue)
        settings.selectProfile(ViewerProfile.DEFAULT_ID)
        advanceUntilIdle()
        assertEquals("La reproducción se interrumpió", model.state.value.lastPlaybackIssue)
    }

    @Test fun `new checks supersede old checks and URL or profile changes clear diagnostics`() = runTest {
        mockkConstructor(ApiConnectionProbe::class)
        try {
            val old = CompletableDeferred<String>()
            var checks = 0
            coEvery { anyConstructed<ApiConnectionProbe>().check(any()) } coAnswers {
                if (checks++ == 0) old.await() else "API disponible · 1 ms"
            }
            val settings = FakeSettingsRepository(peliapiBaseUrl = "http://localhost/prefix")
            val model = SettingsViewModel(settings, FakeIptvRepository())
            model.state.launchIn(backgroundScope)
            advanceUntilIdle()
            model.testHavenConnection()
            advanceUntilIdle()
            assertTrue(model.state.value.isTestingConnection)
            model.testHavenConnection()
            advanceUntilIdle()
            old.complete("resultado obsoleto")
            advanceUntilIdle()
            assertEquals("API disponible · 1 ms", model.state.value.connectionStatus)
            assertTrue(model.state.value.connectionCheckedAtMs != null)
            settings.setPeliapiBaseUrl("http://localhost/another")
            advanceUntilIdle()
            assertNull(model.state.value.connectionStatus)
            assertNull(model.state.value.connectionCheckedAtMs)
            model.testHavenConnection()
            advanceUntilIdle()
            settings.createProfile("Otro")
            advanceUntilIdle()
            assertNull(model.state.value.connectionStatus)
            assertFalse(model.state.value.isTestingConnection)
        } finally {
            unmockkConstructor(ApiConnectionProbe::class)
        }
    }
}
