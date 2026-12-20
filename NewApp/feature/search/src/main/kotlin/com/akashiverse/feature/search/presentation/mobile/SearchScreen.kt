package com.akashiverse.feature.search.presentation.mobile

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.feature.search.presentation.common.SearchContent
import com.akashiverse.feature.search.presentation.common.SearchViewModel
import java.util.Locale

/**
 * Búsqueda en móvil: el texto vive en la pantalla (sobrevive a rotación) y se empuja
 * al `ViewModel`, que aplica debounce. Al volver de segundo plano se reemite la
 * consulta guardada.
 */
@Composable
fun SearchScreen(
    onOpenMedia: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recentQueries by viewModel.recentQueries.collectAsStateWithLifecycle()
    val discoveryItems by viewModel.discoveryItems.collectAsStateWithLifecycle()
    val predictiveSuggestions by viewModel.predictiveSuggestions.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val activeTypeFilter by viewModel.activeTypeFilter.collectAsStateWithLifecycle()
    val activeOnly4k by viewModel.activeOnly4k.collectAsStateWithLifecycle()

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                query = spoken
                viewModel.onQueryChange(spoken)
                viewModel.recordQuery(spoken)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (query.isNotBlank()) viewModel.onQueryChange(query)
    }

    SearchContent(
        state = state,
        query = query,
        onQueryChange = { text ->
            query = text
            viewModel.onQueryChange(text)
        },
        onClear = {
            query = ""
            viewModel.clearQuery()
        },
        onRetry = viewModel::retry,
        onOpenMedia = onOpenMedia,
        selectedTypeFilter = activeTypeFilter,
        only4k = activeOnly4k,
        onToggle4k = viewModel::toggleOnly4k,
        recentQueries = recentQueries,
        discoveryItems = discoveryItems,
        predictiveSuggestions = predictiveSuggestions,
        favoriteIds = favoriteIds,
        onToggleFavorite = viewModel::toggleFavorite,
        onVoiceSearchClick = {
            runCatching {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Di el título que buscas")
                }
                voiceLauncher.launch(intent)
            }
        },
        onSubmitQuery = viewModel::recordQuery,
        onClearRecentQueries = viewModel::clearRecentQueries,
        onSelectType = viewModel::selectType,
        onSelectYear = viewModel::selectYear,
        onSelectTag = viewModel::selectTag,
        onApplyFilters = viewModel::applyFilters,
        onClearFilters = viewModel::clearFilters,
        onLoadMore = viewModel::loadMore,
        modifier = modifier,
        requestInitialFocus = false,
    )
}
