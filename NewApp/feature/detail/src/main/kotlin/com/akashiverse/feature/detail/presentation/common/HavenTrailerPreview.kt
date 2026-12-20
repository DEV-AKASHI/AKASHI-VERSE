package com.akashiverse.feature.detail.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.model.SubtitleTextColor
import androidx.compose.ui.graphics.toArgb
import com.akashiverse.core.model.withNetworkPolicy
import com.akashiverse.core.network.PlaybackConnectionMonitor
import kotlinx.coroutines.flow.map
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.core.player.HavenPlayerSurface
import com.akashiverse.core.player.VideoScaleMode
import com.akashiverse.core.player.parseDirectPreviewSource
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenImageDefaults
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.feature.detail.R
import kotlinx.coroutines.delay

/** One bounded native preview player, released with its floating destination. */
@Composable
fun HavenTrailerPreview(
    detail: MediaDetail,
    onWatchNow: () -> Unit,
    modifier: Modifier = Modifier,
    watchLabel: String? = null,
    autoPlayPreview: Boolean = false,
    active: Boolean = true,
    requestInitialFocus: Boolean = false,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onOpenDetails: (() -> Unit)? = null,
    detailsLabel: String? = null,
    playbackPreferences: PlaybackPreferences = PlaybackPreferences(preferredQuality = VideoQualityPreference.P720),
    showWatchAction: Boolean = true,
) {
    val spacing = HavenTheme.spacing
    val context = LocalContext.current.applicationContext
    val connection = remember(context) { PlaybackConnectionMonitor(context) }
    val network by remember(connection) { connection.status.map { it.network } }
        .collectAsStateWithLifecycle(initialValue = PlaybackNetwork.OTHER)
    val effectivePreferences = if (detail.id.startsWith("explore:")) PlaybackPreferences(preferredQuality = VideoQualityPreference.P720)
        else playbackPreferences.withTitleOverride(null, detail.type).withNetworkPolicy(network)
    val trailer = remember(detail.trailerUrl) { detail.trailerUrl?.let(::directTrailerSource) }
    val controller = if (trailer != null && active) {
        remember(detail.id, trailer) { HavenPlayerController(context) }
    } else null
    val playerState = controller?.state?.collectAsStateWithLifecycle()?.value
    var muted by remember(detail.id) { mutableStateOf(true) }
    var pausedByUser by remember(detail.id) { mutableStateOf(!autoPlayPreview) }
    var failed by remember(detail.id) { mutableStateOf(false) }
    var overviewExpanded by remember(detail.id) { mutableStateOf(false) }
    var overviewOverflow by remember(detail.id) { mutableStateOf(false) }
    val playFocus = remember { FocusRequester() }

    fun prepareTrailer() {
        if (controller == null || trailer == null) return
        failed = false
        controller.setMuted(muted)
        controller.setSource(
            source = trailer,
            autoPlay = !pausedByUser,
            preferences = effectivePreferences,
        )
    }

    if (controller != null) {
        DisposableEffect(controller) { onDispose { controller.release() } }
        LaunchedEffect(controller, trailer, effectivePreferences) { prepareTrailer() }
        LifecycleResumeEffect(controller) {
            if (!pausedByUser && !failed) controller.play()
            onPauseOrDispose { controller.pause() }
        }
        LaunchedEffect(controller, playerState?.error) {
            if (playerState?.error != null) {
                failed = true
                controller.stop()
            }
        }
        LaunchedEffect(controller, playerState?.isBuffering, playerState?.hasRenderedFirstFrame, failed) {
            if (!failed && (playerState?.isBuffering == true || playerState?.hasRenderedFirstFrame != true)) {
                delay(12_000L)
                failed = true
                controller.stop()
            }
        }
    }
    LaunchedEffect(detail.id, requestInitialFocus) {
        if (requestInitialFocus && showWatchAction) playFocus.requestFocus()
    }

    val compact = LocalConfiguration.current.screenWidthDp < 600
    val hasRealBackdrop = !detail.backdropUrl.isNullOrBlank() && detail.backdropUrl != detail.posterUrl
    val artworkAspect = when {
        compact && !hasRealBackdrop -> 1.12f
        compact -> 1.5f
        else -> HavenImageDefaults.BackdropAspectRatio
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(artworkAspect).background(HavenColors.SurfaceBase)) {
            // Attach a surface before waiting for its first frame, or no frame can arrive.
            if (controller != null && !failed) {
                HavenPlayerSurface(controller, Modifier.fillMaxSize(), VideoScaleMode.FILL,
                    subtitleFontScale = effectivePreferences.subtitleFontScale,
                    subtitleBackground = effectivePreferences.subtitleBackground,
                    subtitleColor = when (effectivePreferences.subtitleTextColor) {
                        SubtitleTextColor.WHITE -> HavenColors.TextPrimary
                        SubtitleTextColor.YELLOW -> HavenColors.SubtitleYellow
                        SubtitleTextColor.CYAN -> HavenColors.AccentBright
                    }.toArgb(), subtitlePosition = effectivePreferences.subtitlePosition,
                    overrideEmbeddedSubtitleStyles = !detail.id.startsWith("explore:"))
            }
            if (controller == null || playerState?.hasRenderedFirstFrame != true || failed) {
                val artUrl = if (hasRealBackdrop) detail.backdropUrl else detail.posterUrl
                if (hasRealBackdrop || compact) {
                    HavenPosterImage(
                        url = artUrl,
                        contentScale = ContentScale.Crop,
                        imageAlignment = if (hasRealBackdrop) Alignment.Center else Alignment.TopCenter,
                        contentDescription = null,
                        aspectRatio = artworkAspect,
                        modifier = Modifier.matchParentSize(),
                        enforceAspectRatio = false,
                    )
                } else {
                    // Pantalla ancha / TV sin backdrop panorámico: fondo atmosférico estático + póster 2:3 enmarcado.
                    HavenPosterImage(
                        url = artUrl,
                        contentScale = ContentScale.Crop,
                        imageAlignment = Alignment.TopCenter,
                        contentDescription = null,
                        aspectRatio = artworkAspect,
                        modifier = Modifier.matchParentSize().alpha(0.28f),
                        enforceAspectRatio = false,
                    )
                    Box(
                        modifier = Modifier.matchParentSize().background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    HavenColors.BgPrimary.copy(alpha = 0.94f),
                                    HavenColors.BgPrimary.copy(alpha = 0.68f),
                                    HavenColors.BgPrimary.copy(alpha = 0.35f),
                                ),
                            ),
                        ),
                    )
                    HavenPosterImage(
                        url = artUrl,
                        contentScale = ContentScale.Crop,
                        imageAlignment = Alignment.TopCenter,
                        contentDescription = null,
                        aspectRatio = HavenImageDefaults.PosterAspectRatio,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = spacing.lg, top = spacing.md, bottom = spacing.md)
                            .fillMaxHeight()
                            .aspectRatio(HavenImageDefaults.PosterAspectRatio)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, HavenColors.GlassHighlight.copy(alpha = 0.32f), RoundedCornerShape(12.dp)),
                        enforceAspectRatio = false,
                    )
                }
            }
            Box(
                modifier = Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to HavenColors.BgPrimary.copy(alpha = 0.36f),
                            0.24f to Color.Transparent,
                            0.60f to HavenColors.BgPrimary.copy(alpha = 0.34f),
                            0.84f to HavenColors.BgPrimary.copy(alpha = 0.84f),
                            1f to HavenColors.BgPrimary.copy(alpha = 0.98f),
                        ),
                    ),
                ),
            )
            if (trailer != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrailerIconAction(
                        icon = if (playerState?.isPlaying == true) DesignR.drawable.ic_haven_pause else DesignR.drawable.ic_haven_play,
                        description = stringResource(when {
                            failed -> R.string.preview_trailer_retry
                            playerState?.isPlaying == true -> R.string.preview_pause
                            else -> R.string.preview_trailer
                        }),
                        onClick = {
                            pausedByUser = playerState?.isPlaying == true
                            when {
                                failed || playerState?.isEnded == true -> prepareTrailer()
                                pausedByUser -> controller?.pause()
                                else -> controller?.play()
                            }
                        },
                    )
                    TrailerIconAction(icon = DesignR.drawable.ic_haven_audio,
                        description = stringResource(if (muted) R.string.preview_unmute else R.string.preview_mute),
                        onClick = { muted = !muted; controller?.setMuted(muted) })
                }
            }
            Text(
                text = detail.title,
                style = MaterialTheme.typography.headlineMedium,
                color = HavenColors.TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(spacing.lg),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (showWatchAction) HavenButton(
                    text = watchLabel ?: stringResource(R.string.preview_watch),
                    onClick = { controller?.stop(); onWatchNow() },
                    modifier = Modifier.focusRequester(playFocus),
                )
                if (onToggleFavorite != null) {
                    HavenButton(
                        text = stringResource(if (isFavorite) R.string.preview_in_list else R.string.preview_add_list),
                        onClick = onToggleFavorite,
                        variant = HavenButtonVariant.Secondary,
                    )
                }
                if (onOpenDetails != null) {
                    HavenButton(
                        text = detailsLabel ?: stringResource(R.string.preview_details),
                        onClick = onOpenDetails,
                        variant = HavenButtonVariant.Ghost,
                    )
                }
            }
            if (failed && trailer != null) {
                Text(
                    text = stringResource(R.string.preview_trailer_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.TextSecondary,
                )
            }
            Text(
                text = listOfNotNull(
                    detail.metaLine(), detail.durationMinutes?.let { "$it min" }, detail.certification,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = HavenColors.TextPrimary,
            )
            detail.overview?.takeIf(String::isNotBlank)?.let {
                Text(text = it, style = MaterialTheme.typography.bodyLarge, color = HavenColors.TextSecondary,
                    maxLines = if (overviewExpanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result -> overviewOverflow = result.hasVisualOverflow })
                if (overviewOverflow || overviewExpanded) HavenButton(if (overviewExpanded) "Leer menos" else "Leer más",
                    { overviewExpanded = !overviewExpanded }, variant = HavenButtonVariant.Ghost)
            }
            if (detail.cast.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.preview_cast, detail.cast.take(8).joinToString(", ")),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.TextSecondary,
                )
            }
            if (detail.genres.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.preview_genres, detail.genres.take(4).joinToString(", ")),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun TrailerIconAction(icon: Int, description: String, onClick: () -> Unit) {
    HavenFocusableCard(onClick = onClick, shape = CircleShape,
        containerColor = HavenColors.BgPrimary.copy(alpha = 0.84f)) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = description,
                tint = HavenColors.TextPrimary, modifier = Modifier.size(22.dp))
        }
    }
}

internal fun directTrailerSource(url: String): StreamSource? = parseDirectPreviewSource(url)
