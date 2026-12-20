package com.akashiverse.feature.home.presentation.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import com.akashiverse.feature.home.presentation.common.HomeContent
import com.akashiverse.feature.home.presentation.common.HomeSectionKey
import com.akashiverse.feature.home.presentation.common.HomeViewModel

/**
 * Inicio en Android TV.
 *
 * Comparte el cuerpo con móvil y solo ajusta la pieza de hero a 2.2:1 y los pósters a
 * 168 dp: a tres metros el detalle se lee mejor y el hero deja ver la primera fila. El
 * espaciado (48 dp de gutter) y el foco D-Pad vienen del tema y de `core:ui`.
 */
@Composable
fun HomeScreen(
    onOpenMedia: (String) -> Unit,
    onContinueWatching: (mediaId: String, episodeId: String?, title: String) -> Unit,
    modifier: Modifier = Modifier,
    onSeeMore: (HomeSectionKey) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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

    HomeContent(
        state = state,
        onOpenMedia = onOpenMedia,
        onContinueWatching = { item ->
            onContinueWatching(item.mediaId, item.progress.episodeId, item.title)
        },
        onPlayEpisode = { mediaId, episodeId, title -> onContinueWatching(mediaId, episodeId, title) },
        onRefresh = viewModel::refresh,
        onDismissError = viewModel::dismissError,
        onSeeMore = onSeeMore,
        onResolveHeroPreview = viewModel::resolvePreview,
        modifier = modifier,
        heroAspectRatio = 2.8f,
        posterWidth = 152.dp,
        continueWidth = 240.dp,
    )
}
