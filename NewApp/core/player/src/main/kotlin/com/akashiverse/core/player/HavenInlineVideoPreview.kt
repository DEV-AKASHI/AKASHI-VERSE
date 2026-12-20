package com.akashiverse.core.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.akashiverse.core.model.PlaybackPreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.model.withNetworkPolicy
import com.akashiverse.core.network.PlaybackConnectionMonitor
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.VideoQualityPreference
import kotlinx.coroutines.delay

private const val PREVIEW_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

/**
 * Infiere automáticamente `Referer`, `Origin` y `User-Agent` requeridos por CDNs de previews
 * (Pornhub, XVideos, XNXX, Eporner) para evitar rechazos HTTP 403 en Media3.
 */
fun inferPreviewHeaders(url: String): Map<String, String> {
    val host = runCatching { java.net.URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
    return when {
        "phncdn.com" in host || "pornhub.com" in host -> mapOf(
            "Referer" to "https://es.pornhub.com/",
            "Origin" to "https://es.pornhub.com",
            "User-Agent" to PREVIEW_USER_AGENT,
        )
        "xvideos" in host || "xv-cdn" in host -> mapOf(
            "Referer" to "https://www.xvideos.es/",
            "User-Agent" to PREVIEW_USER_AGENT,
        )
        "xnxx" in host -> mapOf(
            "Referer" to "https://www.xnxx.com/",
            "User-Agent" to PREVIEW_USER_AGENT,
        )
        "eporner" in host -> mapOf(
            "Referer" to "https://www.eporner.com/",
            "User-Agent" to PREVIEW_USER_AGENT,
        )
        else -> mapOf("User-Agent" to PREVIEW_USER_AGENT)
    }
}

/**
 * Convierte una URL directa de tráiler o mini-video (`.mp4`, `.m4v`, `.webm`, `.m3u8` o
 * streams MP4 directos de `googlevideo.com/videoplayback`) en un [StreamSource] reproducible
 * nativamente por Media3/ExoPlayer, sin WebView ni anuncios.
 */
fun parseDirectPreviewSource(
    url: String?,
    headers: Map<String, String> = emptyMap(),
): StreamSource? {
    val clean = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val uri = runCatching { java.net.URI(clean) }.getOrNull() ?: return null
    if (uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank() || uri.userInfo != null) {
        return null
    }
    val path = uri.path.orEmpty()
    val host = uri.host.orEmpty().lowercase()
    val format = when {
        path.endsWith(".m3u8", ignoreCase = true) -> StreamFormat.HLS
        path.endsWith(".mp4", ignoreCase = true) ||
            path.endsWith(".m4v", ignoreCase = true) ||
            path.endsWith(".webm", ignoreCase = true) ||
            ("googlevideo.com" in host && path.contains("videoplayback", ignoreCase = true)) -> StreamFormat.MP4
        else -> return null
    }
    val effectiveHeaders = inferPreviewHeaders(clean) + headers
    return StreamSource(
        url = clean,
        format = format,
        headers = effectiveHeaders,
    )
}

/**
 * Superficie ligera de vista previa automática estilo Netflix sobre Media3/ExoPlayer.
 *
 * - Mantiene una sola instancia acotada al ciclo de vida del composable y la libera en `onDispose`.
 * - Arranca silenciada por defecto ([muted] = true) tras [startDelayMs] para no saturar red/CPU
 *   al desplazarse rápido.
 * - Hace crossfade por `alpha` recién cuando Media3 rinde el primer frame real, evitando parpadeos.
 */
@Composable
fun HavenInlineVideoPreview(
    previewUrl: String?,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    muted: Boolean = true,
    loop: Boolean = true,
    startDelayMs: Long = 900L,
    scaleMode: VideoScaleMode = VideoScaleMode.FILL,
    headers: Map<String, String> = emptyMap(),
    onPlayingChanged: (Boolean) -> Unit = {},
    onFailed: () -> Unit = {},
    preferences: PlaybackPreferences? = null,
) {
    val source = remember(previewUrl, headers) { parseDirectPreviewSource(previewUrl, headers) }
    val context = LocalContext.current.applicationContext
    val networkFlow = remember(context, preferences != null) {
        if (preferences == null) flowOf(PlaybackNetwork.OTHER) else PlaybackConnectionMonitor(context).status.map { it.network }
    }
    val network by networkFlow.collectAsStateWithLifecycle(initialValue = PlaybackNetwork.OTHER)
    val effectivePreferences = preferences?.withNetworkPolicy(network)
        ?: PlaybackPreferences(preferredQuality = VideoQualityPreference.P720)
    val lifecycleOwner = LocalLifecycleOwner.current

    var readyToAttach by remember(source, active) { mutableStateOf(false) }
    var failed by remember(source, active) { mutableStateOf(false) }

    LaunchedEffect(source, active, startDelayMs) {
        readyToAttach = false
        failed = false
        if (source != null && active) {
            if (startDelayMs > 0L) delay(startDelayMs)
            readyToAttach = true
        }
    }

    val controller = if (source != null && active && readyToAttach && !failed) {
        remember(source) { HavenPlayerController(context) }
    } else {
        null
    }

    if (controller != null) {
        val playerState by controller.state.collectAsState()

        DisposableEffect(controller) {
            onDispose {
                onPlayingChanged(false)
                controller.release()
            }
        }

        DisposableEffect(lifecycleOwner, controller) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> controller.pause()
                    Lifecycle.Event.ON_RESUME -> if (!failed) controller.play()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        LaunchedEffect(controller, source, effectivePreferences) {
            controller.setMuted(muted)
            controller.setSource(
                source = source!!,
                autoPlay = true,
                preferences = effectivePreferences,
            )
        }

        LaunchedEffect(controller, muted) {
            controller.setMuted(muted)
        }

        LaunchedEffect(controller, playerState.error) {
            if (playerState.error != null) {
                failed = true
                onPlayingChanged(false)
                onFailed()
                controller.stop()
            }
        }

        LaunchedEffect(controller, playerState.isEnded, loop) {
            if (playerState.isEnded && loop && !failed) {
                controller.seekTo(0L)
                controller.play()
            }
        }

        LaunchedEffect(controller, playerState.hasRenderedFirstFrame, failed) {
            if (!failed && !playerState.hasRenderedFirstFrame) {
                delay(10_000L)
                failed = true
                onPlayingChanged(false)
                onFailed()
                controller.stop()
            }
        }

        val visible = playerState.hasRenderedFirstFrame && !failed
        LaunchedEffect(visible) {
            onPlayingChanged(visible)
        }

        val videoAlpha = if (visible) 1f else 0f

        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer { alpha = videoAlpha },
        ) {
            HavenPlayerSurface(
                controller = controller,
                modifier = Modifier.fillMaxSize(),
                scaleMode = scaleMode,
            )
        }
    }
}
