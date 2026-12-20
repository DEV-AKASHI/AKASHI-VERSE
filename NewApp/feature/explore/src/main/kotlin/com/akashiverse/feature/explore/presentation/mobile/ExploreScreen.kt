package com.akashiverse.feature.explore.presentation.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.feature.explore.presentation.common.ExploreContent
import com.akashiverse.feature.explore.presentation.common.ExploreViewModel

@Composable
fun ExploreScreen(
    onOpenMedia: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    val state by viewModel.state.collectAsStateWithLifecycle()

    ExploreContent(
        state = state,
        query = query,
        onQueryChange = {
            query = it
            viewModel.onQueryChange(it)
        },
        onClearQuery = {
            query = ""
            viewModel.onQueryChange("")
        },
        onSelectCategory = viewModel::selectCategory,
        onSelectActor = viewModel::selectActor,
        onSelectProvider = viewModel::selectProvider,
        onSelectSortOrder = viewModel::setSortOrder,
        onSelectRecommendationCategory = viewModel::selectRecommendationCategory,
        onSubmitPin = viewModel::submitPin,
        onLockNow = viewModel::lockNow,
        onLoadMore = viewModel::loadMore,
        onRetry = viewModel::retry,
        onOpenMedia = onOpenMedia,
        modifier = modifier,
        minCellWidth = 148.dp,
    )
}
