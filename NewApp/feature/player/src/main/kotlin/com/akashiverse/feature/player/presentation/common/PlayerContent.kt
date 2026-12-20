package com.akashiverse.feature.player.presentation.common

import androidx.activity.compose.BackHandler
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.akashiverse.feature.player.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.ImageEnhancementMode
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.TitlePlaybackOverride
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.SubtitleBackgroundStyle
import com.akashiverse.core.player.HavenPlayerController
import com.akashiverse.core.player.HavenPlayerSurface
import com.akashiverse.core.player.MediaTrackOption
import com.akashiverse.core.player.PlayerState
import com.akashiverse.core.player.VideoScaleMode
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenChoiceRow
import com.akashiverse.core.ui.component.HavenSubtitlePreview
import com.akashiverse.core.ui.component.havenGlass
import com.akashiverse.core.model.SubtitleTextColor
import com.akashiverse.core.model.SubtitlePosition
import androidx.compose.ui.graphics.toArgb
import com.akashiverse.core.ui.component.HavenSeasonSelector
import com.akashiverse.core.ui.component.HavenButtonVariant
import com.akashiverse.core.ui.component.HavenFocusableCard
import com.akashiverse.core.ui.component.HavenListRow
import com.akashiverse.core.ui.component.HavenLoadingErrorEmpty
import com.akashiverse.core.ui.component.HavenPlaceholderState
import com.akashiverse.core.ui.component.HavenPosterContent
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.format.formatHavenDuration
import com.akashiverse.core.ui.format.havenProgressFraction
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/**
 * Reproductor VOD nativo (Media3) con íconos vectoriales nítidos (sin símbolos Unicode rotos):
 * - Móvil vertical: 16:9 arriba + ficha técnica limpia debajo.
 * - Pantalla completa y TV: edge-to-edge inmersivo + panel lateral completo de ajustes.
 */
@Composable
fun PlayerContent(
    state: PlayerUiState,
    controller: HavenPlayerController,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSelectSource: (Int) -> Unit,
    onSelectVideoQuality: (String) -> Unit,
    onSetMaxVideoQuality: (VideoQualityPreference) -> Unit,
    onSelectAudioTrack: (String) -> Unit,
    onSelectSubtitleTrack: (String) -> Unit,
    onSetSubtitlesEnabled: (Boolean) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetImageEnhancement: (ImageEnhancementMode) -> Unit = {},
    onToggleFavorite: () -> Unit,
    onSelectEpisode: (String) -> Unit = {},
    onAutoPlayNextEpisode: (String) -> Unit,
    onRetry: () -> Unit,
    onSaveTitleConfiguration: () -> Unit = {},
    onClearTitleConfiguration: () -> Unit = {},
    onOpenSimilar: (String) -> Unit = {},
    onReplay: () -> Unit,
    onBrowse: () -> Unit,
    onRetryRecommendations: () -> Unit,
    onToggleRecommendationFavorite: (String) -> Unit,
    onHideRecommendation: (String) -> Unit,
    onUndoHiddenRecommendation: () -> Unit,
    onRestoreRecommendations: () -> Unit,
    autoHideControls: Boolean,
    showTouchLock: Boolean = autoHideControls,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveGlobalConfiguration: () -> Unit = {},
    onSetSleepTimer: (Int?) -> Unit = {},
    onUpdateSubtitleStyle: (TitlePlaybackOverride) -> Unit = {},
) {
    val spacing = HavenTheme.spacing
    val reduceMotion = HavenTheme.reduceMotion
    val context = LocalContext.current
    LaunchedEffect(state.connectionNotice) {
        state.connectionNotice?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
    }
    val copyDiagnostic = {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText("Diagnóstico HAVEN", playbackDiagnostic(state)))
        android.widget.Toast.makeText(context, "Diagnóstico copiado", android.widget.Toast.LENGTH_SHORT).show()
    }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var settingsOpen by remember { mutableStateOf(false) }
    var activeSettingsTab by remember { mutableStateOf(PlayerSettingsTab.AUDIO) }
    var similarOpen by remember { mutableStateOf(false) }
    var controlsLocked by remember(isFullscreen) { mutableStateOf(false) }
    var scaleMode by remember { mutableStateOf(VideoScaleMode.FIT) }
    var scrub by remember { mutableStateOf<Float?>(null) }
    val playFocus = remember { FocusRequester() }
    val timelineFocus = remember { FocusRequester() }
    val topBarFocus = remember { FocusRequester() }
    val videoSurfaceFocus = remember { FocusRequester() }

    var seekBurst by remember(state.selectedSource?.url) { mutableStateOf<SeekBurst?>(null) }
    var seekFeedbackNonce by remember { mutableIntStateOf(0) }
    val duration = state.player.durationMs
    val fraction = scrub ?: havenProgressFraction(seekBurst?.targetMs ?: state.player.positionMs, duration)
    val shownPosition = scrub?.let { (it * duration).toLong() } ?: seekBurst?.targetMs ?: state.player.positionMs

    LaunchedEffect(autoHideControls, controlsVisible, settingsOpen, similarOpen, state.player.isPlaying, interactionNonce, state.controlsTimeoutSeconds) {
        if (!autoHideControls || !controlsVisible || settingsOpen || similarOpen || !state.player.isPlaying) return@LaunchedEffect
        if (state.controlsTimeoutSeconds == 0) return@LaunchedEffect
        delay(state.controlsTimeoutSeconds.coerceIn(3, 10) * 1_000L)
        controlsVisible = false
    }

    BackHandler(enabled = settingsOpen || similarOpen) {
        settingsOpen = false
        similarOpen = false
        controlsVisible = true
    }

    LaunchedEffect(controlsVisible, showTouchLock, settingsOpen, similarOpen) {
        if (settingsOpen || similarOpen) return@LaunchedEffect
        if (showTouchLock) return@LaunchedEffect
        if (controlsVisible) {
            runCatching { playFocus.requestFocus() }
        } else {
            runCatching { videoSurfaceFocus.requestFocus() }
        }
    }

    val rootModifier = if (isFullscreen) {
        modifier
            .fillMaxSize()
            .background(Color.Black)
    } else {
        modifier
            .fillMaxSize()
            .background(HavenColors.BgPrimary)
            .statusBarsPadding()
    }

    var showResumeBanner by remember(state.resumeBannerMs) { mutableStateOf(state.resumeBannerMs >= 5_000L) }
    var sleepTimerMinutes by remember { mutableStateOf<Int?>(null) }
    var autoplayCancelled by remember(state.activeEpisodeId, state.nextEpisodeId) { mutableStateOf(false) }
    var postPlaybackDismissed by remember(state.detail?.id, state.activeEpisodeId) { mutableStateOf(false) }
    LaunchedEffect(state.player.isEnded) { if (!state.player.isEnded) postPlaybackDismissed = false }
    var requestedNextEpisodeId by remember(state.title) { mutableStateOf<String?>(null) }
    var introSkippedByUser by remember(state.title, state.nextEpisodeId) { mutableStateOf(false) }
    var introAutoHidden by remember(state.title, state.nextEpisodeId) { mutableStateOf(false) }

    val inIntroWindow = state.skipIntroButtonEnabled &&
        state.isEpisodic &&
        !introSkippedByUser &&
        state.player.positionMs in 5_000L..90_000L

    LaunchedEffect(inIntroWindow) {
        if (inIntroWindow && !introAutoHidden) {
            delay(7_000L)
            introAutoHidden = true
        } else if (!inIntroWindow && state.player.positionMs < 5_000L) {
            introAutoHidden = false
        }
    }

    val showSkipIntroPill = inIntroWindow && (!introAutoHidden || controlsVisible)

    LaunchedEffect(showResumeBanner) {
        if (showResumeBanner) {
            delay(5000L)
            showResumeBanner = false
        }
    }

    LaunchedEffect(seekFeedbackNonce, state.selectedSource?.url) {
        if (seekBurst != null) {
            delay(SEEK_BURST_WINDOW_MS)
            seekBurst = null
        }
    }

    LaunchedEffect(sleepTimerMinutes, state.player.isPlaying) {
        val mins = sleepTimerMinutes
        if (mins != null && state.player.isPlaying) {
            delay(mins * 60_000L)
            if (state.player.isPlaying) onTogglePlayPause()
            sleepTimerMinutes = null
        }
    }

    val nextEpisodeId = state.nextEpisodeId
    val countdownThresholdSec = state.autoNextCountdownSeconds.coerceIn(3, 30)
    val showNextEpisodeNotice = state.nextEpisodeNoticeVisible(autoplayCancelled)
    val isCountingDownNext = state.nextEpisodeCountdownRunning(autoplayCancelled)
    var nextCountdown by remember(showNextEpisodeNotice, state.activeEpisodeId, nextEpisodeId, countdownThresholdSec) {
        mutableStateOf(countdownThresholdSec)
    }
    val requestAutomaticNext by rememberUpdatedState(onAutoPlayNextEpisode)
    LaunchedEffect(isCountingDownNext, state.activeEpisodeId, nextEpisodeId) {
        val episodeId = nextEpisodeId ?: return@LaunchedEffect
        if (isCountingDownNext) {
            while (nextCountdown > 0 && !autoplayCancelled) {
                delay(1000L)
                nextCountdown -= 1
            }
            if (!autoplayCancelled && nextCountdown <= 0 &&
                requestedNextEpisodeId != episodeId
            ) {
                requestedNextEpisodeId = episodeId
                requestAutomaticNext(episodeId)
            }
        }
    }

    val videoBoxModifier = if (isFullscreen) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
    }

    val currentSeekStepSec by rememberUpdatedState(state.seekIncrementSeconds.coerceIn(5, 30))

    val canSeekByTouch by rememberUpdatedState(state.doubleTapSeekEnabled && !state.player.isLive && !state.isLoading && state.selectedSource != null)
    val relativeSeek by rememberUpdatedState<(Long, Long) -> Unit> { deltaMs, nowMs ->
        if (!state.player.isLive && !state.isLoading && state.selectedSource != null) {
            val next = accumulateSeek(seekBurst, state.player.positionMs, duration, deltaMs, nowMs)
            seekBurst = next
            seekFeedbackNonce++
            interactionNonce++
            onSeekTo(next.targetMs)
        }
    }
    val scrubTimeline: (Float) -> Unit = { value ->
        if (duration > 0L) {
            seekBurst = null
            scrub = value
            interactionNonce++
        }
    }
    val finishScrubbing: () -> Unit = {
        val target = scrub
        scrub = null
        seekBurst = null
        if (target != null && duration > 0L) onSeekTo((target * duration).toLong())
    }

    if (!postPlaybackDismissed && state.shouldShowPostPlayback(autoplayCancelled)) {
        BackHandler { postPlaybackDismissed = true; controlsVisible = true }
        PostPlaybackPanel(
            title = state.detail?.title ?: state.title.orEmpty(),
            items = state.similarItems,
            loading = state.recommendationsLoading,
            failed = state.recommendationsFailed,
            favoriteIds = state.recommendationFavoriteIds,
            hiddenCount = state.hiddenRecommendationCount,
            canUndo = state.canUndoHiddenRecommendation,
            onOpenMedia = onOpenSimilar,
            onToggleFavorite = onToggleRecommendationFavorite,
            onHide = onHideRecommendation,
            onUndo = onUndoHiddenRecommendation,
            onRestore = onRestoreRecommendations,
            onRetry = onRetryRecommendations,
            onReplay = onReplay,
            onBrowse = onBrowse,
            onClose = { postPlaybackDismissed = true; controlsVisible = true },
            nextEpisodeLabel = state.nextEpisodeLabel,
            onNextEpisode = nextEpisodeId?.let { id -> { requestedNextEpisodeId = id; onSelectEpisode(id) } },
            modifier = rootModifier,
        )
        return
    }

    Column(
        modifier = rootModifier.onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown) {
                val isWakeKey = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.DirectionLeft ||
                    event.key == Key.DirectionRight ||
                    event.key == Key.DirectionUp ||
                    event.key == Key.DirectionDown ||
                    event.key == Key.MediaPlayPause ||
                    event.key == Key.MediaPlay ||
                    event.key == Key.MediaPause
                if (isWakeKey) {
                    interactionNonce++
                    if (!controlsVisible && !controlsLocked && !settingsOpen && !similarOpen) {
                        val stepMs = currentSeekStepSec * 1000L
                        when (event.key) {
                            Key.DirectionLeft -> {
                                relativeSeek(-stepMs, android.os.SystemClock.uptimeMillis())
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionRight -> {
                                relativeSeek(stepMs, android.os.SystemClock.uptimeMillis())
                                return@onPreviewKeyEvent true
                            }
                            Key.DirectionCenter, Key.Enter, Key.MediaPlayPause -> {
                                onTogglePlayPause()
                                controlsVisible = true
                                return@onPreviewKeyEvent true
                            }
                            else -> {
                                controlsVisible = true
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                }
            }
            false
        },
    ) {
        Box(
            modifier = videoBoxModifier
                .background(Color.Black)
                .focusRequester(videoSurfaceFocus)
                .focusable(enabled = !controlsVisible)
                .pointerInput(settingsOpen, controlsLocked, state.selectedSource?.url) {
                    coroutineScope {
                        val gestureScope = this
                        var singleTapJob: Job? = null
                        var lastTapAt = 0L
                        var lastSide = 0
                        val doubleTapWindow = viewConfiguration.doubleTapTimeoutMillis
                        awaitEachGesture {
                            awaitFirstDown()
                            val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                            up.consume()
                            val now = up.uptimeMillis
                            val side = if (up.position.x < size.width / 2f) -1 else 1
                            val inBurst = seekBurst?.isActive(now) == true
                            val isDoubleTap = lastTapAt > 0L && side == lastSide &&
                                now - lastTapAt in viewConfiguration.doubleTapMinTimeMillis..doubleTapWindow
                            if (canSeekByTouch && !controlsLocked && !settingsOpen && (inBurst || isDoubleTap)) {
                                singleTapJob?.cancel()
                                lastTapAt = 0L
                                relativeSeek(side * currentSeekStepSec * 1000L, now)
                            } else {
                                singleTapJob?.cancel()
                                lastTapAt = now
                                lastSide = side
                                singleTapJob = gestureScope.launch {
                                    delay(doubleTapWindow)
                                    if (settingsOpen) settingsOpen = false else controlsVisible = !controlsVisible
                                    interactionNonce++
                                    lastTapAt = 0L
                                }
                            }
                        }
                    }
                },
        ) {
            HavenPlayerSurface(
                controller = controller,
                scaleMode = scaleMode,
                subtitleFontScale = state.subtitleFontScale,
                subtitleBackground = state.subtitleBackground,
                subtitleColor = if (state.enhancedSettings) playerCaptionColor(state.subtitleTextColor).toArgb() else android.graphics.Color.WHITE,
                subtitlePosition = state.subtitlePosition,
                overrideEmbeddedSubtitleStyles = state.enhancedSettings,
                modifier = Modifier.fillMaxSize(),
            )


            if (showResumeBanner && state.resumeBannerMs >= 5_000L) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                        .background(Color.Black.copy(alpha = 0.80f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Reanudando en ${formatHavenDuration(state.resumeBannerMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = HavenColors.TextPrimary,
                    )
                    var restartFocused by remember { mutableStateOf(false) }
                    Text(
                        text = "Desde el inicio",
                        style = MaterialTheme.typography.labelMedium,
                        color = HavenColors.AccentBright,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .then(
                                if (restartFocused) {
                                    Modifier.border(2.dp, HavenColors.AccentBright, RoundedCornerShape(6.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .onFocusChanged { restartFocused = it.isFocused }
                            .clickable {
                                seekBurst = null
                                onSeekTo(0L)
                                showResumeBanner = false
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isFullscreen && !controlsVisible && showSkipIntroPill && !showNextEpisodeNotice && !settingsOpen,
                enter = fadeIn(animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240)),
                exit = fadeOut(animationSpec = tween(durationMillis = if (reduceMotion) 0 else 320)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = if (controlsVisible) 154.dp else 22.dp),
            ) {
                var skipIntroFocused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.94f), RoundedCornerShape(8.dp))
                        .border(
                            width = if (skipIntroFocused) 2.5.dp else 1.dp,
                            color = if (skipIntroFocused) HavenColors.AccentBright else HavenColors.AccentPrimary,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .onFocusChanged { skipIntroFocused = it.isFocused }
                        .clickable {
                            introSkippedByUser = true
                            val target = (state.player.positionMs + 85_000L)
                                .coerceAtMost(state.player.durationMs.coerceAtLeast(state.player.positionMs + 85_000L))
                            seekBurst = null
                            onSeekTo(target)
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Saltar intro",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.Black,
                    )
                    Icon(
                        painter = painterResource(DesignR.drawable.ic_haven_forward_10),
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isFullscreen && !controlsVisible && showNextEpisodeNotice && !settingsOpen,
                enter = fadeIn(animationSpec = tween(durationMillis = if (reduceMotion) 0 else 250)),
                exit = fadeOut(animationSpec = tween(durationMillis = if (reduceMotion) 0 else 250)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (controlsVisible) 154.dp else 18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 240.dp, max = 340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(HavenColors.SurfaceBase.copy(alpha = 0.95f), RoundedCornerShape(12.dp))
                        .border(1.dp, HavenColors.AccentBright.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isCountingDownNext) {
                            "Iniciando siguiente episodio en ${nextCountdown}s…"
                        } else {
                            "A continuación"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = HavenColors.AccentBright,
                    )
                    Text(
                        text = state.nextEpisodeLabel ?: "Siguiente episodio",
                        style = MaterialTheme.typography.titleSmall,
                        color = HavenColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HavenButton(
                            text = if (isCountingDownNext) "▶ Siguiente (${nextCountdown}s)" else "▶ Siguiente episodio",
                            onClick = {
                                nextEpisodeId?.let { id ->
                                    requestedNextEpisodeId = id
                                    onSelectEpisode(id)
                                }
                            },
                            variant = HavenButtonVariant.Primary,
                        )
                        HavenButton(
                            text = "Ver créditos",
                            onClick = { autoplayCancelled = true },
                            variant = HavenButtonVariant.Ghost,
                        )
                    }
                }
            }

            if (controlsVisible && !settingsOpen && controlsLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(HavenColors.SurfaceBase.copy(alpha = 0.88f))
                        .border(1.dp, HavenColors.AccentPrimary, RoundedCornerShape(100.dp))
                        .clickable { controlsLocked = false }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Pantalla bloqueada · Tocar para desbloquear",
                        style = MaterialTheme.typography.labelMedium,
                        color = HavenColors.TextPrimary,
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible && !settingsOpen && !similarOpen && !controlsLocked,
                enter = fadeIn(animationSpec = tween(durationMillis = if (reduceMotion) 0 else FADE_MS)),
                exit = fadeOut(animationSpec = tween(durationMillis = if (reduceMotion) 0 else FADE_MS)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top scrim bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .focusProperties {
                                if (isFullscreen && !state.player.isLive && duration > 0L) {
                                    down = timelineFocus
                                }
                            }
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                                ),
                            )
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        CompactIconButton(
                            iconRes = DesignR.drawable.ic_haven_back,
                            contentDescription = "Volver",
                            modifier = Modifier.focusRequester(topBarFocus),
                            onClick = {
                                if (isFullscreen && autoHideControls) {
                                    onToggleFullscreen()
                                } else {
                                    onBack()
                                }
                            },
                        )
                        Text(
                            text = state.title ?: "Reproduciendo",
                            style = MaterialTheme.typography.labelLarge,
                            color = HavenColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        val currentLangBadge = state.player.audioTracks.firstOrNull { it.selected }?.label ?: "Audio"
                        PlayerQuickPill(
                            text = currentLangBadge,
                            highlighted = false,
                            onClick = { activeSettingsTab = PlayerSettingsTab.AUDIO; settingsOpen = true },
                        )
                        var ccFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(
                                    if (state.player.subtitlesEnabled) HavenColors.AccentPrimary else HavenColors.SurfaceHigh.copy(alpha = 0.88f),
                                )
                                .border(
                                    width = if (ccFocused) 2.dp else 1.dp,
                                    color = if (ccFocused) HavenColors.AccentBright else HavenColors.Border,
                                    shape = RoundedCornerShape(100.dp),
                                )
                                .onFocusChanged { ccFocused = it.isFocused }
                                .clickable {
                                    if (state.player.subtitleTracks.any { it.id != "off" }) {
                                        onSetSubtitlesEnabled(!state.player.subtitlesEnabled)
                                    } else {
                                        activeSettingsTab = PlayerSettingsTab.AUDIO
                                        settingsOpen = true
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = if (state.player.subtitlesEnabled) "CC ON" else "CC",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (state.player.subtitlesEnabled) HavenColors.BgPrimary else HavenColors.TextPrimary,
                            )
                        }
                        if (state.player.hasFourKAvailable) {
                            DetectionChip("4K")
                        }
                        if (showTouchLock && isFullscreen) {
                            var lockFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(HavenColors.SurfaceHigh.copy(alpha = 0.82f))
                                    .then(
                                        if (lockFocused) {
                                            Modifier.border(2.dp, HavenColors.AccentBright, RoundedCornerShape(100.dp))
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .onFocusChanged { lockFocused = it.isFocused }
                                    .clickable { controlsLocked = true }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "Bloquear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HavenColors.TextPrimary,
                                )
                            }
                        }
                        CompactIconButton(
                            iconRes = DesignR.drawable.ic_nav_settings,
                            contentDescription = "Ajustes de reproducción",
                            onClick = { settingsOpen = true },
                        )
                    }

                    // Center transport controls (solo en modo vertical compacto; en fullscreen van en la barra cinemática inferior)
                    val hasBlockingOverlay = state.isLoading ||
                        state.error != null ||
                        state.player.error != null ||
                        state.player.isReconfiguring ||
                        state.player.isBuffering
                    if (!hasBlockingOverlay && !isFullscreen) {
                        val stepMs = currentSeekStepSec * 1000L
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.lg),
                        ) {
                            CompactIconButton(
                                iconRes = DesignR.drawable.ic_haven_replay_10,
                                contentDescription = "Retroceder $currentSeekStepSec segundos",
                                onClick = {
                                    relativeSeek(-stepMs, android.os.SystemClock.uptimeMillis())
                                },
                            )
                            CenterPlayButton(
                                isPlaying = state.player.isPlaying,
                                onClick = onTogglePlayPause,
                                modifier = Modifier.focusRequester(playFocus),
                            )
                            CompactIconButton(
                                iconRes = DesignR.drawable.ic_haven_forward_10,
                                contentDescription = "Adelantar $currentSeekStepSec segundos",
                                onClick = {
                                    relativeSeek(stepMs, android.os.SystemClock.uptimeMillis())
                                },
                            )
                        }
                    }

                    // Bottom OSD: cinemático completo en Fullscreen/TV; compacto en móvil vertical
                    if (isFullscreen) {
                        val stepMs = currentSeekStepSec * 1000L
                        val activeLang = state.player.audioTracks.firstOrNull { it.selected }?.label
                            ?: state.selectedSource?.language?.takeIf { it.isNotBlank() }
                            ?: "Sin identificar"
                        val activeQualityLabel = if (state.player.videoHeightPx > 0) "${state.player.videoHeightPx}p" else "Detectando calidad"
                        val speedOptions = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
                        val nextSpeed = speedOptions.let { opts ->
                            val idx = opts.indexOfFirst { kotlin.math.abs(it - state.player.playbackSpeed) < 0.05f }
                            opts[(idx + 1) % opts.size]
                        }
                        val nextScale = VideoScaleMode.entries.let { modes ->
                            modes[(modes.indexOf(scaleMode) + 1) % modes.size]
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.72f),
                                            Color.Black.copy(alpha = 0.94f),
                                        ),
                                    ),
                                )
                                .padding(horizontal = spacing.lg, vertical = spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            // Bloque cinemático: título + metadatos + sinopsis (izq) y badges activos (der)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = state.detail?.title ?: state.title ?: "Reproduciendo",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = HavenColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val metaParts = buildList {
                                        state.detail?.year?.let { add(it.toString()) }
                                        state.detail?.genres?.take(2)?.takeIf { it.isNotEmpty() }
                                            ?.let { add(it.joinToString(", ")) }
                                        if (duration > 60_000L) add("${duration / 60_000L} min")
                                    }
                                    if (metaParts.isNotEmpty()) {
                                        Text(
                                            text = metaParts.joinToString(" · "),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = HavenColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    state.detail?.overview?.takeIf { it.isNotBlank() && spacing.gutter >= 40.dp }?.let { synopsis ->
                                        Text(
                                            text = synopsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HavenColors.TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    PlayerQuickPill(
                                        text = activeLang,
                                        highlighted = false,
                                        onClick = {
                                            activeSettingsTab = PlayerSettingsTab.AUDIO
                                            settingsOpen = true
                                        },
                                    )
                                    PlayerQuickPill(
                                        text = activeQualityLabel,
                                        highlighted = false,
                                        onClick = {
                                            activeSettingsTab = PlayerSettingsTab.QUALITY
                                            settingsOpen = true
                                        },
                                    )
                                }
                            }

                            if (showSkipIntroPill && !showNextEpisodeNotice) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    HavenButton(
                                        text = "Saltar intro",
                                        onClick = {
                                            introSkippedByUser = true
                                            onSeekTo((state.player.positionMs + 85_000L).coerceAtMost(state.player.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE))
                                        },
                                    )
                                }
                            }
                            if (showNextEpisodeNotice && nextEpisodeId != null) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    HavenButton(
                                        text = if (isCountingDownNext) "Siguiente (${nextCountdown}s)" else "Siguiente episodio",
                                        onClick = { requestedNextEpisodeId = nextEpisodeId; onSelectEpisode(nextEpisodeId) },
                                    )
                                    HavenButton(text = "Cancelar", onClick = { autoplayCancelled = true }, variant = HavenButtonVariant.Ghost)
                                }
                            }

                            PlayerTimeline(
                                positionMs = shownPosition,
                                durationMs = duration,
                                fraction = fraction,
                                isLive = state.player.isLive,
                                onScrub = scrubTimeline,
                                onScrubFinished = finishScrubbing,
                                sliderFocusRequester = timelineFocus,
                                onMoveFocusUp = { runCatching { topBarFocus.requestFocus() } },
                                onMoveFocusDown = { runCatching { playFocus.requestFocus() } },
                                onStepSeek = { delta ->
                                    relativeSeek(delta, android.os.SystemClock.uptimeMillis())
                                },
                                seekStepMs = stepMs,
                            )

                            // Barra inferior agrupada: [Mi lista | Pantalla | Velocidad] — [-10 | Play | +10] — [Similares | Ajustes]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusProperties {
                                        if (!state.player.isLive && duration > 0L) {
                                            up = timelineFocus
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .havenGlass(
                                            shape = HavenGlassTokens.ChromeShape,
                                            tint = HavenColors.SurfaceBase,
                                            style = HavenGlassStyle.Chrome,
                                        )
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PlayerGroupedActionItem(
                                        iconRes = DesignR.drawable.ic_nav_bookmark,
                                        label = if (state.isFavorite) "En lista" else "Mi lista",
                                        sublabel = null,
                                        highlighted = state.isFavorite,
                                        onClick = onToggleFavorite,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(24.dp)
                                            .background(HavenColors.GlassHighlight.copy(alpha = 0.18f)),
                                    )
                                    PlayerGroupedActionItem(
                                        iconRes = DesignR.drawable.ic_haven_aspect,
                                        label = "Pantalla",
                                        sublabel = scaleMode.label,
                                        highlighted = false,
                                        onClick = { scaleMode = nextScale },
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(24.dp)
                                            .background(HavenColors.GlassHighlight.copy(alpha = 0.18f)),
                                    )
                                    PlayerGroupedActionItem(
                                        iconRes = DesignR.drawable.ic_haven_speed,
                                        label = "Velocidad",
                                        sublabel = "×${state.player.playbackSpeed}",
                                        highlighted = kotlin.math.abs(state.player.playbackSpeed - 1.0f) > 0.05f,
                                        onClick = { onSetPlaybackSpeed(nextSpeed) },
                                    )
                                }

                                if (!hasBlockingOverlay) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                    ) {
                                        CompactIconButton(
                                            iconRes = DesignR.drawable.ic_haven_replay_10,
                                            contentDescription = "Retroceder $currentSeekStepSec segundos",
                                            onClick = {
                                                relativeSeek(-stepMs, android.os.SystemClock.uptimeMillis())
                                            },
                                        )
                                        CenterPlayButton(
                                            isPlaying = state.player.isPlaying,
                                            onClick = onTogglePlayPause,
                                            modifier = Modifier.focusRequester(playFocus),
                                        )
                                        CompactIconButton(
                                            iconRes = DesignR.drawable.ic_haven_forward_10,
                                            contentDescription = "Adelantar $currentSeekStepSec segundos",
                                            onClick = {
                                                relativeSeek(stepMs, android.os.SystemClock.uptimeMillis())
                                            },
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    if (state.similarItems.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .havenGlass(
                                                    shape = HavenGlassTokens.PillShape,
                                                    tint = HavenColors.SurfaceBase,
                                                    style = HavenGlassStyle.Chrome,
                                                )
                                                .clickable { similarOpen = true }
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(DesignR.drawable.ic_haven_similar),
                                                contentDescription = null,
                                                tint = HavenColors.TextPrimary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "Similares",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = HavenColors.TextPrimary,
                                            )
                                        }
                                    }
                                    if (showTouchLock) {
                                        CompactIconButton(
                                            iconRes = DesignR.drawable.ic_haven_fullscreen_exit,
                                            contentDescription = "Salir de pantalla completa",
                                            onClick = onToggleFullscreen,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f)),
                                    ),
                                )
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            PlayerTimeline(
                                positionMs = shownPosition,
                                durationMs = duration,
                                fraction = fraction,
                                isLive = state.player.isLive,
                                onScrub = scrubTimeline,
                                onScrubFinished = finishScrubbing,
                                onStepSeek = { delta ->
                                    relativeSeek(delta, android.os.SystemClock.uptimeMillis())
                                },
                                seekStepMs = currentSeekStepSec * 1000L,
                                modifier = Modifier.weight(1f),
                            )
                            if (showTouchLock) {
                                CompactIconButton(
                                    iconRes = DesignR.drawable.ic_haven_fullscreen,
                                    contentDescription = "Pantalla completa",
                                    onClick = onToggleFullscreen,
                                )
                            }
                        }
                    }
                }
            }

            val playerError = state.player.error
            val activeErrorMessage = state.error ?: playerError
            val loadingOverlay = state.preparationMessage?.let { HavenPlaceholderState.Loading(it) }

            if (loadingOverlay != null) {
                Column(Modifier.fillMaxSize().background(HavenColors.BgPrimary.copy(alpha = 0.86f))
                    .padding(spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
                    HavenLoadingErrorEmpty(state = loadingOverlay,
                        modifier = Modifier.weight(1f).fillMaxWidth())
                    HavenButton(text = "Cancelar y volver", onClick = onBack,
                        variant = HavenButtonVariant.Secondary)
                }
            } else if (activeErrorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(HavenColors.BgPrimary.copy(alpha = 0.88f))
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .verticalScroll(rememberScrollState())
                            .havenGlass(
                                shape = HavenGlassTokens.PanelShape,
                                tint = HavenColors.SurfaceBase,
                                style = HavenGlassStyle.Overlay,
                            )
                            .padding(horizontal = spacing.lg, vertical = spacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text(
                            text = activeErrorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HavenColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            HavenButton(
                                text = "Reintentar",
                                onClick = onRetry,
                                variant = HavenButtonVariant.Primary,
                            )
                            HavenButton(
                                text = "Copiar diagnóstico",
                                onClick = copyDiagnostic,
                                variant = HavenButtonVariant.Secondary,
                            )
                        }
                    }
                }
            }
            state.player.playbackChangeMessage?.takeIf { !state.player.isSwitchingPlayback && !settingsOpen }?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HavenColors.TextPrimary,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp, start = spacing.md, end = spacing.md)
                        .widthIn(max = 520.dp)
                        .havenGlass(
                            shape = HavenGlassTokens.PillShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Overlay,
                            selected = true,
                        )
                        .padding(horizontal = spacing.lg, vertical = spacing.sm)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            seekBurst?.takeUnless { settingsOpen || similarOpen }?.let { burst ->
                Column(
                    modifier = Modifier
                        .align(if (burst.direction < 0) Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = spacing.lg)
                        .havenGlass(
                            shape = HavenGlassTokens.PanelShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Overlay,
                        )
                        .padding(horizontal = spacing.lg, vertical = spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val signedSeconds = (if (burst.totalDeltaMs < 0L) "-" else "+") +
                        (kotlin.math.abs(burst.totalDeltaMs) / 1000L)
                    Text(
                        text = stringResource(R.string.player_seek_seconds, signedSeconds),
                        style = MaterialTheme.typography.titleLarge,
                        color = HavenColors.TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.player_seek_destination, formatHavenDuration(burst.targetMs)),
                        style = MaterialTheme.typography.labelMedium,
                        color = HavenColors.TextPrimary,
                    )
                }
            }


            if (settingsOpen) {
                PlayerSettingsOverlay(
                    settingsState = state,
                    onUpdateSubtitleStyle = onUpdateSubtitleStyle,
                    playbackState = state.player,
                    subtitleFontScale = state.subtitleFontScale,
                    subtitleBackground = state.subtitleBackground,
                    onSetSleepTimer = onSetSleepTimer,
                    onCopyDiagnostic = copyDiagnostic,
                    onSaveGlobalConfiguration = onSaveGlobalConfiguration,
                    activeTab = activeSettingsTab,
                    onSelectTab = { activeSettingsTab = it },
                    detail = state.detail,
                    sources = state.sources,
                    selectedIndex = state.selectedIndex,
                    maxQuality = state.player.maxQuality,
                    videoQualities = state.player.videoQualities,
                    audioTracks = state.player.audioTracks,
                    audioLanguageCount = state.player.audioLanguageCount,
                    maxVideoHeightPx = state.player.maxVideoHeightPx,
                    videoHeightPx = state.player.videoHeightPx,
                    tracksDetected = state.player.tracksDetected,
                    subtitlesEnabled = state.player.subtitlesEnabled,
                    subtitleTracks = state.player.subtitleTracks,
                    playbackSpeed = state.player.playbackSpeed,
                    scaleMode = scaleMode,
                    isReconfiguring = state.player.isReconfiguring || state.player.isSwitchingPlayback,
                    playbackChangeMessage = state.player.playbackChangeMessage,
                    titleOverride = state.titleOverride,
                    canSaveConfiguration = state.canSaveConfiguration,
                    configurationSaved = state.configurationSaved,
                    configurationScope = state.configurationScope,
                    saveConfigurationLabel = state.saveConfigurationLabel,
                    onSelectSource = { index ->
                        onSelectSource(index)
                        settingsOpen = false
                    },
                    onSelectVideoQuality = onSelectVideoQuality,
                    onSetMaxVideoQuality = onSetMaxVideoQuality,
                    onSelectAudioTrack = onSelectAudioTrack,
                    onSelectSubtitleTrack = onSelectSubtitleTrack,
                    onSetSubtitlesEnabled = onSetSubtitlesEnabled,
                    onSetPlaybackSpeed = onSetPlaybackSpeed,
                    onSelectImageEnhancement = onSetImageEnhancement,
                    onSelectScaleMode = { scaleMode = it },
                    onSaveTitleConfiguration = onSaveTitleConfiguration,
                    onClearTitleConfiguration = onClearTitleConfiguration,
                    onClose = { settingsOpen = false },
                )
            }

            if (similarOpen && state.similarItems.isNotEmpty()) {
                SimilarTitlesOverlay(
                    items = state.similarItems,
                    onSelectItem = { id ->
                        similarOpen = false
                        onOpenSimilar(id)
                    },
                    onClose = { similarOpen = false },
                )
            }
        }

        if (!isFullscreen) {
            if (showSkipIntroPill && !showNextEpisodeNotice) {
                HavenButton(
                    text = "Saltar intro",
                    onClick = {
                        introSkippedByUser = true
                        onSeekTo((state.player.positionMs + 85_000L).coerceAtMost(state.player.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE))
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.xs),
                )
            }
            if (showNextEpisodeNotice && nextEpisodeId != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    HavenButton(
                        text = if (isCountingDownNext) "Siguiente (${nextCountdown}s)" else "Siguiente episodio",
                        onClick = { requestedNextEpisodeId = nextEpisodeId; onSelectEpisode(nextEpisodeId) },
                        modifier = Modifier.weight(1f),
                    )
                    HavenButton("Ver créditos", { autoplayCancelled = true }, variant = HavenButtonVariant.Ghost)
                }
            }
            PortraitDetailPane(
                title = state.title,
                detail = state.detail,
                activeEpisodeId = state.activeEpisodeId,
                isFavorite = state.isFavorite,
                onToggleFavorite = onToggleFavorite,
                onSelectEpisode = onSelectEpisode,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CenterPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(56.dp)
            .havenGlass(
                shape = CircleShape,
                tint = HavenColors.AccentPrimary,
                focused = focused,
                style = HavenGlassStyle.Chrome,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(
                if (isPlaying) DesignR.drawable.ic_haven_pause else DesignR.drawable.ic_haven_play,
            ),
            contentDescription = if (isPlaying) "Pausar" else "Reproducir",
            tint = HavenColors.BgPrimary,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun CompactIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(44.dp)
            .havenGlass(
                shape = CircleShape,
                tint = HavenColors.SurfaceBase,
                focused = focused,
                style = HavenGlassStyle.Chrome,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = HavenColors.TextPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Aviso compacto de capacidades detectadas en el stream (varios idiomas, 4K). */
@Composable
private fun DetectionChip(text: String) {
    val shape = RoundedCornerShape(4.dp)
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = HavenColors.AccentBright,
        maxLines = 1,
        modifier = Modifier
            .background(HavenColors.AccentPrimary.copy(alpha = 0.16f), shape)
            .border(1.dp, HavenColors.AccentPrimary.copy(alpha = 0.55f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun PortraitDetailPane(
    title: String?,
    activeEpisodeId: String?,
    detail: MediaDetail?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSelectEpisode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HavenTheme.spacing
    val seasons = detail?.seasons.orEmpty()
    val activeSeason = seasons.firstOrNull { season -> season.episodes.any { it.id == activeEpisodeId } }?.number
    var selectedSeason by remember(detail?.id, activeSeason) {
        mutableStateOf(activeSeason ?: seasons.firstOrNull()?.number)
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = spacing.gutter, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.Top,
            ) {
                if (detail != null) {
                    HavenPosterImage(
                        url = detail.posterUrl ?: detail.backdropUrl,
                        contentDescription = detail.title,
                        modifier = Modifier.width(88.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = detail?.title ?: title ?: "Reproduciendo",
                            style = MaterialTheme.typography.titleMedium,
                            color = HavenColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        detail?.rating?.let { score ->
                            Text(
                                text = String.format("%.1f", score),
                                style = MaterialTheme.typography.labelMedium,
                                color = HavenColors.BgPrimary,
                                modifier = Modifier
                                    .background(HavenColors.StatusWarning, RoundedCornerShape(4.dp))
                                    .padding(horizontal = spacing.xs, vertical = 2.dp),
                            )
                        }
                    }

                    if (detail != null) {
                        val parts = buildList {
                            detail.year?.let { add(it.toString()) }
                            if (detail.genres.isNotEmpty()) add(detail.genres.take(3).joinToString(" · "))
                        }
                        if (parts.isNotEmpty()) {
                            Text(
                                text = parts.joinToString(" | "),
                                style = MaterialTheme.typography.bodySmall,
                                color = HavenColors.TextSecondary,
                            )
                        }
                        HavenButton(
                            text = if (isFavorite) "En Mi lista" else "+ Mi lista",
                            onClick = onToggleFavorite,
                            variant = HavenButtonVariant.Secondary,
                        )
                    }
                }
            }
        }

        if (detail != null) {
            val overview = detail.overview
            if (!overview.isNullOrBlank()) {
                item(key = "overview") {
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HavenColors.TextSecondary,
                    )
                }
            }

            if (detail.cast.isNotEmpty()) {
                item(key = "cast") {
                    Text(
                        text = "Reparto: ${detail.cast.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                    )
                }
            }

            val allEpisodes = if (seasons.isNotEmpty()) seasons.firstOrNull { it.number == selectedSeason }?.episodes.orEmpty()
                else detail.episodes.filter { it.season == (selectedSeason ?: detail.episodes.firstOrNull()?.season) }
            if (seasons.isNotEmpty()) {
                item(key = "season-selector") {
                    HavenSeasonSelector(
                        seasons = seasons.map { it.number to it.name },
                        selectedSeason = selectedSeason,
                        onSelectSeason = { selectedSeason = it },
                    )
                }
            }
            if (allEpisodes.isNotEmpty()) {
                item(key = "episodes-title") {
                    Text(
                        text = "Episodios (${allEpisodes.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = HavenColors.TextPrimary,
                    )
                }
                items(allEpisodes, key = { it.id }) { ep ->
                    HavenListRow(
                        title = "Ep. ${ep.number} · ${ep.title.ifBlank { "Episodio ${ep.number}" }}",
                        subtitle = "Temporada ${ep.season}",
                        onClick = { onSelectEpisode(ep.id) },
                        leading = {
                            HavenPosterImage(
                                url = ep.thumbnailUrl ?: detail.posterUrl,
                                contentDescription = ep.title,
                                modifier = Modifier.width(64.dp),
                                aspectRatio = 16f / 9f,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private enum class PlayerSettingsTab(val title: String) {
    AUDIO("Audio"),
    QUALITY("Calidad"),
    DETAILS("Detalles"),
}

@Composable
private fun PlayerQuickPill(
    text: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = HavenGlassTokens.ControlShape
    val bgColor = when {
        highlighted -> HavenColors.AccentPrimary
        focused -> HavenColors.SurfaceHigh
        else -> HavenColors.SurfaceBase
    }
    val textColor = if (highlighted) HavenColors.BgPrimary else HavenColors.TextPrimary
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .havenGlass(
                shape = shape,
                tint = bgColor,
                focused = focused,
                style = HavenGlassStyle.Control,
                selected = highlighted,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SimilarTitlesOverlay(
    items: List<MediaItem>,
    onSelectItem: (String) -> Unit,
    onClose: () -> Unit,
) {
    val spacing = HavenTheme.spacing
    val firstCardFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }

    LaunchedEffect(items.firstOrNull()?.id) {
        if (items.isNotEmpty()) {
            runCatching { firstCardFocus.requestFocus() }
        } else {
            runCatching { closeFocus.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .focusProperties { canFocus = false }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.md)
                    .havenGlass(
                        shape = HavenGlassTokens.HeroShape,
                        tint = HavenColors.SurfaceBase,
                        style = HavenGlassStyle.Overlay,
                    )
                    .focusGroup()
                    .padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Títulos similares",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = HavenColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    HavenButton(
                        text = "Cerrar",
                        onClick = onClose,
                        variant = HavenButtonVariant.Ghost,
                        modifier = Modifier
                            .focusRequester(closeFocus)
                            .focusProperties {
                                if (items.isNotEmpty()) down = firstCardFocus
                            },
                    )
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth().focusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    itemsIndexed(items, key = { _, item -> "sim-${item.id}" }) { index, item ->
                        HavenFocusableCard(
                            onClick = { onSelectItem(item.id) },
                            modifier = Modifier
                                .width(136.dp)
                                .then(if (index == 0) Modifier.focusRequester(firstCardFocus) else Modifier)
                                .focusProperties { up = closeFocus },
                        ) {
                            HavenPosterContent(
                                title = item.title,
                                posterUrl = item.posterUrl,
                                subtitle = item.year?.toString() ?: item.overview,
                                rating = item.rating,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun PlayerSettingsOverlay(
    settingsState: PlayerUiState,
    onUpdateSubtitleStyle: (TitlePlaybackOverride) -> Unit,
    playbackState: PlayerState,
    subtitleFontScale: Float,
    subtitleBackground: SubtitleBackgroundStyle,
    onSetSleepTimer: (Int?) -> Unit,
    onCopyDiagnostic: () -> Unit,
    onSaveGlobalConfiguration: () -> Unit,
    activeTab: PlayerSettingsTab,
    onSelectTab: (PlayerSettingsTab) -> Unit,
    detail: MediaDetail?,
    sources: List<StreamSource>,
    selectedIndex: Int,
    maxQuality: VideoQualityPreference,
    videoQualities: List<MediaTrackOption>,
    audioTracks: List<MediaTrackOption>,
    audioLanguageCount: Int,
    maxVideoHeightPx: Int,
    videoHeightPx: Int,
    tracksDetected: Boolean,
    subtitlesEnabled: Boolean,
    subtitleTracks: List<MediaTrackOption>,
    playbackSpeed: Float,
    scaleMode: VideoScaleMode,
    isReconfiguring: Boolean,
    playbackChangeMessage: String?,
    titleOverride: TitlePlaybackOverride?,
    canSaveConfiguration: Boolean,
    configurationSaved: Boolean,
    configurationScope: String,
    saveConfigurationLabel: String,
    onSelectSource: (Int) -> Unit,
    onSelectVideoQuality: (String) -> Unit,
    onSetMaxVideoQuality: (VideoQualityPreference) -> Unit,
    onSelectAudioTrack: (String) -> Unit,
    onSelectSubtitleTrack: (String) -> Unit,
    onSetSubtitlesEnabled: (Boolean) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSelectImageEnhancement: (ImageEnhancementMode) -> Unit,
    onSelectScaleMode: (VideoScaleMode) -> Unit,
    onSaveTitleConfiguration: () -> Unit,
    onClearTitleConfiguration: () -> Unit,
    onClose: () -> Unit,
) {
    val spacing = HavenTheme.spacing
    val panelShape = HavenGlassTokens.HeroShape
    val activeLangLabel = audioTracks.firstOrNull { it.selected }?.label ?: "Por detectar"
    val activeQualityLabel = if (videoHeightPx > 0) "${videoHeightPx}p" else "Detectando calidad"

    val panelFocus = remember { FocusRequester() }
    val focusAudio = activeTab == PlayerSettingsTab.AUDIO && audioTracks.any { it.selected }
    val focusQuality = activeTab == PlayerSettingsTab.QUALITY && videoQualities.any { it.selected }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val inputModeManager = LocalInputModeManager.current
        LaunchedEffect(activeTab, isReconfiguring, audioTracks.firstOrNull { it.selected }?.id,
            videoQualities.firstOrNull { it.selected }?.id) {
            if (isReconfiguring) return@LaunchedEffect
            if (spacing.gutter >= 40.dp) inputModeManager.requestInputMode(InputMode.Keyboard)
            withFrameNanos { }
            panelFocus.requestFocus()
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.64f))
                .pointerInput(onClose) { detectTapGestures(onTap = { onClose() }) }
                .padding(spacing.md),
            contentAlignment = if (spacing.gutter >= 40.dp) Alignment.CenterEnd else Alignment.BottomCenter,
        ) {
            val compact = spacing.gutter < 40.dp
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .heightIn(max = maxHeight * 0.94f)
                    .focusGroup()
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) },
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Popover contextual izquierdo (2 columnas en Audio/Subtítulos, rejilla en Calidad, ficha en Detalles)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(min = if (compact) 0.dp else 280.dp, max = 520.dp)
                        .havenGlass(
                            shape = panelShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Overlay,
                        )
                        .padding(spacing.lg)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (activeTab) {
                                PlayerSettingsTab.AUDIO -> "Audio y subtítulos"
                                PlayerSettingsTab.QUALITY -> "Calidad y reproducción"
                                PlayerSettingsTab.DETAILS -> "Detalles"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = HavenColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        PlayerQuickPill(
                            text = "Cerrar",
                            highlighted = false,
                            onClick = onClose,
                            modifier = if (focusAudio || focusQuality) Modifier else Modifier.focusRequester(panelFocus),
                        )
                    }

                    if (compact) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            items(PlayerSettingsTab.entries) { tab ->
                                PlayerQuickPill(
                                    text = when (tab) {
                                        PlayerSettingsTab.AUDIO -> "Audio y subtítulos"
                                        PlayerSettingsTab.QUALITY -> "Calidad"
                                        PlayerSettingsTab.DETAILS -> "Detalles"
                                    },
                                    highlighted = activeTab == tab,
                                    onClick = { onSelectTab(tab) },
                                )
                            }
                        }
                    }
                    Text(
                        text = "En reproducción: $activeQualityLabel · Audio: $activeLangLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = HavenColors.TextSecondary,
                    )
                    if (settingsState.enhancedSettings) {
                        Text(settingsState.settingsOrigin, style = MaterialTheme.typography.labelMedium, color = HavenColors.AccentBright)
                        Text("Preferido: ${settingsState.preferredAudioLabel?.let(::languageDisplayName) ?: "Pista predeterminada"} · Activo: $activeLangLabel",
                            style = MaterialTheme.typography.bodySmall, color = HavenColors.TextSecondary)
                        settingsState.connectionNotice?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = HavenColors.StatusWarning) }
                        settingsState.networkPolicyLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = HavenColors.TextSecondary) }
                    }

                    if (isReconfiguring || playbackChangeMessage != null) {
                        val shape = RoundedCornerShape(8.dp)
                        Text(
                            text = playbackChangeMessage ?: "Aplicando nueva configuración…",
                            style = MaterialTheme.typography.labelMedium,
                            color = HavenColors.AccentBright,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(HavenColors.AccentPrimary.copy(alpha = 0.14f), shape)
                                .border(1.dp, HavenColors.AccentPrimary.copy(alpha = 0.5f), shape)
                                .padding(spacing.xs),
                        )
                    }

                    when (activeTab) {
                        PlayerSettingsTab.AUDIO -> {
                            var serversExpanded by remember(sources) { mutableStateOf(false) }
                            val alternatives = remember(sources, selectedIndex, audioTracks) {
                                alternateAudioSources(sources, selectedIndex, audioTracks)
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.md),
                                maxItemsInEachRow = if (compact) 1 else 2,
                            ) {
                                // Columna izquierda: AUDIO / IDIOMA / SERVIDOR
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Text(
                                        text = "AUDIO",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = HavenColors.TextSecondary,
                                    )
                                    if (audioTracks.isNotEmpty()) {
                                        audioTracks.forEach { track ->
                                            PlayerQuickPill(
                                                text = track.label,
                                                highlighted = track.selected,
                                                onClick = { onSelectAudioTrack(track.id) },
                                                modifier = Modifier.fillMaxWidth().then(
                                                    if (focusAudio && track.selected) Modifier.focusRequester(panelFocus) else Modifier),
                                                enabled = !isReconfiguring,
                                            )
                                        }
                                        Text(
                                            text = if (audioLanguageCount > 1) "$audioLanguageCount idiomas disponibles" else "Único audio declarado por este servidor",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HavenColors.AccentBright,
                                        )
                                    } else {
                                        Text(
                                            text = if (tracksDetected) "El video no declara el idioma del audio."
                                                else "Detectando idiomas del video…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HavenColors.TextSecondary,
                                        )
                                    }
                                    if (alternatives.isNotEmpty()) {
                                        Text(
                                            text = "Otros audios según el proveedor",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = HavenColors.TextPrimary,
                                        )
                                        alternatives.forEach { (index, source) ->
                                            PlayerQuickPill(
                                                text = source.language.orEmpty(),
                                                highlighted = false,
                                                onClick = { onSelectAudioTrack("$SOURCE_AUDIO_PREFIX$index") },
                                                modifier = Modifier.fillMaxWidth(),
                                                enabled = !isReconfiguring,
                                            )
                                        }
                                        Text(
                                            text = "Idioma por confirmar al cargar. Conservamos el minuto y la pausa; si falla, volvemos a la fuente anterior.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HavenColors.TextSecondary,
                                        )
                                    } else if (tracksDetected && audioLanguageCount <= 1) {
                                        Text(
                                            text = "No hay otros idiomas disponibles en las fuentes cargadas.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HavenColors.TextSecondary,
                                        )
                                    }
                                }

                                // Columna derecha: SUBTÍTULOS
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Text(
                                        text = "SUBTÍTULOS",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = HavenColors.TextSecondary,
                                    )
                                    if (subtitleTracks.any { it.id != "off" }) {
                                        subtitleTracks.forEach { track ->
                                            PlayerQuickPill(
                                                text = track.label,
                                                highlighted = track.selected,
                                                onClick = { onSelectSubtitleTrack(track.id) },
                                                modifier = Modifier.fillMaxWidth(),
                                                enabled = !isReconfiguring,
                                            )
                                        }
                                        if (subtitlesEnabled) {
                                            if (settingsState.enhancedSettings) SubtitleAppearanceControls(settingsState, onUpdateSubtitleStyle)
                                            HavenSubtitlePreview(subtitleFontScale, subtitleBackground.alpha,
                                                textColor = playerCaptionColor(settingsState.subtitleTextColor), bottomPadding = settingsState.subtitlePosition.bottomPadding)
                                        }
                                    } else {
                                        Text(
                                            text = if (!tracksDetected) "Buscando pistas de subtítulos…"
                                                else "Este servidor no ofrece subtítulos que puedas activar o desactivar. Si aparecen dentro de la imagen, están integrados en el video. Prueba otro servidor.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HavenColors.TextSecondary,
                                        )
                                    }
                                }
                            }
                            if (sources.size > 1) {
                                PlayerQuickPill(
                                    text = if (serversExpanded) "Ocultar servidores" else "Cambiar servidor (${sources.size})",
                                    highlighted = false,
                                    onClick = { serversExpanded = !serversExpanded },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (serversExpanded) sources.forEachIndexed { index, source ->
                                    PlayerQuickPill(
                                        text = havenServerLabel(index, source.quality, source.language),
                                        highlighted = index == selectedIndex,
                                        onClick = { onSelectSource(index) },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !isReconfiguring,
                                    )
                                }
                            }
                        }

                        PlayerSettingsTab.QUALITY -> {
                            if (videoQualities.isNotEmpty()) {
                                Text(
                                    text = "RESOLUCIÓN DEL STREAM",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = HavenColors.TextSecondary,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                    videoQualities.forEach { option ->
                                        PlayerQuickPill(
                                            text = option.label,
                                            highlighted = option.selected,
                                            onClick = { onSelectVideoQuality(option.id) },
                                            modifier = Modifier.fillMaxWidth().then(
                                                if (focusQuality && option.selected) Modifier.focusRequester(panelFocus) else Modifier),
                                            enabled = !isReconfiguring,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = if (!tracksDetected) "Detectando las resoluciones del video…"
                                        else "Este servidor ofrece una sola resolución. Para otra calidad, elige otro servidor.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HavenColors.TextSecondary,
                                )
                            }
                            Text(
                                text = "Reproduciendo: ${if (videoHeightPx > 0) "${videoHeightPx}p" else "por detectar"} · Máxima detectada: ${if (maxVideoHeightPx > 0) "${maxVideoHeightPx}p" else "por detectar"}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = HavenColors.TextSecondary,
                            )
                            if (videoQualities.count { it.id != "auto" } == 1) Text(
                                "Esta fuente publica una sola resolución. Puedes probar otro servidor para buscar más opciones.",
                                style = MaterialTheme.typography.bodySmall, color = HavenColors.TextSecondary)

                            Text(
                                text = "MEJORA DE IMAGEN (NITIDEZ GPU)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = HavenColors.TextSecondary,
                                modifier = Modifier.padding(top = spacing.xs),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                ImageEnhancementMode.entries.forEach { mode ->
                                    PlayerQuickPill(
                                        text = mode.label,
                                        highlighted = mode == playbackState.imageEnhancement,
                                        onClick = { onSelectImageEnhancement(mode) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Text(
                                text = if (videoHeightPx >= PlayerState.UHD_HEIGHT_PX) {
                                    "Video en 4K nativo detectado: la nitidez GPU se pausa automáticamente."
                                } else {
                                    "Realce adaptativo por GPU (estilo CAS/FSR) para 720p, 1080p y anime sin perder fluidez."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = HavenColors.TextSecondary,
                            )

                            Text(
                                text = "VELOCIDAD Y PANTALLA",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = HavenColors.TextSecondary,
                                modifier = Modifier.padding(top = spacing.xs),
                            )
                            val speeds = listOf(0.75f to "0.75×", 1.0f to "1×", 1.25f to "1.25×", 1.5f to "1.5×", 2.0f to "2×")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                items(speeds, key = { it.first }) { (speed, label) ->
                                    PlayerQuickPill(
                                        text = label,
                                        highlighted = kotlin.math.abs(playbackSpeed - speed) < 0.01f,
                                        onClick = { onSetPlaybackSpeed(speed) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                VideoScaleMode.entries.forEach { mode ->
                                    PlayerQuickPill(
                                        text = mode.label,
                                        highlighted = mode == scaleMode,
                                        onClick = { onSelectScaleMode(mode) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        PlayerSettingsTab.DETAILS -> {
                            HavenButton("Copiar diagnóstico de reproducción", onClick = onCopyDiagnostic,
                                variant = HavenButtonVariant.Secondary)
                            if (detail != null) {
                                Text(
                                    text = detail.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = HavenColors.TextPrimary,
                                )
                                val meta = buildList {
                                    detail.year?.let { add(it.toString()) }
                                    detail.rating?.let { add("★ ${String.format(java.util.Locale.US, "%.1f", it)}") }
                                    if (detail.genres.isNotEmpty()) add(detail.genres.take(3).joinToString(" · "))
                                }
                                if (meta.isNotEmpty()) {
                                    Text(
                                        text = meta.joinToString("  ·  "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = HavenColors.AccentBright,
                                    )
                                }
                                detail.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                                    Text(
                                        text = overview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HavenColors.TextSecondary,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                        }
                    }
                            val timerOptions = listOf<Int?>(null, 5, 15, 30, 45, 60, 90)
                            HavenChoiceRow("Temporizador", if (playbackState.sleepTimerRemainingMs > 0)
                                "${formatHavenDuration(playbackState.sleepTimerRemainingMs)} restantes" else "Desactivado",
                                timerOptions.map { it?.let { minutes -> "$minutes minutos" } ?: "Desactivado" },
                                timerOptions.indexOf(playbackState.sleepTimerDurationMinutes),
                                onSelect = { index -> onSetSleepTimer(timerOptions[index]) })
                            Text("Al terminar, pausa el video y guarda tu avance. No inicia otro episodio.",
                                style = MaterialTheme.typography.bodySmall, color = HavenColors.TextSecondary)
                            TitleConfigurationSection(
                                titleOverride = titleOverride,
                                canSaveConfiguration = canSaveConfiguration,
                                configurationSaved = configurationSaved,
                                configurationScope = configurationScope,
                                saveConfigurationLabel = saveConfigurationLabel,
                                isReconfiguring = isReconfiguring,
                                onSave = onSaveTitleConfiguration,
                                onClear = onClearTitleConfiguration,
                                onSaveGlobal = onSaveGlobalConfiguration,
                            )
                }

                // En móvil las pestañas están dentro del panel.
                if (!compact) Column(
                    modifier = Modifier
                        .width(184.dp)
                        .havenGlass(
                            shape = panelShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Chrome,
                        )
                        .padding(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    PlayerSettingsRailItem(
                        iconRes = DesignR.drawable.ic_haven_audio,
                        title = "Audio",
                        subtitle = activeLangLabel,
                        selected = activeTab == PlayerSettingsTab.AUDIO,
                        onClick = { onSelectTab(PlayerSettingsTab.AUDIO) },
                    )
                    PlayerSettingsRailItem(
                        iconRes = DesignR.drawable.ic_haven_quality,
                        title = "Calidad",
                        subtitle = activeQualityLabel,
                        selected = activeTab == PlayerSettingsTab.QUALITY,
                        onClick = { onSelectTab(PlayerSettingsTab.QUALITY) },
                    )
                    PlayerSettingsRailItem(
                        iconRes = DesignR.drawable.ic_haven_info,
                        title = "Detalles",
                        subtitle = detail?.year?.toString() ?: "Info",
                        selected = activeTab == PlayerSettingsTab.DETAILS,
                        onClick = { onSelectTab(PlayerSettingsTab.DETAILS) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerGroupedActionItem(
    iconRes: Int,
    label: String,
    sublabel: String?,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .clip(shape)
            .background(if (focused) HavenColors.SurfaceHigh else Color.Transparent, shape)
            .border(
                width = if (focused) 1.5.dp else 0.dp,
                color = if (focused) HavenColors.AccentBright else Color.Transparent,
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = if (highlighted) HavenColors.AccentBright else HavenColors.TextPrimary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (highlighted) HavenColors.AccentBright else HavenColors.TextPrimary,
            maxLines = 1,
        )
        if (!sublabel.isNullOrBlank()) {
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = HavenColors.TextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlayerSettingsRailItem(
    iconRes: Int,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = HavenGlassTokens.ControlShape
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .havenGlass(
                shape = shape,
                tint = Color.Transparent,
                focused = focused,
                style = HavenGlassStyle.Control,
                selected = selected,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (selected) HavenColors.TextPrimary else HavenColors.SurfaceHigh.copy(alpha = 0.65f),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (selected) HavenColors.BgPrimary else HavenColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = HavenColors.TextPrimary,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = HavenColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            painter = painterResource(DesignR.drawable.ic_haven_chevron_right),
            contentDescription = null,
            tint = if (selected) HavenColors.AccentBright else HavenColors.TextSecondary,
            modifier = Modifier.size(14.dp),
        )
    }
}

/**
 * Ajuste persistente por título. Solo aparece la acción cuando el usuario ya cambió
 * resolución o idioma en esta sesión; así no se guarda un valor que nunca eligió.
 */
@Composable
private fun TitleConfigurationSection(
    titleOverride: TitlePlaybackOverride?,
    canSaveConfiguration: Boolean,
    configurationSaved: Boolean,
    configurationScope: String,
    saveConfigurationLabel: String,
    isReconfiguring: Boolean,
    onSave: () -> Unit,
    onClear: () -> Unit,
    onSaveGlobal: () -> Unit,
) {
    val spacing = HavenTheme.spacing
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = "Dónde se aplican tus ajustes",
            style = MaterialTheme.typography.labelMedium,
            color = HavenColors.TextSecondary,
        )
        Text(
            text = when {
                configurationSaved -> "Configuración guardada."
                titleOverride != null ->
                    "Guardada para $configurationScope: ${titleOverrideSummary(titleOverride)}."
                canSaveConfiguration -> "Aplicados solo a esta reproducción. Puedes conservarlos para $configurationScope o usarlos como preferencia general."
                else -> "Los cambios se aplican durante esta reproducción. Puedes guardarlos por título o como preferencia general."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (configurationSaved) HavenColors.StatusSuccess else HavenColors.TextSecondary,
        )
        HavenButton(
            text = saveConfigurationLabel,
            onClick = onSave,
            enabled = canSaveConfiguration && !isReconfiguring,
            variant = HavenButtonVariant.Secondary,
        )
        if (titleOverride != null) {
            HavenButton(
                text = "Usar ajustes generales en este título",
                onClick = onClear,
                variant = HavenButtonVariant.Ghost,
            )
        }
        HavenButton("Guardar como preferencia general", onClick = onSaveGlobal,
            enabled = (canSaveConfiguration || titleOverride != null) && !isReconfiguring,
            variant = HavenButtonVariant.Ghost)
        Text("La preferencia general de audio se guarda para este tipo de contenido; calidad y subtítulos se aplican a nuevas reproducciones.",
            style = MaterialTheme.typography.bodySmall, color = HavenColors.TextSecondary)
    }
}

@Composable
private fun playerCaptionColor(color: SubtitleTextColor) = when (color) {
    SubtitleTextColor.WHITE -> HavenColors.TextPrimary
    SubtitleTextColor.YELLOW -> HavenColors.SubtitleYellow
    SubtitleTextColor.CYAN -> HavenColors.AccentBright
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SubtitleAppearanceControls(state: PlayerUiState, update: (TitlePlaybackOverride) -> Unit) {
    val style = state.subtitleStyle
    com.akashiverse.core.ui.component.HavenChoiceRow("Tamaño", "${state.subtitleFontScale}×",
        listOf("Pequeño", "Normal", "Grande", "Muy grande"), listOf(0.85f, 1f, 1.25f, 1.5f).indexOf(state.subtitleFontScale),
        onSelect = { index -> update(style.copy(subtitleFontScale = listOf(0.85f, 1f, 1.25f, 1.5f)[index])) })
    com.akashiverse.core.ui.component.HavenChoiceRow("Fondo", state.subtitleBackground.label,
        SubtitleBackgroundStyle.entries.map { it.label }, state.subtitleBackground.ordinal,
        onSelect = { update(style.copy(subtitleBackground = SubtitleBackgroundStyle.entries[it])) })
    com.akashiverse.core.ui.component.HavenChoiceRow("Color", state.subtitleTextColor.label,
        SubtitleTextColor.entries.map { it.label }, state.subtitleTextColor.ordinal,
        onSelect = { update(style.copy(subtitleTextColor = SubtitleTextColor.entries[it])) })
    com.akashiverse.core.ui.component.HavenChoiceRow("Posición", state.subtitlePosition.label,
        SubtitlePosition.entries.map { it.label }, state.subtitlePosition.ordinal,
        onSelect = { update(style.copy(subtitlePosition = SubtitlePosition.entries[it])) })
    Text("Sincronización: ${String.format(java.util.Locale.US, "%+.1f s", state.subtitleOffsetMs / 1000f)}",
        style = MaterialTheme.typography.labelMedium, color = HavenColors.TextPrimary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(HavenTheme.spacing.xs)) {
        PlayerQuickPill("Adelantar 0.5 s", false, onClick = { update(style.copy(subtitleOffsetMs = (state.subtitleOffsetMs - 500).coerceAtLeast(-10_000))) })
        PlayerQuickPill("Retrasar 0.5 s", false, onClick = { update(style.copy(subtitleOffsetMs = (state.subtitleOffsetMs + 500).coerceAtMost(10_000))) })
        PlayerQuickPill("Sin desfase", state.subtitleOffsetMs == 0, onClick = { update(style.copy(subtitleOffsetMs = 0)) })
    }
    Text("Guárdalo para este título si la pista necesita siempre la misma corrección.",
        style = MaterialTheme.typography.bodySmall, color = HavenColors.TextSecondary)
}

internal fun titleOverrideSummary(override: TitlePlaybackOverride): String = listOfNotNull(
    override.preferredQuality?.label,
    override.audioLanguage?.let(::languageDisplayName),
    override.subtitlesEnabled?.let { if (it) "Subtítulos activados" else "Subtítulos desactivados" },
    override.subtitleLanguage?.let { "Subtítulos: ${languageDisplayName(it)}" },
    override.subtitleOffsetMs?.let { "Sincronización ${it / 1000f} s" },
).joinToString(" · ")

internal fun languageDisplayName(languageTag: String): String {
    val lower = languageTag.lowercase(java.util.Locale.ROOT).trim()
    if (lower == "original") return "Pista predeterminada"
    if (lower == "es") return "Español"
    if (lower == "es-419" || lower == "latino") return "Español latino"
    if (lower == "es-es" || lower == "castellano") return "Castellano"
    val display = java.util.Locale.forLanguageTag(languageTag)
        .getDisplayLanguage(java.util.Locale.forLanguageTag("es"))
        .takeIf { it.isNotBlank() }
        ?: languageTag
    return display.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(java.util.Locale.getDefault()) else ch.toString()
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    options: List<MediaTrackOption>,
    onSelect: (String) -> Unit,
) {
    if (options.isEmpty()) return
    val spacing = HavenTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = HavenColors.TextSecondary,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            items(options, key = { it.id }) { option ->
                HavenButton(
                    text = option.label,
                    onClick = { onSelect(option.id) },
                    variant = if (option.selected) {
                        HavenButtonVariant.Primary
                    } else {
                        HavenButtonVariant.Secondary
                    },
                )
            }
        }
    }
}

internal fun havenServerLabel(index: Int, quality: String?, language: String? = null): String {
    val base = "Haven Server ${index + 1}"
    val parts = buildList {
        language?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        val cleanQuality = quality?.trim()?.takeIf {
            it.isNotEmpty() && !it.contains("server", ignoreCase = true) && it.any(Char::isDigit)
        }
        cleanQuality?.let(::add)
    }
    return if (parts.isNotEmpty()) "$base · ${parts.joinToString(" · ")}" else base
}

private const val CONTROLS_HIDE_MS = 4_000L
private const val FADE_MS = 180
