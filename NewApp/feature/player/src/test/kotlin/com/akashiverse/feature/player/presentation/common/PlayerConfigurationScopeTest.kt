package com.akashiverse.feature.player.presentation.common

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.akashiverse.core.domain.usecase.*
import com.akashiverse.core.model.*
import com.akashiverse.core.player.*
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.*
import io.mockk.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PlayerConfigurationScopeTest {
    @get:Rule val main = MainDispatcherRule()
    private val source = StreamSource("https://media.test/movie.mp4", format = StreamFormat.MP4)

    private fun controller(state: MutableStateFlow<PlayerState>, qualitySucceeds: Boolean): HavenPlayerController {
        val controller = mockk<HavenPlayerController>(relaxed = true)
        val native = mockk<androidx.media3.common.Player>(relaxed = true)
        every { controller.state } returns state
        every { controller.player } returns native
        every { native.playWhenReady } returns false
        every { controller.setSource(any(), any(), any(), any(), any()) } answers {
            state.value = state.value.copy(currentSource = firstArg(), positionMs = arg<Long>(3), durationMs = 900_000)
        }
        every { controller.selectVideoQuality("720") } answers {
            state.value = state.value.copy(isSwitchingPlayback = false, playbackChangeSucceeded = qualitySucceeds,
                videoHeightPx = if (qualitySucceeds) 720 else 1080)
            true
        }
        return controller
    }

    @Test fun `session title and general preferences are separate and a global save preserves other audio types`() = runTest {
        val preferences = PlaybackPreferences(preferredQuality = VideoQualityPreference.UHD_4K,
            movieAudioLanguage = "en", seriesAudioLanguage = "ja", subtitlesEnabled = true)
        val settings = FakeSettingsRepository(initialPlayback = preferences)
        val library = FakeLibraryRepository(history = listOf(WatchProgress("movie:one", positionMs = 300_000,
            durationMs = 900_000, updatedAt = 1)))
        val catalog = FakeCatalogRepository().apply {
            streamsResult = listOf(source)
            detailResult = Result.success(MediaDetail("movie:one", "Una película", type = MediaType.MOVIE))
        }
        val playerState = MutableStateFlow(PlayerState(videoQualities = listOf(MediaTrackOption("720", "720p", false, heightPx = 720))))
        val controller = controller(playerState, true)
        val model = PlayerViewModel(SavedStateHandle(mapOf(PlayerViewModel.ARG_MEDIA_ID to "movie:one")),
            ResolveStreamUseCase(catalog), SaveWatchProgressUseCase(library), catalog, library,
            ToggleFavoriteUseCase(library), settings, controller)
        val store = ViewModelStore().apply { put("player", model) }
        try {
            model.state.launchIn(backgroundScope)
            runCurrent()
            model.selectVideoQuality("720")
            runCurrent()
            assertTrue(model.state.value.canSaveConfiguration)
            assertEquals(VideoQualityPreference.UHD_4K, settings.publicPlaybackPreferences.first().preferredQuality)
            assertTrue(settings.publicTitlePlaybackOverrides.first().isEmpty())
            model.saveConfigurationForTitle()
            runCurrent()
            assertEquals(VideoQualityPreference.P720, settings.publicTitlePlaybackOverrides.first()["movie:one"]?.preferredQuality)
            assertEquals(VideoQualityPreference.UHD_4K, settings.publicPlaybackPreferences.first().preferredQuality)
            model.setSubtitlesEnabled(false)
            model.saveConfigurationGlobally()
            runCurrent()
            val saved = settings.publicPlaybackPreferences.first()
            assertEquals(VideoQualityPreference.P720, saved.preferredQuality)
            assertEquals("ja", saved.seriesAudioLanguage)
            assertFalse(saved.subtitlesEnabled)
            assertTrue(settings.publicTitlePlaybackOverrides.first().isEmpty())
            assertEquals(300_000L, playerState.value.positionMs)
        } finally { store.clear() }
    }

    @Test fun `subtitle style is saved for the public title and reset restores profile style`() = runTest {
        val settings = FakeSettingsRepository()
        val library = FakeLibraryRepository()
        val catalog = FakeCatalogRepository().apply { streamsResult = listOf(source) }
        val player = MutableStateFlow(PlayerState())
        val controller = controller(player, true)
        val model = PlayerViewModel(SavedStateHandle(mapOf(PlayerViewModel.ARG_MEDIA_ID to "movie:one")),
            ResolveStreamUseCase(catalog), SaveWatchProgressUseCase(library), catalog, library,
            ToggleFavoriteUseCase(library), settings, controller)
        val store = ViewModelStore().apply { put("player", model) }
        try {
            model.state.launchIn(backgroundScope)
            runCurrent()
            model.updateSubtitleStyle(TitlePlaybackOverride(subtitleOffsetMs = -1500,
                subtitleTextColor = SubtitleTextColor.YELLOW, subtitlePosition = SubtitlePosition.RAISED))
            runCurrent()
            assertTrue(model.state.value.canSaveConfiguration)
            assertEquals(-1500, model.state.value.subtitleOffsetMs)
            verify { controller.setSubtitleOffset(-1500) }
            model.saveConfigurationForTitle()
            runCurrent()
            assertEquals(-1500, settings.publicTitlePlaybackOverrides.first()["movie:one"]?.subtitleOffsetMs)
            assertEquals(0, settings.publicPlaybackPreferences.first().subtitleOffsetMs)
            assertTrue(settings.titlePlaybackOverrides.first().isEmpty())
            model.clearTitleConfiguration()
            runCurrent()
            assertEquals(0, model.state.value.subtitleOffsetMs)
            assertEquals(SubtitleTextColor.WHITE, model.state.value.subtitleTextColor)
            assertFalse(model.state.value.canSaveConfiguration)
        } finally { store.clear() }
    }

    @Test fun `adult playback retains legacy settings and rejects the new subtitle configuration`() = runTest {
        val settings = FakeSettingsRepository(initialPlayback = PlaybackPreferences(preferredQuality = VideoQualityPreference.P720))
        settings.updatePublicPlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.P480,
            subtitleTextColor = SubtitleTextColor.YELLOW, controlsTimeoutSeconds = 10) }
        val library = FakeLibraryRepository()
        val catalog = FakeCatalogRepository().apply { streamsResult = listOf(source) }
        val player = MutableStateFlow(PlayerState())
        val controller = controller(player, true)
        val model = PlayerViewModel(SavedStateHandle(mapOf(PlayerViewModel.ARG_MEDIA_ID to "explore:qa-exclusion")),
            ResolveStreamUseCase(catalog), SaveWatchProgressUseCase(library), catalog, library,
            ToggleFavoriteUseCase(library), settings, controller)
        val store = ViewModelStore().apply { put("player", model) }
        try {
            model.state.launchIn(backgroundScope)
            runCurrent()
            assertFalse(model.state.value.enhancedSettings)
            assertEquals(SubtitleTextColor.WHITE, model.state.value.subtitleTextColor)
            assertEquals(5, model.state.value.controlsTimeoutSeconds)
            model.updateSubtitleStyle(TitlePlaybackOverride(subtitleOffsetMs = 2500))
            runCurrent()
            assertEquals(0, model.state.value.subtitleOffsetMs)
            assertFalse(model.state.value.canSaveConfiguration)
            assertEquals(VideoQualityPreference.P720, settings.playbackPreferences.first().preferredQuality)
            assertEquals(VideoQualityPreference.P480, settings.publicPlaybackPreferences.first().preferredQuality)
        } finally { store.clear() }
    }

    @Test fun `making title audio general updates the priority without losing other content preferences`() = runTest {
        val settings = FakeSettingsRepository(initialPlayback = PlaybackPreferences(movieAudioLanguage = "es", seriesAudioLanguage = "en",
            audioLanguagePriorities = mapOf(MediaType.MOVIE to listOf("es", "en", "original"))),
            initialTitleOverrides = mapOf("movie:one" to TitlePlaybackOverride(audioLanguage = "ja")))
        val library = FakeLibraryRepository()
        val catalog = FakeCatalogRepository().apply { streamsResult = listOf(source) }
        val player = MutableStateFlow(PlayerState())
        val model = PlayerViewModel(SavedStateHandle(mapOf(PlayerViewModel.ARG_MEDIA_ID to "movie:one")),
            ResolveStreamUseCase(catalog), SaveWatchProgressUseCase(library), catalog, library,
            ToggleFavoriteUseCase(library), settings, controller(player, true))
        val store = ViewModelStore().apply { put("player", model) }
        try {
            model.state.launchIn(backgroundScope)
            runCurrent()
            model.saveConfigurationGlobally()
            runCurrent()
            val saved = settings.publicPlaybackPreferences.first()
            assertEquals("ja", saved.audioLanguageFor(MediaType.MOVIE))
            assertEquals(listOf("ja", "es", "en", "original"), saved.audioPriorityFor(MediaType.MOVIE))
            assertEquals("en", saved.audioLanguageFor(MediaType.SERIES))
            assertEquals("es", settings.playbackPreferences.first().audioLanguageFor(MediaType.MOVIE))
        } finally { store.clear() }
    }

    @Test fun `failed quality change cannot be offered as a saved preference`() = runTest {
        val settings = FakeSettingsRepository()
        val library = FakeLibraryRepository()
        val catalog = FakeCatalogRepository().apply { streamsResult = listOf(source) }
        val playerState = MutableStateFlow(PlayerState(videoQualities = listOf(MediaTrackOption("720", "720p", false, heightPx = 720))))
        val model = PlayerViewModel(SavedStateHandle(mapOf(PlayerViewModel.ARG_MEDIA_ID to "movie:one")),
            ResolveStreamUseCase(catalog), SaveWatchProgressUseCase(library), catalog, library,
            ToggleFavoriteUseCase(library), settings, controller(playerState, false))
        val store = ViewModelStore().apply { put("player", model) }
        try {
            model.state.launchIn(backgroundScope)
            runCurrent()
            model.selectVideoQuality("720")
            runCurrent()
            assertFalse(model.state.value.canSaveConfiguration)
            assertTrue(settings.publicTitlePlaybackOverrides.first().isEmpty())
        } finally { store.clear() }
    }
}
