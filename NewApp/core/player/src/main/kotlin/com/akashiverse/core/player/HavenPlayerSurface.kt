package com.akashiverse.core.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.media3.ui.SubtitleView
import androidx.media3.ui.CaptionStyleCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import com.akashiverse.core.model.SubtitleBackgroundStyle
import com.akashiverse.core.model.SubtitlePosition

enum class VideoScaleMode(val label: String) {
    FIT("Ajustar"),
    FILL("Llenar"),
}

/**
 * Surface de vídeo de Media3 que respeta la relación de aspecto real (`FIT`)
 * y superpone subtítulos nativos (texto e imagen) cuando están activados.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun HavenPlayerSurface(
    controller: HavenPlayerController,
    modifier: Modifier = Modifier,
    scaleMode: VideoScaleMode = VideoScaleMode.FIT,
    subtitleFontScale: Float = 1.0f,
    subtitleBackground: SubtitleBackgroundStyle = SubtitleBackgroundStyle.SEMI_TRANSPARENT,
    subtitleColor: Int? = null,
    subtitlePosition: SubtitlePosition? = null,
    overrideEmbeddedSubtitleStyles: Boolean = false,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val captionTypeface = LocalFontFamilyResolver.current.resolve(MaterialTheme.typography.bodyLarge.fontFamily).value as? android.graphics.Typeface
    val aspect = state.videoAspectRatio.takeIf { it > 0f } ?: PlayerState.DEFAULT_ASPECT_RATIO
    var currentCues by remember { mutableStateOf<List<Cue>>(emptyList()) }

    LaunchedEffect(state.subtitlesEnabled, state.currentSource) {
        currentCues = if (state.subtitlesEnabled) controller.player.currentCues.cues else emptyList()
    }

    DisposableEffect(controller.player) {
        val listener = object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) {
                currentCues = cueGroup.cues
            }
        }
        controller.player.addListener(listener)
        onDispose {
            controller.player.removeListener(listener)
        }
    }

    BoxWithConstraints(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val surfaceModifier = when (scaleMode) {
            VideoScaleMode.FILL -> Modifier.fillMaxSize()
            VideoScaleMode.FIT -> {
                val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else aspect
                if (containerAspect > aspect) {
                    Modifier.fillMaxHeight().aspectRatio(aspect)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(aspect)
                }
            }
        }
        val videoHeightDp = minOf(maxHeight.value, maxWidth.value / aspect)
        Box(modifier = surfaceModifier) {
            PlayerSurface(player = controller.player, modifier = Modifier.fillMaxSize())
            AndroidView(
                factory = { context -> SubtitleView(context) },
                modifier = Modifier.fillMaxSize(),
                update = { view ->
                    view.setStyle(
                        CaptionStyleCompat(
                            subtitleColor ?: android.graphics.Color.WHITE,
                            android.graphics.Color.argb((subtitleBackground.alpha * 255).toInt(), 0, 0, 0),
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                            android.graphics.Color.BLACK,
                            captionTypeface,
                        ),
                    )
                    // Public playback explicitly opts in; legacy callers keep embedded colors/lines.
                    view.setApplyEmbeddedStyles(!overrideEmbeddedSubtitleStyles)
                    view.setApplyEmbeddedFontSizes(false)
                    val position = if (overrideEmbeddedSubtitleStyles) subtitlePosition ?: SubtitlePosition.BOTTOM else null
                    view.setBottomPaddingFraction(position?.bottomPadding ?: SubtitleView.DEFAULT_BOTTOM_PADDING_FRACTION)
                    view.setFixedTextSize(
                        android.util.TypedValue.COMPLEX_UNIT_SP,
                        maxOf(16f, videoHeightDp * SubtitleView.DEFAULT_TEXT_SIZE_FRACTION) *
                            subtitleFontScale.coerceIn(0.75f, 1.75f),
                    )
                    view.setCues(if (state.subtitlesEnabled) positionSubtitleCues(currentCues, position) else emptyList())
                },
            )
        }
    }
}

/** SubtitleView's bottom padding only affects unpositioned cues; relocate explicit lines too. */
@androidx.annotation.OptIn(UnstableApi::class)
internal fun positionSubtitleCues(cues: List<Cue>, position: SubtitlePosition?): List<Cue> {
    if (position == null) return cues
    return cues.map { cue ->
        cue.buildUpon()
            .setLine(1f - position.bottomPadding, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(if (position == SubtitlePosition.TOP) Cue.ANCHOR_TYPE_START else Cue.ANCHOR_TYPE_END)
            // In vertical writing, `line` measures a horizontal coordinate. User placement is vertical.
            .setVerticalType(Cue.TYPE_UNSET)
            .build()
    }
}
