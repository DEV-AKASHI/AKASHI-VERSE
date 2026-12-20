package com.akashiverse.feature.player.presentation.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.ui.format.formatHavenDuration
import com.akashiverse.feature.player.R

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerTimeline(
    positionMs: Long,
    durationMs: Long,
    fraction: Float,
    isLive: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
    sliderFocusRequester: FocusRequester? = null,
    onMoveFocusUp: (() -> Unit)? = null,
    onMoveFocusDown: (() -> Unit)? = null,
    onStepSeek: ((Long) -> Unit)? = null,
    seekStepMs: Long = 10_000L,
) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val total = if (durationMs > 0L) formatHavenDuration(durationMs) else stringResource(R.string.player_time_unknown)
    val range = stringResource(R.string.player_time_range, formatHavenDuration(positionMs), total)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isLive) stringResource(R.string.player_live) else range,
                style = MaterialTheme.typography.labelLarge,
                color = HavenColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (!isLive && durationMs > 0L) {
                val remaining = (durationMs - positionMs).coerceAtLeast(0L)
                Text(
                    text = if (remaining < 60_000L) stringResource(R.string.player_time_last_minute)
                    else stringResource(R.string.player_time_remaining, (remaining + 59_999L) / 60_000L),
                    style = MaterialTheme.typography.labelMedium,
                    color = HavenColors.TextSecondary,
                )
            }
        }
        if (!isLive) {
            Slider(
                value = fraction.coerceIn(0f, 1f),
                onValueChange = onScrub,
                onValueChangeFinished = onScrubFinished,
                enabled = durationMs > 0L,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .then(if (sliderFocusRequester != null) Modifier.focusRequester(sliderFocusRequester) else Modifier)
                    .onFocusChanged { focused = it.hasFocus }
                    .onPreviewKeyEvent { event ->
                        // Material3 Slider intercepta Arriba/Abajo como izquierda/derecha; en TV
                        // Arriba/Abajo siempre deben navegar foco verticalmente y ←/→ hacen salto limpio.
                        when (event.key) {
                            Key.DirectionUp -> {
                                if (event.type == KeyEventType.KeyDown) {
                                    if (onMoveFocusUp != null) onMoveFocusUp() else focusManager.moveFocus(FocusDirection.Up)
                                }
                                true
                            }
                            Key.DirectionDown -> {
                                if (event.type == KeyEventType.KeyDown) {
                                    if (onMoveFocusDown != null) onMoveFocusDown() else focusManager.moveFocus(FocusDirection.Down)
                                }
                                true
                            }
                            Key.DirectionLeft -> {
                                if (event.type == KeyEventType.KeyDown && durationMs > 0L) {
                                    if (onStepSeek != null) {
                                        onStepSeek(-seekStepMs)
                                    } else {
                                        val nextFraction = ((positionMs - seekStepMs).coerceAtLeast(0L).toFloat() / durationMs.toFloat())
                                        onScrub(nextFraction.coerceIn(0f, 1f))
                                        onScrubFinished()
                                    }
                                }
                                true
                            }
                            Key.DirectionRight -> {
                                if (event.type == KeyEventType.KeyDown && durationMs > 0L) {
                                    if (onStepSeek != null) {
                                        onStepSeek(seekStepMs)
                                    } else {
                                        val nextFraction = ((positionMs + seekStepMs).coerceAtMost(durationMs).toFloat() / durationMs.toFloat())
                                        onScrub(nextFraction.coerceIn(0f, 1f))
                                        onScrubFinished()
                                    }
                                }
                                true
                            }
                            else -> false
                        }
                    }
                    .then(if (focused) Modifier.border(2.dp, HavenColors.AccentBright, RoundedCornerShape(8.dp)) else Modifier)
                    .semantics { contentDescription = range },
                thumb = {
                    Box(
                        Modifier
                            .size(if (focused) 18.dp else 14.dp)
                            .background(if (durationMs > 0) HavenColors.AccentBright else HavenColors.Border, CircleShape),
                    )
                },
                track = {
                    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                        val y = size.height / 2
                        drawLine(HavenColors.SurfaceHigh, Offset(0f, y), Offset(size.width, y), size.height, StrokeCap.Round)
                        drawLine(HavenColors.AccentPrimary, Offset(0f, y), Offset(size.width * fraction.coerceIn(0f, 1f), y), size.height, StrokeCap.Round)
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = HavenColors.AccentBright,
                    activeTrackColor = HavenColors.AccentPrimary,
                    inactiveTrackColor = HavenColors.SurfaceHigh,
                ),
            )
        }
    }
}
