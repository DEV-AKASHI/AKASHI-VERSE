package com.akashiverse.feature.history.presentation.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.model.WatchProgress
import com.akashiverse.feature.history.presentation.common.HistoryContent
import com.akashiverse.feature.history.presentation.common.HistoryViewModel

/** Historial en TV, con acciones de fila hermanas para el D-Pad. */
@Composable
fun HistoryScreen(
    onPlay: (WatchProgress) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    HistoryContent(
        state = state,
        onPlay = onPlay,
        onRemove = viewModel::remove,
        onClear = viewModel::clear,
        modifier = modifier,
    )
}
