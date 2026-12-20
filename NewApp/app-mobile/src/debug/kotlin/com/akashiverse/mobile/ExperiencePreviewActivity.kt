package com.akashiverse.mobile

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.akashiverse.core.ui.component.havenBackdrop
import com.akashiverse.core.designsystem.theme.*
import com.akashiverse.core.domain.repository.IptvRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.*
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.feature.favorites.presentation.common.FavoritesContent
import com.akashiverse.feature.favorites.presentation.common.FavoritesViewModel
import com.akashiverse.feature.player.presentation.common.PlayerContent
import com.akashiverse.feature.player.presentation.common.PlayerUiState
import com.akashiverse.feature.settings.presentation.common.SettingsContent
import com.akashiverse.feature.settings.presentation.common.SettingsViewModel
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ExperiencePreviewServices {
    fun settings(): SettingsRepository
    fun library(): LibraryRepository
    fun iptv(): IptvRepository
    fun connection(): com.akashiverse.core.network.PlaybackConnectionMonitor
}

/** Debug-only: actual Room/preferences, production composables and original synthetic media. */
class ExperiencePreviewActivity : ComponentActivity() {
    private lateinit var controller: HavenPlayerController
    private val clockOffset = AtomicLong(0L)
    private val source = StreamSource("http://127.0.0.1:5563/multiaudio.mkv", format = StreamFormat.UNKNOWN)
    private val preferences = PlaybackPreferences(preferredAudioLanguage = "en", subtitlesEnabled = true, defaultPlaybackSpeed = 1.25f)
    private val previewStyle = MutableStateFlow(TitlePlaybackOverride())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = intent.getBooleanExtra("tv", false)
        requestedOrientation = if (tv || intent.getBooleanExtra("landscape", false)) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        val services = EntryPointAccessors.fromApplication(applicationContext, ExperiencePreviewServices::class.java)
        controller = HavenPlayerController(this, timerClockMs = { SystemClock.elapsedRealtime() + clockOffset.get() })
        @Suppress("UNCHECKED_CAST")
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
                SettingsViewModel::class.java -> SettingsViewModel(services.settings(), services.iptv(), services.library(), applicationContext, services.connection())
                else -> FavoritesViewModel(services.library(), services.settings())
            } as T
        }
        val settingsModel = ViewModelProvider(this, factory)[SettingsViewModel::class.java]
        val favoritesModel = ViewModelProvider(this, factory)[FavoritesViewModel::class.java]
        val scene = intent.getStringExtra("scene") ?: "player"
        setContent {
            val player by controller.state.collectAsState()
            val settings by settingsModel.state.collectAsState()
            val favorites by favoritesModel.state.collectAsState()
            val style by previewStyle.collectAsState()
            HavenTheme(typography = if (tv) HavenTvTypography else HavenTypography, spacing = if (tv) HavenSpacing.Tv else HavenSpacing(),
                interfaceTextScale = settings.playback.interfaceTextScale, reduceMotion = settings.playback.reduceMotion) {
                when (scene) {
                    "settings" -> Box(Modifier.fillMaxSize().havenBackdrop()) { SettingsContent(state = settings,
                        onExploreChange = settingsModel::setExploreEnabled, onSubmitPin = settingsModel::submitPin,
                        onCancelPin = settingsModel::cancelPinPrompt, onConfigurePin = settingsModel::configurePin,
                        onUpdatePreferences = settingsModel::updatePreferences, onResetSection = settingsModel::resetSection,
                        onTestConnection = settingsModel::testHavenConnection,
                        onSelectQuality = settingsModel::setPreferredQuality, onSelectAudioLanguage = settingsModel::setPreferredAudioLanguage,
                        onSelectMovieAudioLanguage = settingsModel::setMovieAudioLanguage, onSelectSeriesAudioLanguage = settingsModel::setSeriesAudioLanguage,
                        onSelectAnimeAudioLanguage = settingsModel::setAnimeAudioLanguage, onSubtitlesEnabledChange = settingsModel::setSubtitlesEnabled,
                        onSelectSubtitleLanguage = settingsModel::setPreferredSubtitleLanguage, onSubtitleFontScaleChange = settingsModel::setSubtitleFontScale,
                        onSubtitleBackgroundChange = settingsModel::setSubtitleBackground, onAutoPlayNextChange = settingsModel::setAutoPlayNextEpisode,
                        onPostPlaybackRecommendationsChange = settingsModel::setPostPlaybackRecommendations, onSetPeliapiUrl = settingsModel::setPeliapiBaseUrl,
                        onAddSource = settingsModel::addSource, onAddRecommendedSource = settingsModel::addRecommendedSource,
                        onRefreshSource = settingsModel::refreshSource, onRemoveSource = settingsModel::removeSource,
                        onConsumeMessage = settingsModel::consumeMessage, onSelectProfile = settingsModel::selectProfile,
                        onCreateProfile = settingsModel::createProfile, onRenameProfile = settingsModel::renameProfile,
                        onResetPlaybackPreferences = settingsModel::resetPlaybackPreferences) }
                    "library" -> Box(Modifier.fillMaxSize().havenBackdrop()) { FavoritesContent(favorites, onOpen = {}, onRemove = favoritesModel::remove, onAssignCollection = favoritesModel::assignCollection) }
                    else -> PlayerContent(state = PlayerUiState(isLoading = false, title = "Prueba de calidad y ajustes",
                            sources = listOf(source), player = player, preferredAudioLabel = "en",
                            subtitleFontScale = style.subtitleFontScale ?: 1f, subtitleBackground = style.subtitleBackground ?: SubtitleBackgroundStyle.SEMI_TRANSPARENT,
                            subtitleTextColor = style.subtitleTextColor ?: SubtitleTextColor.WHITE,
                            subtitlePosition = style.subtitlePosition ?: SubtitlePosition.BOTTOM, subtitleOffsetMs = style.subtitleOffsetMs ?: 0), controller = controller, onBack = { finish() },
                        onTogglePlayPause = { if (controller.player.playWhenReady) controller.pause() else controller.play() },
                        onSeekTo = controller::seekTo, onSelectSource = {}, onSelectVideoQuality = { controller.selectVideoQuality(it) },
                        onSetMaxVideoQuality = controller::setMaxVideoQuality, onSelectAudioTrack = { controller.selectAudioTrack(it) },
                        onSelectSubtitleTrack = controller::selectSubtitleTrack, onSetSubtitlesEnabled = controller::setSubtitlesEnabled,
                        onSetPlaybackSpeed = controller::setPlaybackSpeed, onToggleFavorite = {}, onAutoPlayNextEpisode = {},
                        onRetry = {}, onReplay = {}, onBrowse = {}, onRetryRecommendations = {}, onToggleRecommendationFavorite = {},
                        onHideRecommendation = {}, onUndoHiddenRecommendation = {}, onRestoreRecommendations = {}, autoHideControls = false,
                        isFullscreen = tv || intent.getBooleanExtra("landscape", false), onToggleFullscreen = {}, onSetSleepTimer = controller::setSleepTimer,
                        onUpdateSubtitleStyle = { previewStyle.value = it; controller.setSubtitleOffset(it.subtitleOffsetMs ?: 0) })
                }
            }
        }
        lifecycleScope.launch {
            if (scene == "library") {
                listOf("movie" to "Película de prueba", "series" to "Serie de prueba", "anime" to "Anime de prueba").forEach { (type, title) ->
                    val id = "peliapi:$type:qa-experience"
                    if (!services.library().isFavorite(id)) services.library().toggleFavorite(Favorite(id, FavoriteKind.VOD, title))
                }
            }
            if (scene == "player") controller.setSource(source, autoPlay = false, startPositionMs = 300_000L, preferences = preferences)
            if (intent.getBooleanExtra("runChecks", false)) runChecks(services)
        }
    }

    private suspend fun ready() = withTimeout(35_000L) {
        while (!controller.state.value.hasRenderedFirstFrame || controller.state.value.isBuffering || controller.state.value.isSwitchingPlayback) delay(50)
        check(controller.state.value.error == null)
    }

    private suspend fun runChecks(services: ExperiencePreviewServices) {
        val checks = JSONArray()
        val output = JSONObject().put("checks", checks)
        fun record(name: String) { checks.put(JSONObject().put("name", name).put("height", controller.state.value.videoHeightPx)
            .put("positionMs", controller.player.currentPosition).put("paused", !controller.player.playWhenReady)) }
        try {
            ready()
            check(controller.player.isCurrentMediaItemSeekable) { "Synthetic input must expose seekable cues for both video tracks" }
            check(kotlin.math.abs(controller.player.currentPosition - 300_000L) <= 250L) { "Initial position=${controller.player.currentPosition}" }
            check(controller.state.value.videoQualities.mapNotNull { it.heightPx }.toSet() == setOf(90, 180))
            val lower = controller.state.value.videoQualities.first { it.heightPx == 90 }.id
            check(controller.selectVideoQuality(lower))
            ready()
            check(controller.state.value.playbackChangeSucceeded == true && controller.state.value.videoHeightPx == 90)
            check(kotlin.math.abs(controller.player.currentPosition - 300_000L) <= 250L && !controller.player.playWhenReady) {
                "Position=${controller.player.currentPosition}; playWhenReady=${controller.player.playWhenReady}"
            }
            check(controller.player.playbackParameters.speed == 1.25f && controller.state.value.subtitlesEnabled)
            record("lower actual video quality retains five minutes pause speed and captions")

            check(controller.selectVideoQuality("auto"))
            ready()
            check(controller.state.value.playbackChangeSucceeded == true && controller.state.value.videoHeightPx == 180)
            record("maximum actual video quality selected again")

            controller.setSource(source, autoPlay = true, startPositionMs = 0, preferences = preferences)
            ready()
            withTimeout(15_000L) { while (controller.player.currentPosition < 6_000L) delay(50) }
            controller.pause()
            val captionPosition = controller.player.currentPosition
            withTimeout(5_000L) { while (controller.player.currentCues.cues.none { it.text?.contains("prueba 0") == true }) delay(50) }
            controller.setSubtitleOffset(-10_000)
            withTimeout(5_000L) { while (controller.player.currentCues.cues.none { it.text?.contains("prueba 1") == true }) delay(50) }
            controller.setSubtitleOffset(10_000)
            withTimeout(5_000L) { while (controller.player.currentCues.cues.isNotEmpty()) delay(50) }
            controller.setSubtitleOffset(0)
            withTimeout(5_000L) { while (controller.player.currentCues.cues.none { it.text?.contains("prueba 0") == true }) delay(50) }
            check(!controller.player.playWhenReady && kotlin.math.abs(controller.player.currentPosition - captionPosition) < 250L)
            record("real subtitle advancement delay and restoration keep paused video position")
            controller.setSource(source, autoPlay = false, startPositionMs = 300_000L, preferences = preferences)
            ready()

            controller.setSleepTimer(5)
            controller.play()
            clockOffset.addAndGet(300_001L)
            withTimeout(4_000L) { while (!controller.state.value.sleepTimerExpired) delay(50) }
            check(!controller.player.playWhenReady && controller.player.currentPosition >= 300_000L)
            record("elapsed timer expiry pauses real playback without losing position")

            val settings = services.settings()
            val library = services.library()
            val original = settings.currentProfileId
            settings.selectProfile(ViewerProfile.DEFAULT_ID)
            val id = "peliapi:movie:qa-profile-isolation"
            library.saveProgress(WatchProgress(id, positionMs = 300_000, durationMs = 900_000, updatedAt = 1))
            val existing = settings.viewerProfiles.first().firstOrNull { it.name == "QA Invitado" }
            if (existing == null) settings.createProfile("QA Invitado") else settings.selectProfile(existing.id)
            library.removeProgress(id)
            check(library.getProgress(id) == null)
            library.saveProgress(WatchProgress(id, positionMs = 60_000, durationMs = 900_000, updatedAt = 2))
            library.markEpisodeWatched(id, "episode-one", true)
            check(library.getProgress(id)?.positionMs == 60_000L)
            settings.selectProfile(ViewerProfile.DEFAULT_ID)
            check(library.getProgress(id)?.positionMs == 300_000L)
            check(library.observeCompletedEpisodes(id).first().isEmpty())
            record("actual Room profiles keep independent progress and watched episodes with legacy principal preserved")
            settings.selectProfile(original)
            val legacyPreferences = settings.playbackPreferences.first()
            val legacyTitles = settings.titlePlaybackOverrides.first()
            settings.selectProfile(ViewerProfile.DEFAULT_ID)
            val originalPublic = settings.publicPlaybackPreferences.first()
            val qaTitle = "peliapi:movie:qa-settings-style"
            settings.updatePublicPlaybackPreferences { it.copy(movieAudioLanguage = "en", subtitleTextColor = SubtitleTextColor.YELLOW,
                mobileQualityMode = StreamingQualityMode.DATA_SAVER, reduceMotion = true,
                audioLanguagePriorities = mapOf(MediaType.ANIME to listOf("es-419", "es-ES", "original"))) }
            settings.setPublicTitlePlaybackOverride(qaTitle, TitlePlaybackOverride(subtitleOffsetMs = -1500, subtitlePosition = SubtitlePosition.RAISED))
            val principalPublic = settings.publicPlaybackPreferences.first()
            val guest = settings.viewerProfiles.first().first { it.name == "QA Invitado" }
            settings.selectProfile(guest.id)
            check(settings.publicTitlePlaybackOverrides.first()[qaTitle] == null)
            settings.updatePublicPlaybackPreferences { it.copy(subtitleTextColor = SubtitleTextColor.CYAN, controlsTimeoutSeconds = 10) }
            val restarted = com.akashiverse.core.data.SettingsRepositoryImpl(applicationContext)
            check(restarted.currentProfileId == guest.id && restarted.publicPlaybackPreferences.first().subtitleTextColor == SubtitleTextColor.CYAN)
            restarted.selectProfile(ViewerProfile.DEFAULT_ID)
            check(restarted.publicPlaybackPreferences.first() == principalPublic)
            check(restarted.publicTitlePlaybackOverrides.first()[qaTitle]?.subtitleOffsetMs == -1500)
            settings.setPublicTitlePlaybackOverride("explore:qa-excluded", TitlePlaybackOverride(audioLanguage = "ja"))
            check(settings.publicTitlePlaybackOverrides.first().keys.none { it.startsWith("explore:") })
            check(settings.playbackPreferences.first() == legacyPreferences && settings.titlePlaybackOverrides.first() == legacyTitles)
            settings.selectProfile(ViewerProfile.DEFAULT_ID)
            settings.updatePublicPlaybackPreferences { originalPublic }
            settings.setPublicTitlePlaybackOverride(qaTitle, null)
            settings.selectProfile(original)
            record("public preferences and title styles survive restart per profile without changing adult legacy settings")
            output.put("success", true)
        } catch (error: Throwable) { output.put("success", false).put("error", error.stackTraceToString())
            .put("positionMs", controller.player.currentPosition).put("playWhenReady", controller.player.playWhenReady)
            .put("height", controller.state.value.videoHeightPx).put("subtitlesEnabled", controller.state.value.subtitlesEnabled)
            .put("changeSucceeded", controller.state.value.playbackChangeSucceeded).put("changeMessage", controller.state.value.playbackChangeMessage) }
        finally { File(filesDir, "experience-checks.json").writeText(output.toString(2)) }
    }

    override fun onDestroy() { controller.release(); super.onDestroy() }
}
