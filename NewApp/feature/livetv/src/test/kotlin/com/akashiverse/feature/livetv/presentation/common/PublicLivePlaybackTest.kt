package com.akashiverse.feature.livetv.presentation.common

import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.StreamingQualityMode
import com.akashiverse.core.model.SubtitlePosition
import com.akashiverse.core.model.SubtitleTextColor
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.network.PlaybackConnectionMonitor
import com.akashiverse.core.network.PlaybackConnectionStatus
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.core.player.MediaTrackOption
import com.akashiverse.core.player.PlayerState
import com.akashiverse.core.testing.MainDispatcherRule
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PublicLivePlaybackTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val source = StreamSource("https://stream.test/live.m3u8", format = StreamFormat.HLS)

    @Test
    fun `live resolution uses live audio priorities and network caps without changing stored prefs`() {
        val original = PlaybackPreferences(
            preferredQuality = VideoQualityPreference.UHD_4K,
            defaultPlaybackSpeed = 2f,
            audioLanguagePriorities = mapOf(MediaType.LIVE to listOf("en", "es")),
            wifiQualityMode = StreamingQualityMode.BALANCED,
            mobileQualityMode = StreamingQualityMode.DATA_SAVER,
            tvQualityMode = StreamingQualityMode.MAXIMUM,
        )
        assertEquals(VideoQualityPreference.P1080, original.forPublicLive(PlaybackNetwork.WIFI).preferredQuality)
        assertTrue(original.forPublicLive(PlaybackNetwork.WIFI).strictQualityLimit)
        assertEquals(VideoQualityPreference.P480, original.forPublicLive(PlaybackNetwork.MOBILE).preferredQuality)
        assertEquals(VideoQualityPreference.UHD_4K, original.forPublicLive(PlaybackNetwork.TV).preferredQuality)
        assertFalse(original.forPublicLive(PlaybackNetwork.TV).strictQualityLimit)
        val live = original.forPublicLive(PlaybackNetwork.TV)
        assertEquals("en", live.preferredAudioLanguage)
        assertEquals(listOf("en", "es"), live.effectiveAudioLanguages)
        assertEquals(1f, live.defaultPlaybackSpeed)
        assertFalse(live.autoPlayNextEpisode)
        assertEquals(2f, original.defaultPlaybackSpeed)
        assertEquals(VideoQualityPreference.P360, original.copy(preferredQuality = VideoQualityPreference.P360)
            .forPublicLive(PlaybackNetwork.MOBILE).preferredQuality)
        assertEquals(VideoQualityPreference.P720, original.copy(
            mobileQualityMode = StreamingQualityMode.MAXIMUM, wifiOnlyHighQuality = true,
        ).forPublicLive(PlaybackNetwork.MOBILE).preferredQuality)
    }

    @Test
    fun `public preference and network changes update owned playback without reloading the channel`() = runTest {
        val settings = PublicLiveTestSettings()
        val fixture = LiveControllerFixture()
        val network = MutableStateFlow(PlaybackConnectionStatus(PlaybackNetwork.WIFI, "Wi-Fi", false, false, false))
        val monitor = mockk<PlaybackConnectionMonitor> {
            every { status } returns network
            every { currentNetwork() } answers { network.value.network }
        }
        val playback = PublicLivePlayback(backgroundScope, fixture.controller, settings, monitor) {}
        playback.play(source)
        runCurrent()

        settings.publicPreferences.value = settings.publicPreferences.value.copy(
            mobileQualityMode = StreamingQualityMode.DATA_SAVER,
            preferredAudioLanguage = "en",
            subtitlesEnabled = true,
            preferredSubtitleLanguage = "en",
            subtitleFontScale = 1.5f,
            subtitleTextColor = SubtitleTextColor.YELLOW,
            subtitlePosition = SubtitlePosition.TOP,
            controlsTimeoutSeconds = 9,
        )
        fixture.state.value = fixture.state.value.copy(subtitleTracks = listOf(
            MediaTrackOption("off", "Sin subtítulos", true),
            MediaTrackOption("text-es", "Español", false, "es"),
            MediaTrackOption("text-en", "English", false, "en"),
        ))
        network.value = network.value.copy(network = PlaybackNetwork.MOBILE)
        runCurrent()

        assertEquals(VideoQualityPreference.P480, playback.preferences.value.preferredQuality)
        assertEquals(9, playback.preferences.value.controlsTimeoutSeconds)
        assertEquals(SubtitlePosition.TOP, playback.preferences.value.subtitlePosition)
        verify { fixture.controller.setMaxVideoQuality(VideoQualityPreference.P480, true) }
        verify { fixture.controller.updateAudioSubtitlePreferences(match {
            it.preferredAudioLanguage == "en" && it.effectiveAudioLanguages.first() == "en" &&
                it.subtitlesEnabled && it.preferredSubtitleLanguage == "en"
        }) }
        verify(exactly = 0) { fixture.controller.setSubtitlesEnabled(any()) }
        verify(exactly = 0) { fixture.controller.selectSubtitleTrack(any()) }
        verify(exactly = 1) { fixture.controller.setSource(any(), true, true, 0L, any()) }
        verify(exactly = 0) { fixture.controller.stop() }
        verify(exactly = 0) { fixture.controller.seekTo(any()) }

        settings.publicPreferences.value = settings.publicPreferences.value.copy(subtitlesEnabled = false)
        runCurrent()
        verify { fixture.controller.updateAudioSubtitlePreferences(match { !it.subtitlesEnabled }) }
    }

    @Test
    fun `profile change clears owned playback and never stops another feature source`() = runTest {
        val settings = PublicLiveTestSettings()
        val fixture = LiveControllerFixture()
        var invalidations = 0
        val playback = PublicLivePlayback(backgroundScope, fixture.controller, settings, null) { invalidations++ }
        playback.play(source)
        runCurrent()
        // A different object with the same URL still belongs to the other feature.
        fixture.state.value = PlayerState(currentSource = source.copy())
        settings.createProfile("Otro perfil")
        runCurrent()

        assertNull(playback.player.value.currentSource)
        verify(exactly = 0) { fixture.controller.stop() }
        verify(exactly = 0) { fixture.controller.setMaxVideoQuality(any(), any()) }
        assertTrue(invalidations > 0)
        playback.stop()
        verify(exactly = 0) { fixture.controller.stop() }
    }

    @Test
    fun `changing profile stops its own direct stream and rejects a stale selection`() = runTest {
        val settings = PublicLiveTestSettings()
        val fixture = LiveControllerFixture()
        val playback = PublicLivePlayback(backgroundScope, fixture.controller, settings, null) {}
        val oldProfile = playback.currentProfileId()
        playback.play(source)
        runCurrent()
        settings.createProfile("Otro perfil")
        runCurrent()

        assertNull(playback.player.value.currentSource)
        verify(exactly = 1) { fixture.controller.stop() }
        assertFalse(playback.play(source, oldProfile))
        verify(exactly = 1) { fixture.controller.setSource(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `network policy changes apply strict constraints even when quality cap is unchanged`() = runTest {
        val settings = PublicLiveTestSettings(PlaybackPreferences(
            preferredQuality = VideoQualityPreference.P480,
            mobileQualityMode = StreamingQualityMode.DATA_SAVER,
        ))
        val fixture = LiveControllerFixture()
        val network = MutableStateFlow(PlaybackConnectionStatus(PlaybackNetwork.WIFI, "Wi-Fi", false, false, false))
        val monitor = mockk<PlaybackConnectionMonitor> {
            every { status } returns network
            every { currentNetwork() } answers { network.value.network }
        }
        val playback = PublicLivePlayback(backgroundScope, fixture.controller, settings, monitor) {}
        playback.play(source)
        runCurrent()
        network.value = network.value.copy(network = PlaybackNetwork.MOBILE)
        runCurrent()
        assertTrue(playback.preferences.value.strictQualityLimit)
        verify { fixture.controller.setMaxVideoQuality(VideoQualityPreference.P480, true) }

        network.value = network.value.copy(network = PlaybackNetwork.WIFI)
        runCurrent()
        assertFalse(playback.preferences.value.strictQualityLimit)
        verify { fixture.controller.setMaxVideoQuality(VideoQualityPreference.P480, false) }
        verify(exactly = 1) { fixture.controller.setSource(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `first caption tracks do not turn native audio fallback into a manual CC choice`() = runTest {
        val settings = PublicLiveTestSettings(PlaybackPreferences(
            subtitlesEnabled = false, subtitlesOnAudioFallback = true,
            preferredAudioLanguage = "es", preferredSubtitleLanguage = "es",
        ))
        val fixture = LiveControllerFixture()
        val playback = PublicLivePlayback(backgroundScope, fixture.controller, settings, null) {}
        playback.play(source)
        runCurrent()

        // Native policy has enabled Spanish CC because the actual selected audio is English.
        fixture.state.value = fixture.state.value.copy(
            audioTracks = listOf(MediaTrackOption("audio-en", "English", true, "en")),
            subtitlesEnabled = true,
            subtitleTracks = listOf(
                MediaTrackOption("off", "Sin subtítulos", false),
                MediaTrackOption("text-es", "Español", true, "es"),
            ),
        )
        runCurrent()

        assertTrue(playback.player.value.subtitlesEnabled)
        verify(exactly = 0) { fixture.controller.setSubtitlesEnabled(any()) }
        verify(exactly = 0) { fixture.controller.selectSubtitleTrack(any()) }
        verify(exactly = 0) { fixture.controller.updateAudioSubtitlePreferences(any()) }
        verify(exactly = 1) { fixture.controller.setSource(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `changed fallback and audio preferences reach native policy without overriding manual OFF`() = runTest {
        val settings = PublicLiveTestSettings(PlaybackPreferences(subtitlesEnabled = false))
        val fixture = LiveControllerFixture()
        val playback = PublicLivePlayback(backgroundScope, fixture.controller, settings, null) {}
        playback.play(source)
        runCurrent()

        // Snapshot after a real player control has selected OFF; the helper must leave it alone.
        fixture.state.value = fixture.state.value.copy(
            audioTracks = listOf(MediaTrackOption("audio-en", "English", true, "en")),
            subtitlesEnabled = false,
            subtitleTracks = listOf(
                MediaTrackOption("off", "Sin subtítulos", true),
                MediaTrackOption("text-es", "Español", false, "es"),
            ),
        )
        runCurrent()
        settings.publicPreferences.value = settings.publicPreferences.value.copy(subtitlesOnAudioFallback = true)
        runCurrent()
        verify { fixture.controller.updateAudioSubtitlePreferences(match {
            !it.subtitlesEnabled && it.subtitlesOnAudioFallback && it.effectiveAudioLanguages.first() == "es"
        }) }

        settings.publicPreferences.value = settings.publicPreferences.value.copy(
            audioLanguagePriorities = mapOf(MediaType.LIVE to listOf("fr", "es", "original")),
            preferredSubtitleLanguage = "fr",
        )
        runCurrent()
        verify { fixture.controller.updateAudioSubtitlePreferences(match {
            !it.subtitlesEnabled && it.subtitlesOnAudioFallback &&
                it.effectiveAudioLanguages == listOf("fr", "es", "original") && it.preferredSubtitleLanguage == "fr"
        }) }
        assertFalse(playback.player.value.subtitlesEnabled)
        verify(exactly = 0) { fixture.controller.setSubtitlesEnabled(any()) }
        verify(exactly = 0) { fixture.controller.selectSubtitleTrack(any()) }
        verify(exactly = 0) { fixture.controller.player }
        verify(exactly = 1) { fixture.controller.setSource(any(), any(), any(), any(), any()) }
    }
}

/** Deliberately fails if live playback reads or writes the legacy configuration. */
internal class PublicLiveTestSettings(
    initial: PlaybackPreferences = PlaybackPreferences(preferredQuality = VideoQualityPreference.AUTO),
    private val delegate: FakeSettingsRepository = FakeSettingsRepository(),
) : SettingsRepository by delegate {
    val publicPreferences = MutableStateFlow(initial)
    override val publicPlaybackPreferences: Flow<PlaybackPreferences> = publicPreferences
    override val hiddenChannels: Flow<Set<String>> = MutableStateFlow(emptySet())
    override val playbackPreferences: Flow<PlaybackPreferences> get() = error("Legacy settings read")
    override suspend fun updatePlaybackPreferences(transform: (PlaybackPreferences) -> PlaybackPreferences) {
        error("Legacy settings write")
    }
}

internal class LiveControllerFixture {
    val state = MutableStateFlow(PlayerState())
    val controller = mockk<HavenPlayerController>(relaxed = true)

    init {
        every { controller.state } returns state
        every { controller.setSource(any(), any(), any(), any(), any()) } answers {
            val prefs = arg<PlaybackPreferences>(4)
            state.value = PlayerState(currentSource = firstArg(), isLive = thirdArg(),
                maxQuality = prefs.preferredQuality, playbackSpeed = prefs.defaultPlaybackSpeed)
        }
        every { controller.stop() } answers { state.value = PlayerState() }
        every { controller.setMaxVideoQuality(any(), any()) } answers { state.value = state.value.copy(maxQuality = firstArg()) }
    }
}
