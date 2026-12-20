package com.akashiverse.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.ui.R

/** One season is a label; multiple seasons expose an accessible, D-pad navigable menu. */
@Composable
fun HavenSeasonSelector(
    seasons: List<Pair<Int, String>>,
    selectedSeason: Int?,
    onSelectSeason: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = seasons.distinctBy { it.first }.sortedBy { it.first }
    val selected = options.firstOrNull { it.first == selectedSeason } ?: options.firstOrNull() ?: return
    var expanded by remember(options) { mutableStateOf(false) }
    val menuState = if (expanded) stringResource(R.string.haven_season_expanded)
        else stringResource(R.string.haven_season_available, options.size)
    if (options.size == 1) {
        Text(selected.second, modifier = modifier, style = MaterialTheme.typography.titleMedium, color = HavenColors.TextPrimary)
        return
    }
    Box(modifier) {
        HavenButton(
            text = stringResource(R.string.haven_season_change, selected.second),
            onClick = { expanded = true },
            variant = HavenButtonVariant.Secondary,
            modifier = Modifier.heightIn(min = 48.dp).semantics {
                stateDescription = menuState
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = HavenColors.SurfaceAlt,
        ) {
            options.forEach { (number, label) ->
                DropdownMenuItem(
                    text = { Text(label, color = if (number == selected.first) HavenColors.AccentBright else HavenColors.TextPrimary) },
                    onClick = { expanded = false; onSelectSeason(number) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}
