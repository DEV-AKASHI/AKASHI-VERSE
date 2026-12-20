package com.akashiverse.feature.favorites.presentation.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.model.Favorite
import com.akashiverse.feature.favorites.presentation.common.FavoritesContent
import com.akashiverse.feature.favorites.presentation.common.FavoritesViewModel

/**
 * «Mi lista» en TV. La acción «Quitar» queda al lado de cada fila, no dentro: son dos
 * focos hermanos y el D-Pad se mueve en horizontal sin ambigüedad.
 */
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
