package com.akashiverse.mobile

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.akashiverse.core.designsystem.theme.HavenSpacing
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.designsystem.theme.HavenTypography
import com.akashiverse.core.designsystem.theme.HavenTvTypography
import com.akashiverse.core.model.Episode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.Season
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.core.player.PlayerState
import com.akashiverse.feature.player.presentation.common.PlayerContent
import com.akashiverse.feature.player.presentation.common.PlayerUiState

/** Debug-only rendering fixture; it never resolves or plays a network video. */
class EpisodeContinuityPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = intent.getBooleanExtra("tv", false)
        val fullscreen = tv || intent.getBooleanExtra("landscape", false)
        requestedOrientation = if (fullscreen) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (fullscreen) WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        val source = StreamSource("https://cdn.example/fixture.mp4", format = StreamFormat.MP4)
        val episodes = listOf(Episode("anime:fixture:s1:e1", 1, 1, "El comienzo"), Episode("anime:fixture:s1:e2", 2, 1, "El viaje continúa"))
        val detail = MediaDetail("anime:fixture", "Vista de prueba", year = 2026, type = MediaType.ANIME,
            overview = "Escena de diseño con una sinopsis extensa para comprobar que el título, los controles, la barra de progreso y el siguiente episodio siguen siendo accesibles en una pantalla horizontal pequeña.",
            genres = listOf("Aventura", "Fantasía"),
            seasons = listOf(Season(1, "Temporada 1", episodes)))
        setContent {
            val controller = remember { HavenPlayerController(applicationContext) }
            DisposableEffect(controller) { onDispose { controller.release() } }
            HavenTheme(spacing = if (tv) HavenSpacing.Tv else HavenSpacing(), typography = if (tv) HavenTvTypography else HavenTypography) {
                PlayerContent(
                    state = PlayerUiState(isLoading = false, title = "Vista de prueba · T1 · Cap. 1", detail = detail,
                        sources = listOf(source), activeEpisodeId = episodes[0].id, isEpisodic = true,
                        nextEpisodeId = episodes[1].id, nextEpisodeLabel = "T1 E2 · El viaje continúa",
                        autoPlayNextEpisode = false, player = PlayerState(isPlaying = true, hasRenderedFirstFrame = true,
                            durationMs = 1_440_000L, positionMs = 1_355_000L, currentSource = source)),
                    controller = controller, onBack = { finish() }, onTogglePlayPause = {}, onSeekTo = {},
                    onSelectSource = {}, onSelectVideoQuality = {}, onSetMaxVideoQuality = {}, onSelectAudioTrack = {},
                    onSelectSubtitleTrack = {}, onSetSubtitlesEnabled = {}, onSetPlaybackSpeed = {}, onToggleFavorite = {},
                    onSelectEpisode = {}, onAutoPlayNextEpisode = {}, onRetry = {}, onReplay = {}, onBrowse = {},
                    onRetryRecommendations = {}, onToggleRecommendationFavorite = {}, onHideRecommendation = {},
                    onUndoHiddenRecommendation = {}, onRestoreRecommendations = {}, autoHideControls = false,
                    isFullscreen = fullscreen, onToggleFullscreen = {}, showTouchLock = false,
                )
            }
        }
    }
}
