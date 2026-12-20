package com.akashiverse.feature.livetv.presentation.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.ui.component.HavenFilterChip

@Composable
internal fun ChannelCollections(selected: ChannelCollection, onSelect: (ChannelCollection) -> Unit) {
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = HavenTheme.spacing.gutter,
        vertical = HavenTheme.spacing.sm), horizontalArrangement = Arrangement.spacedBy(HavenTheme.spacing.sm)) {
        items(ChannelCollection.entries) { collection ->
            HavenFilterChip(collection.label, collection == selected, { onSelect(collection) })
        }
    }
}
