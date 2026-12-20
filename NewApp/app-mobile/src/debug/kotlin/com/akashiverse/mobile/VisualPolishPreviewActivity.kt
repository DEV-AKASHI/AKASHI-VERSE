package com.akashiverse.mobile

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.akashiverse.core.designsystem.theme.HavenSpacing
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.designsystem.theme.HavenTypography
import com.akashiverse.core.designsystem.theme.HavenTvTypography
import com.akashiverse.core.ui.component.havenBackdrop
import com.akashiverse.core.model.*
import com.akashiverse.feature.detail.presentation.common.HavenTrailerPreview
import com.akashiverse.feature.home.presentation.common.ContinueWatchingItem
import com.akashiverse.feature.home.presentation.common.HomeContent
import com.akashiverse.feature.home.presentation.common.HomeFilterState
import com.akashiverse.feature.home.presentation.common.HomeUiState
import com.akashiverse.feature.settings.presentation.common.SettingsContent
import com.akashiverse.feature.settings.presentation.common.SettingsUiState
import com.akashiverse.feature.search.presentation.common.SearchContent
import com.akashiverse.feature.search.presentation.common.SearchUiState
import org.json.JSONArray

/** Controlled visual-review scenes using production composables; excluded from release. */
class VisualPolishPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = intent.getBooleanExtra("tv", false)
        requestedOrientation = if (tv) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        if (tv) WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        val rows = JSONArray(assets.open("visual-polish.json").bufferedReader().use { it.readText().trimStart('\uFEFF') })
        val media = (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            MediaItem(id = item.getString("id"), title = item.getString("title"),
                type = if (item.optString("type") == "ANIME") MediaType.ANIME else MediaType.MOVIE,
                posterUrl = item.optString("posterUrl").takeIf { it.isNotBlank() && !item.isNull("posterUrl") },
                overview = item.optString("overview").takeIf { it.isNotBlank() && !item.isNull("overview") },
                year = item.optInt("year").takeIf { it > 0 })
        }
        val anime = media.first { it.type == MediaType.ANIME }
        val series = anime.copy(id = "debug-series", title = "Serie de prueba", type = MediaType.SERIES)
        fun message(text: String) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show() }
        setContent {
            var playback by remember { mutableStateOf(PlaybackPreferences()) }
            var saved by remember { mutableStateOf(false) }
            var filter by remember { mutableStateOf(HomeFilterState()) }
            val scene = intent.getStringExtra("scene") ?: "home"
            val configuration = LocalConfiguration.current
            HavenTheme(spacing = if (tv) HavenSpacing.Tv else HavenSpacing(), typography = if (tv) HavenTvTypography else HavenTypography) {
                Column(Modifier.fillMaxSize().havenBackdrop().safeDrawingPadding()) {
                    when (scene) {
                        "search" -> {
                            var query by remember { mutableStateOf("") }
                            SearchContent(state = if (query.isBlank()) SearchUiState.Idle else SearchUiState.Success(media),
                                query = query, onQueryChange = { query = it }, onClear = { query = "" },
                                onRetry = {}, onOpenMedia = { message("Vista previa") }, discoveryItems = media,
                                recentQueries = listOf("Anime", "Ciencia ficción"), onSubmitQuery = { query = it },
                                modifier = Modifier.weight(1f), requestInitialFocus = tv)
                            if (!tv) HavenBottomBar(HavenRoutes.SEARCH) { message("Navegación") }
                        }
                        "settings" -> {
                            SettingsContent(
                            state = SettingsUiState(
                                isLoading = false,
                                playback = playback,
                                peliapiBaseUrl = "https://haven-tunnel.trycloudflare.com",
                            ),
                            onUpdatePreferences = { playback = it(playback) },
                            onExploreChange = {}, onSubmitPin = {}, onCancelPin = {}, onConfigurePin = {},
                            onSelectQuality = { playback = playback.copy(preferredQuality = it) },
                            onSelectAudioLanguage = { playback = playback.copy(preferredAudioLanguage = it) },
                            onSelectMovieAudioLanguage = { playback = playback.copy(movieAudioLanguage = it) },
                            onSelectSeriesAudioLanguage = { playback = playback.copy(seriesAudioLanguage = it) },
                            onSelectAnimeAudioLanguage = { playback = playback.copy(animeAudioLanguage = it) },
                            onSubtitlesEnabledChange = { playback = playback.copy(subtitlesEnabled = it) },
                            onSelectSubtitleLanguage = { playback = playback.copy(preferredSubtitleLanguage = it) },
                            onSubtitleFontScaleChange = { playback = playback.copy(subtitleFontScale = it) },
                            onSubtitleBackgroundChange = { playback = playback.copy(subtitleBackground = it) },
                            onAutoPlayNextChange = { playback = playback.copy(autoPlayNextEpisode = it) },
                            onPostPlaybackRecommendationsChange = { playback = playback.copy(postPlaybackRecommendations = it) },
                            onStartDestinationChange = { playback = playback.copy(startDestination = it) },
                            onCatalogRegionChange = { playback = playback.copy(catalogRegion = it) },
                            onDefaultPlaybackSpeedChange = { playback = playback.copy(defaultPlaybackSpeed = it) },
                            onSeekIncrementSecondsChange = { playback = playback.copy(seekIncrementSeconds = it) },
                            onRememberPlaybackPositionChange = { playback = playback.copy(rememberPlaybackPosition = it) },
                            onSkipIntroButtonEnabledChange = { playback = playback.copy(skipIntroButtonEnabled = it) },
                            onAutoNextCountdownChange = { playback = playback.copy(autoNextCountdownSeconds = it) },
                            onSetPeliapiUrl = {}, onAddSource = { _, _ -> }, onAddRecommendedSource = {}, onRefreshSource = {},
                            onRemoveSource = {}, onConsumeMessage = {}, modifier = Modifier.weight(1f),
                        )
                            if (!tv) HavenBottomBar(HavenRoutes.SETTINGS) { message("Navegación") }
                        }
                        "preview" -> HavenTrailerPreview(
                            detail = MediaDetail(anime.id, anime.title, posterUrl = anime.posterUrl,
                                overview = anime.overview, year = anime.year, type = anime.type),
                            onWatchNow = { message("Ver ahora") }, watchLabel = "Ver ahora",
                            isFavorite = saved, onToggleFavorite = { saved = !saved },
                            onOpenDetails = { message("Episodios") }, detailsLabel = "Episodios",
                            modifier = Modifier.verticalScroll(rememberScrollState()), requestInitialFocus = tv,
                        )
                        else -> {
                            if (!tv) HavenTopHeaderBar(
                                title = "HAVEN", isHome = true, translucent = false,
                                onOpenDrawer = { message("Menú") }, showSearch = true, onOpenSearch = { message("Buscar") },
                                showSettings = true, onOpenSettings = { message("Ajustes") })
                            val updates = (21..24).map { anime.copy(id = "${anime.id}:s1:e$it") }
                            HomeContent(
                                state = HomeUiState(isLoading = false, heroItems = media,
                                    sections = listOf(CatalogSection("catalog", "Para descubrir", media),
                                        CatalogSection("home:episodes:anime", "Nuevos capítulos de anime", updates),
                                        CatalogSection("home:episodes:series", "Nuevos cap\u00edtulos de series",
                                            (5..7).map { series.copy(id = "${series.id}:s2:e$it") })),
                                    continueWatching = listOf(ContinueWatchingItem(anime.id, anime.title, anime.posterUrl,
                                        WatchProgress(anime.id, "${anime.id}:s1:e1", 720_000, 1_440_000, 1))),
                                    filter = filter, filteredItems = media.filter { filter.type == null || it.type == filter.type }),
                                onOpenMedia = { message("Vista previa") }, onContinueWatching = { message("Continuar") },
                                onSeeMore = { message(it.title) },
                                onPlayEpisode = { _, _, _ -> message("Nuevo capítulo") }, onRefresh = {}, onDismissError = {},
                                onUpdateFilter = { filter = it }, onClearFilters = { filter = HomeFilterState() },
                                showTypeFilterChips = !tv,
                                heroAspectRatio = if (tv) 2.8f else configuration.screenWidthDp / (configuration.screenHeightDp * 0.4f).coerceIn(240f, 340f),
                                posterWidth = if (tv) 152.dp else 124.dp,
                                modifier = Modifier.weight(1f),
                            )
                            if (!tv) HavenBottomBar(HavenRoutes.HOME) { message("Navegación") }
                        }
                    }
                }
            }
        }
    }
}
