package com.akashiverse.core.ui.component

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import java.net.URI
import com.akashiverse.core.designsystem.theme.HavenColors

/** Proporciones y tiempos de imagen compartidos por poster y backdrop. */
object HavenImageDefaults {
    /** Poster vertical 2:3. */
    const val PosterAspectRatio: Float = 2f / 3f

    /** Backdrop horizontal 16:9. */
    const val BackdropAspectRatio: Float = 16f / 9f

    /** Fundido de entrada muy corto: perceptible, sin coste de animación larga. */
    const val CrossfadeMillis: Int = 0
}

/**
 * Imagen de catálogo con Coil.
 *
 * El hueco se pinta con sólido [HavenColors.SurfaceAlt]: mientras carga, si falla
 * o si no hay URL, se ve una superficie limpia, nunca un salto de layout. No se
 * usa placeholder con `blur` ni `shimmer`.
 *
 * Coil decodifica al tamaño que le imponen las restricciones de medida, así que
 * la imagen se pide ya al tamaño final de la pantalla (clave en 1.5-2 GB de RAM).
 * El tamaño lo decide el `modifier` del llamador mediante [aspectRatio] y ancho.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun HavenPosterImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    aspectRatio: Float = HavenImageDefaults.PosterAspectRatio,
    crossfadeMillis: Int = HavenImageDefaults.CrossfadeMillis,
    onError: (() -> Unit)? = null,
    contentScale: ContentScale = ContentScale.Crop,
    imageAlignment: Alignment = Alignment.Center,
    enforceAspectRatio: Boolean = true,
) {
    val context = LocalContext.current
    val candidates = remember(url, aspectRatio) {
        artworkRequestUrls(url, isBackdrop = aspectRatio > 1.2f)
    }
    var attempt by remember(candidates) { mutableIntStateOf(0) }
    val hdUrl = candidates.getOrNull(attempt)
    val request = remember(context, hdUrl) {
        ImageRequest.Builder(context)
            .data(hdUrl)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }

    Box(
        modifier = modifier
            .then(if (enforceAspectRatio) Modifier.aspectRatio(aspectRatio) else Modifier)
            .background(HavenColors.SurfaceAlt),
    ) {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = imageAlignment,
            onError = {
                if (attempt < candidates.lastIndex) attempt++ else onError?.invoke()
            },
            modifier = Modifier.matchParentSize(),
        )
    }
}

private val PELISPLUS_THUMB_REGEX = Regex("-thumb(?=\\.(?:jpg|jpeg|png|webp)$)", RegexOption.IGNORE_CASE)
private val TMDB_SIZE_REGEX = Regex("^/t/p/(?:w[0-9]+|h[0-9]+|original)/", RegexOption.IGNORE_CASE)
private val TVMAZE_ORIGINAL_REGEX = Regex("^/uploads/images/original_untouched/")
private val MZSTATIC_DIM_REGEX = Regex("/([0-9]+)x([0-9]+)bb(?=[.\\-])")
private val IMAGE_EXT_REGEX = Regex("(\\.(?:jpg|jpeg|png|webp))(?=\\?|$)", RegexOption.IGNORE_CASE)

/**
 * Pide el original de los CDN conocidos y conserva los enlaces de otros proveedores.
 * No convierte una imagen pequeña en Full HD ni fuerza bitmaps originales en memoria.
 */
internal fun upgradePosterUrlToHd(rawUrl: String?, isBackdrop: Boolean): String? {
    val clean = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val parsed = runCatching { URI(clean) }.getOrNull() ?: return clean
    val host = parsed.host?.lowercase() ?: return clean
    val path = parsed.rawPath.orEmpty()
    var upgradedPath = path
    if (host == "pelisplushd.la" || host == "www.pelisplushd.la") {
        upgradedPath = path.replace(PELISPLUS_THUMB_REGEX, "")
    } else if (host == "image.tmdb.org") {
        // Tamaños óptimos HD (w500 póster / w1280 backdrop): nítidos en TV y móvil sin descargar 4-8 MB por tarjeta.
        val tmdbSize = if (isBackdrop) "/t/p/w1280/" else "/t/p/w500/"
        upgradedPath = path.replace(TMDB_SIZE_REGEX, tmdbSize)
    } else if (host == "static.tvmaze.com") {
        upgradedPath = path.replace(
            TVMAZE_ORIGINAL_REGEX,
            if (isBackdrop) "/uploads/images/medium_landscape/" else "/uploads/images/medium_portrait/",
        )
    } else if (host == "mzstatic.com" || host.endsWith(".mzstatic.com")) {
        val targetDim = if (isBackdrop) "1200x1200bb" else "600x600bb"
        upgradedPath = MZSTATIC_DIM_REGEX.replace(path) {
            "/$targetDim"
        }
    }
    var upgraded = if (path.isNotEmpty()) clean.replaceFirst(path, upgradedPath) else clean
    // XVideos / XNXX: thumbs169 o thumbs169l -> thumbs169lll (HD)
    if (upgraded.contains("thumbs169/", ignoreCase = true) || upgraded.contains("thumbs169l/", ignoreCase = true)) {
        upgraded = upgraded
            .replace("/thumbs169/", "/thumbs169lll/", ignoreCase = true)
            .replace("/thumbs169l/", "/thumbs169lll/", ignoreCase = true)
    }
    return upgraded
}

/** Highest quality first; never leave the tile blank merely because a CDN variant is missing. */
internal fun artworkRequestUrls(rawUrl: String?, isBackdrop: Boolean): List<String> {
    val raw = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
    val best = upgradePosterUrlToHd(raw, isBackdrop) ?: raw
    val parsed = runCatching { URI(best) }.getOrNull()
    val standardFallback = if (parsed?.host?.lowercase() in setOf("pelisplushd.la", "www.pelisplushd.la") &&
        parsed?.rawPath?.contains("/poster/") == true && !parsed.rawPath.contains("-thumb.")
    ) {
        best.replace(IMAGE_EXT_REGEX, "-thumb$1")
    } else if (parsed?.host.equals("image.tmdb.org", ignoreCase = true) &&
        parsed?.rawPath?.startsWith("/t/p/original/") == true
    ) {
        best.replaceFirst("/t/p/original/", if (isBackdrop) "/t/p/w1280/" else "/t/p/w780/")
    } else if (parsed?.host.equals("static.tvmaze.com", ignoreCase = true)) {
        best.replaceFirst("/original_untouched/", if (isBackdrop) "/medium_landscape/" else "/medium_portrait/")
    } else if (parsed?.host?.lowercase()?.let { it == "mzstatic.com" || it.endsWith(".mzstatic.com") } == true) {
        best.replaceFirst("/2000x2000bb", "/1000x1000bb")
    } else null
    return listOfNotNull(best, standardFallback, raw).distinct()
}
