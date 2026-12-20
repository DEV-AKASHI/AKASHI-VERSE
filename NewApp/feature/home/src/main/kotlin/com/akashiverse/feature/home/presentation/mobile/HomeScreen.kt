package com.akashiverse.feature.home.presentation.mobile

import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.feature.home.presentation.common.HomeContent
import com.akashiverse.feature.home.presentation.common.HomeSectionKey
import com.akashiverse.feature.home.presentation.common.HomeViewModel

/**
 * Inicio en móvil: hero 16:9 y filas horizontales con scroll táctil y pull-to-refresh.
 *
 * @param onOpenMedia abre el detalle de la obra.
 * @param onContinueWatching retoma desde el reproductor (media, episodio y título).
 */
@Composable
fun HomeScreen(
    onOpenMedia: (String) -> Unit,
    onContinueWatching: (mediaId: String, episodeId: String?, title: String) -> Unit,
    onSeeMore: (HomeSectionKey) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val heroHeight = (configuration.screenHeightDp * 0.40f).coerceIn(240f, 340f)
    val refreshScope = rememberCoroutineScope()
    LifecycleResumeEffect(viewModel) {
        val refreshJob = refreshScope.launch {
            while (true) {
                viewModel.refreshIfStale()
                delay(5 * 60_000L)
            }
        }
        onPauseOrDispose { refreshJob.cancel() }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    ) {
        HomeContent(
            state = state,
            onOpenMedia = onOpenMedia,
            onContinueWatching = { item ->
                onContinueWatching(item.mediaId, item.progress.episodeId, item.title)
            },
            onPlayEpisode = { mediaId, episodeId, title -> onContinueWatching(mediaId, episodeId, title) },
            onRefresh = viewModel::refresh,
            onDismissError = viewModel::dismissError,
            heroAspectRatio = configuration.screenWidthDp / heroHeight,
            posterWidth = 124.dp,
            continueWidth = 200.dp,
            showTypeFilterChips = true,
            onUpdateFilter = viewModel::updateFilter,
            onClearFilters = viewModel::clearFilters,
            onSeeMore = onSeeMore,
            onRemoveContinueWatching = viewModel::removeContinueWatching,
            onResolveHeroPreview = viewModel::resolvePreview,
        )
    }
}
