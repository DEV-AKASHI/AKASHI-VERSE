package com.akashiverse.feature.favorites.presentation.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.model.Favorite
import com.akashiverse.feature.favorites.presentation.common.FavoritesContent
import com.akashiverse.feature.favorites.presentation.common.FavoritesViewModel

/** «Mi lista» en móvil. El `ViewModel` ya compone el estado desde Room. */
@Composable
fun FavoritesScreen(
    onOpen: (Favorite) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    FavoritesContent(
        state = state,
        onOpen = onOpen,
        onRemove = viewModel::remove,
        onAssignCollection = viewModel::assignCollection,
        modifier = modifier,
    )
}
