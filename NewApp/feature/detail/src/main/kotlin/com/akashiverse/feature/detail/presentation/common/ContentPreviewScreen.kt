package com.akashiverse.feature.detail.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.feature.detail.R
import com.akashiverse.core.designsystem.R as DesignR

/** Floating navigation destination: the catalog remains composed underneath it. */
@Composable
fun ContentPreviewScreen(
    isTv: Boolean,
    onClose: () -> Unit,
    onPlay: (String, String?, String) -> Unit,
    onDetails: (String) -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail
    val spacing = HavenTheme.spacing
    val listState = rememberLazyListState()

    Box(
        modifier = Modifier
            .widthIn(max = 1040.dp)
            .fillMaxWidth(if (isTv) 0.88f else 0.95f)
            .fillMaxHeight(0.92f)
            .havenGlass(
                shape = HavenGlassTokens.HeroShape,
                tint = HavenColors.SurfaceBase,
                style = HavenGlassStyle.Overlay,
            ),
    ) {
        when {
            state.isLoading -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Loading(stringResource(R.string.preview_loading)),
                modifier = Modifier.fillMaxSize(),
            )
            detail == null -> HavenLoadingErrorEmpty(
                state = HavenPlaceholderState.Error(
                    message = state.error ?: stringResource(R.string.preview_error),
                    retryLabel = stringResource(R.string.preview_retry),
                ),
                onRetry = viewModel::load,
                modifier = Modifier.fillMaxSize().padding(top = 56.dp),
            )
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = detail.id) {
                    HavenTrailerPreview(
                        playbackPreferences = state.playbackPreferences,
                        detail = detail,
                        onWatchNow = {
                            val episode = state.primaryEpisode
                            onPlay(detail.id, episode?.id, playbackTitle(detail, episode))
                        },
                        watchLabel = state.primaryPlayLabel.takeUnless { it == "Reproducir" }
                            ?: stringResource(R.string.preview_watch),
                        autoPlayPreview = true,
                        active = listState.firstVisibleItemIndex == 0,
                        requestInitialFocus = isTv,
                        isFavorite = state.isFavorite,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onOpenDetails = { onDetails(detail.id) },
                        detailsLabel = stringResource(if (detail.seasons.isEmpty()) R.string.preview_details else R.string.preview_episodes),
                    )
                }
            }
        }

        HavenFocusableCard(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(spacing.sm)
                .size(48.dp),
            shape = CircleShape,
            containerColor = HavenColors.SurfaceBase,
            glassStyle = HavenGlassStyle.Chrome,
            focusPadding = 0.dp,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(painter = painterResource(DesignR.drawable.ic_haven_close),
                    contentDescription = stringResource(R.string.preview_close), tint = HavenColors.TextPrimary,
                    modifier = Modifier.size(24.dp))
            }
        }
    }
}
