package com.akashiverse.core.ui.component

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier

/** Compatibility helper: focus is an immediate cyan border, with no transform. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun rememberHavenFocusScale(interactionSource: InteractionSource): State<Float> =
    rememberUpdatedState(1f)

@Suppress("UNUSED_PARAMETER")
internal fun Modifier.havenFocusScale(scale: State<Float>): Modifier = this
