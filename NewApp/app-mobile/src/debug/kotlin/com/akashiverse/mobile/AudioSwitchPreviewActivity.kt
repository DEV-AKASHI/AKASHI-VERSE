package com.akashiverse.mobile

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.akashiverse.core.designsystem.theme.HavenSpacing
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.designsystem.theme.HavenTypography
import com.akashiverse.core.designsystem.theme.HavenTvTypography
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.feature.player.presentation.common.PlayerContent
import com.akashiverse.feature.player.presentation.common.PlayerUiState
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

/** Debug-only integration checks against original synthetic media on a loopback test server. */
class AudioSwitchPreviewActivity : ComponentActivity() {
    private lateinit var controller: HavenPlayerController
    private val sources = listOf("multiaudio.mkv", "alternate.mkv", "broken.mp4", "short.mkv", "slow.mkv")
        .map { StreamSource("http://127.0.0.1:5563/$it", format = StreamFormat.UNKNOWN) }
    private val preferences = PlaybackPreferences(preferredAudioLanguage = "en", subtitlesEnabled = false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = intent.getBooleanExtra("tv", false)
        val landscape = tv || intent.getBooleanExtra("landscape", false)
        requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        controller = HavenPlayerController(this)
        setContent {
            val player by controller.state.collectAsState()
            HavenTheme(typography = if (tv) HavenTvTypography else HavenTypography,
                spacing = if (tv) HavenSpacing.Tv else HavenSpacing()) {
                PlayerContent(
                    state = PlayerUiState(isLoading = false, title = "Prueba de audio", sources = sources,
                        selectedIndex = sources.indexOfFirst { it.url == player.currentSource?.url }.coerceAtLeast(0), player = player),
                    controller = controller, onBack = { finish() },
                    onTogglePlayPause = { if (controller.player.playWhenReady) controller.pause() else controller.play() },
                    onSeekTo = controller::seekTo,
                    onSelectSource = { controller.switchSource(sources[it], preferences) },
                    onSelectVideoQuality = controller::selectVideoQuality, onSetMaxVideoQuality = controller::setMaxVideoQuality,
                    onSelectAudioTrack = { controller.selectAudioTrack(it) }, onSelectSubtitleTrack = controller::selectSubtitleTrack,
                    onSetSubtitlesEnabled = controller::setSubtitlesEnabled, onSetPlaybackSpeed = controller::setPlaybackSpeed,
                    onToggleFavorite = {}, onSelectEpisode = {}, onAutoPlayNextEpisode = {}, onRetry = {},
                    onReplay = {}, onBrowse = {}, onRetryRecommendations = {}, onToggleRecommendationFavorite = {},
                    onHideRecommendation = {}, onUndoHiddenRecommendation = {}, onRestoreRecommendations = {},
                    autoHideControls = false, isFullscreen = landscape, onToggleFullscreen = {},
                )
            }
        }
        controller.setSource(sources[0], startPositionMs = 300_000L, preferences = preferences)
        if (intent.getBooleanExtra("runChecks", true)) lifecycleScope.launch { runChecks() }
    }

    private suspend fun awaitReady() = withTimeout(35_000L) {
        while (!controller.state.value.hasRenderedFirstFrame || controller.state.value.durationMs <= 0 ||
            controller.state.value.isBuffering || controller.state.value.isSwitchingPlayback) delay(50)
        check(controller.state.value.error == null) { controller.state.value.error.orEmpty() }
    }

    private suspend fun awaitChange() {
        withTimeout(25_000L) { while (controller.state.value.isSwitchingPlayback) delay(50) }
        awaitReady()
    }

    private suspend fun runChecks() {
        val results = JSONArray()
        val output = JSONObject().put("checks", results)
        fun record(name: String) {
            val state = controller.state.value
            results.put(JSONObject().put("name", name).put("positionMs", controller.player.currentPosition)
                .put("playWhenReady", controller.player.playWhenReady).put("speed", controller.player.playbackParameters.speed)
                .put("selectedAudio", state.audioTracks.firstOrNull { it.selected }?.languageTag)
                .put("subtitlesEnabled", state.subtitlesEnabled).put("source", state.currentSource?.url?.substringAfterLast('/')))
        }
        try {
            awaitReady()
            check(controller.state.value.audioLanguageCount == 2)
            check(controller.player.isCurrentMediaItemSeekable)
            record("real bilingual media ready at five minutes")
            fun track(language: String) = controller.state.value.audioTracks.first { it.languageTag == language }.id
            fun assertPosition(position: Long, paused: Boolean) {
                check(kotlin.math.abs(controller.player.currentPosition - position) < 3_000L)
                check(controller.player.playWhenReady != paused)
            }
            check(controller.selectAudioTrack(track("es")))
            awaitChange()
            check(controller.state.value.audioTracks.any { it.selected && it.languageTag == "es" })
            assertPosition(300_000L, false)
            check(!controller.state.value.subtitlesEnabled)
            record("native Spanish audio retains position and subtitles off")

            controller.pause()
            controller.seekTo(0)
            delay(300)
            check(controller.selectAudioTrack(track("en")))
            awaitChange()
            assertPosition(0L, true)
            record("native English audio at zero stays paused")

            controller.seekTo(300_000L)
            controller.setPlaybackSpeed(1.5f)
            controller.setSubtitlesEnabled(true)
            delay(300)
            check(controller.state.value.subtitlesEnabled)
            check(controller.switchSource(sources[1], preferences.copy(preferredAudioLanguage = "es", subtitlesEnabled = true)))
            awaitChange()
            assertPosition(300_000L, true)
            check(controller.player.playbackParameters.speed == 1.5f)
            check(controller.state.value.subtitlesEnabled)
            check(controller.state.value.audioTracks.any { it.selected && it.languageTag == "es" })
            record("alternate source retains five minutes pause speed and captions")

            for ((index, name) in listOf(2 to "HTTP failure rollback", 3 to "different duration rollback")) {
                check(controller.switchSource(sources[index], preferences))
                awaitChange()
                check(controller.state.value.currentSource == sources[1])
                assertPosition(300_000L, true)
                check(controller.state.value.audioTracks.any { it.selected && it.languageTag == "es" })
                check(controller.state.value.subtitlesEnabled)
                record(name)
            }
            check(controller.switchSource(sources[0], preferences, expectedAudioLanguage = "es"))
            awaitChange()
            check(controller.state.value.currentSource == sources[1])
            assertPosition(300_000L, true)
            record("incorrect advertised language rollback")

            val started = android.os.SystemClock.elapsedRealtime()
            check(controller.switchSource(sources[4], preferences))
            awaitChange()
            check(android.os.SystemClock.elapsedRealtime() - started < 24_000L)
            check(controller.state.value.currentSource == sources[1])
            assertPosition(300_000L, true)
            record("nonresponsive source has bounded rollback")

            controller.play()
            delay(400)
            check(controller.switchSource(sources[0], preferences))
            awaitChange()
            assertPosition(300_000L, false)
            record("playing intent survives alternate source")

            check(controller.switchSource(sources[4], preferences))
            delay(200)
            controller.stop()
            delay(21_000L)
            check(controller.state.value.currentSource == null && !controller.player.playWhenReady)
            record("stop cancels pending switch without resurrecting playback")
            output.put("success", true)
        } catch (error: Throwable) {
            output.put("success", false).put("error", error.stackTraceToString())
        } finally {
            File(filesDir, "audio-switch-checks.json").writeText(output.toString(2))
        }
    }

    override fun onDestroy() {
        controller.release()
        super.onDestroy()
    }
}
