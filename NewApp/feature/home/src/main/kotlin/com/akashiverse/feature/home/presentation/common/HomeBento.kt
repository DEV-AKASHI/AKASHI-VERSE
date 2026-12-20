package com.akashiverse.feature.home.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import com.akashiverse.core.designsystem.R as DesignR
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.ui.component.HavenButton
import com.akashiverse.core.ui.component.HavenPosterImage
import com.akashiverse.core.ui.component.havenGlass

/** Navigation tiles describe only releases present in this catalog snapshot. */
internal data class HomeBentoTile(
    val section: HomeSectionKey,
    val title: String,
    val sample: MediaItem?,
    val count: Int?,
)

internal fun homeBentoTiles(state: HomeUiState): List<HomeBentoTile> = listOf(
    HomeSectionKey.NEW_SERIES_EPISODES to HomeSectionKey.RECENT_MOVIES,
    HomeSectionKey.NEW_ANIME_EPISODES to HomeSectionKey.NEW_ANIME,
).map { (episodesKey, fallbackKey) ->
    val episodes = state.episodesFor(episodesKey)
    if (episodes.isNotEmpty()) {
        HomeBentoTile(episodesKey, episodesKey.title, episodes.first(), episodes.size)
    } else {
        // Use exactly the same source as the existing "Ver más" destination.
        val catalog = state.catalogSections.flatMap { it.items }
        val sample = if (fallbackKey == HomeSectionKey.RECENT_MOVIES) {
            catalog.filter { it.type == MediaType.MOVIE }.recentReleases().firstOrNull()
        } else {
            catalog.firstOrNull { it.type == MediaType.ANIME }
        }
        HomeBentoTile(fallbackKey, fallbackKey.title, sample, null)
    }
}

@Composable
internal fun HomeBento(
    state: HomeUiState,
    onSeeMore: (HomeSectionKey) -> Unit,
    featuredItem: MediaItem? = state.heroItems.firstOrNull(),
    hero: @Composable (Modifier) -> Unit,
) {
    val spacing = HavenTheme.spacing
    val television = spacing.gutter >= 40.dp
    val minimalistTv = HavenTheme.minimalistTv
    val tiles = remember(state.sections) { homeBentoTiles(state) }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.sm),
    ) {
        val availableWidth = maxWidth
        if (television && minimalistTv) {
            // Diseño minimalista para TV: banner limpio a ancho completo sin tarjetas bento laterales.
            val heroHeight = (220.dp * fontScale.coerceAtMost(1.15f))
            if (featuredItem != null) {
                Box(Modifier.fillMaxWidth().height(heroHeight).focusGroup()) {
                    hero(Modifier.fillMaxWidth().fillMaxHeight())
                }
            }
        } else if (television) {
            val gap = spacing.lg
            val tileWidth = if (featuredItem == null) maxWidth else (maxWidth - gap) / 3
            val tileHeight = compactUpdateHeight(tiles, tileWidth)
            val heroWidth = (maxWidth - gap) * (2f / 3f)
            val heroHeight = if (fontScale > 1.4f) featuredItem?.let { measuredHeroHeight(it, heroWidth) } ?: 0.dp else 232.dp * fontScale.coerceAtMost(1.15f)
            // No intrinsic queries reach the artwork, hero, or any subcomposed descendant.
            val rowHeight = maxOf(heroHeight, tileHeight * 2 + gap)
            Row(
                Modifier.fillMaxWidth().height(rowHeight).focusRestorer().focusGroup(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                if (featuredItem != null) hero(Modifier.weight(2f).fillMaxHeight())
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(spacing.lg),
                ) {
                    tiles.forEach { tile ->
                        HomeUpdateShortcut(tile, { onSeeMore(tile.section) }, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
        } else {
            if (featuredItem != null) hero(Modifier.fillMaxWidth())
        }
    }
}

private val HomeBentoTile.countLabel: String
    get() = count?.let { if (it == 1) "1 capítulo disponible" else "$it capítulos disponibles" } ?: "Explorar catálogo"

private val MediaItem.featuredMetadata: String
    get() = listOfNotNull(
        when (type) {
            MediaType.MOVIE -> "Película"
            MediaType.SERIES -> "Serie"
            MediaType.ANIME -> "Anime"
            MediaType.LIVE -> "En vivo"
        },
        year?.toString(), rating?.let { String.format("%.1f / 10", it) },
    ).joinToString(" · ")

@Composable
private fun measuredHeroHeight(item: MediaItem, width: Dp): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val constraints = Constraints(maxWidth = with(density) { (width - 48.dp).roundToPx().coerceAtLeast(1) })
    val lines = listOfNotNull(
        Triple(item.title, MaterialTheme.typography.headlineMedium, 3),
        Triple(item.featuredMetadata, MaterialTheme.typography.bodyLarge, Int.MAX_VALUE),
        item.overview?.takeIf { it.isNotBlank() }?.let { Triple(it, MaterialTheme.typography.bodyLarge, 2) },
    )
    val heightPx = lines.sumOf { (text, style, maxLines) ->
        measurer.measure(AnnotatedString(text), style = style, maxLines = maxLines, constraints = constraints).size.height
    }
    val buttonText = measurer.measure(AnnotatedString("Ver vista previa"),
        style = MaterialTheme.typography.labelLarge, maxLines = 1).size.height
    val buttonHeight = maxOf(48.dp, with(density) { buttonText.toDp() } + 20.dp)
    return maxOf(220.dp * density.fontScale.coerceAtLeast(1f),
        with(density) { heightPx.toDp() } + 48.dp + buttonHeight + 12.dp * lines.size)
}

/** Measure text only; never ask an image/subcomposition for intrinsic dimensions. */
@Composable
private fun measuredTileHeight(tile: HomeBentoTile, width: Dp): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val constraints = Constraints(maxWidth = with(density) { (width - 32.dp).roundToPx().coerceAtLeast(1) })
    val body = MaterialTheme.typography.bodyLarge
    val lines = listOfNotNull(
        Triple(tile.title, MaterialTheme.typography.titleMedium, Int.MAX_VALUE),
        tile.sample?.let { Triple(it.title, body, 1) },
        tile.sample?.episodeReleaseLabel?.let { Triple(it, body, Int.MAX_VALUE) },
        Triple(tile.countLabel, body, Int.MAX_VALUE),
    )
    val heightPx = lines.sumOf { (text, style, maxLines) ->
        measurer.measure(AnnotatedString(text), style = style, maxLines = maxLines, constraints = constraints).size.height
    }
    return maxOf(136.dp, with(density) { heightPx.toDp() } + 62.dp + 8.dp * (lines.size - 1))
}

@Composable
private fun HomeBentoTileCard(tile: HomeBentoTile, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val television = HavenTheme.spacing.gutter >= 40.dp
    Box(
        modifier
            .havenGlass(
                shape = HavenGlassTokens.PanelShape,
                tint = HavenColors.SurfaceBase,
                focused = focused,
                style = HavenGlassStyle.Panel,
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 128.dp),
    ) {
        tile.sample?.let { sample ->
            HavenPosterImage(
                sample.backdropUrl ?: sample.posterUrl, null,
                modifier = Modifier.matchParentSize().alpha(0.36f),
                aspectRatio = 16f / 9f, crossfadeMillis = 0,
            )
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(
                HavenColors.SurfaceBase.copy(alpha = 0.86f),
                HavenColors.SurfaceAlt.copy(alpha = 0.62f),
                HavenColors.SurfaceBase.copy(alpha = 0.44f),
            ))))
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    tile.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = HavenColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = painterResource(DesignR.drawable.ic_haven_chevron_right),
                    contentDescription = null,
                    tint = if (focused) HavenColors.AccentBright else HavenColors.TextSecondary,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp),
                )
            }
            tile.sample?.let { sample ->
                Text(
                    sample.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = HavenColors.TextPrimary.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                sample.episodeReleaseLabel?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = HavenColors.AccentBright,
                        modifier = Modifier
                            .havenGlass(
                                shape = HavenGlassTokens.PillShape,
                                tint = HavenColors.SurfaceHigh,
                                style = HavenGlassStyle.Control,
                                selected = true,
                            )
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                tile.countLabel,
                style = if (television) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                color = HavenColors.TextSecondary,
            )
        }
    }
}

/** Static artwork and one accurate action: the shell opens the content preview. */
@Composable
internal fun HomeFeaturedCard(
    item: MediaItem,
    aspectRatio: Float,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val television = HavenTheme.spacing.gutter >= 40.dp
    val fontScale = LocalDensity.current.fontScale
    Box(
        modifier
            .heightIn(min = (if (television) 220.dp else 216.dp) * fontScale.coerceAtLeast(1f))
            .havenGlass(
                shape = HavenGlassTokens.HeroShape,
                tint = HavenColors.SurfaceBase,
                style = HavenGlassStyle.Chrome,
            ),
    ) {
        // Measure artwork after the text determines the card's height in a lazy column.
        val hasRealBackdrop = !item.backdropUrl.isNullOrBlank() && item.backdropUrl != item.posterUrl
        val artUrl = if (hasRealBackdrop) item.backdropUrl else item.posterUrl
        Box(Modifier.matchParentSize()) {
            if (hasRealBackdrop || !television) {
                HavenPosterImage(
                    url = artUrl,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    aspectRatio = aspectRatio,
                    crossfadeMillis = 0,
                    imageAlignment = if (hasRealBackdrop) Alignment.Center else Alignment.TopCenter,
                    enforceAspectRatio = false,
                )
            } else {
                HavenPosterImage(
                    url = artUrl,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().alpha(0.26f),
                    aspectRatio = aspectRatio,
                    crossfadeMillis = 0,
                    imageAlignment = Alignment.TopCenter,
                    enforceAspectRatio = false,
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.horizontalGradient(
                            listOf(
                                HavenColors.BgPrimary.copy(alpha = 0.94f),
                                HavenColors.BgPrimary.copy(alpha = 0.72f),
                                HavenColors.BgPrimary.copy(alpha = 0.30f),
                            ),
                        ),
                    ),
                )
                HavenPosterImage(
                    url = artUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(14.dp)
                        .fillMaxHeight()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, HavenColors.GlassHighlight.copy(alpha = 0.30f), RoundedCornerShape(10.dp)),
                    aspectRatio = 2f / 3f,
                    crossfadeMillis = 0,
                    imageAlignment = Alignment.TopCenter,
                    enforceAspectRatio = false,
                )
            }
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            colorStops = arrayOf(
                0f to HavenColors.BgPrimary.copy(alpha = 0.08f),
                0.38f to HavenColors.BgPrimary.copy(alpha = 0.30f),
                0.72f to HavenColors.BgPrimary.copy(alpha = 0.88f),
                1f to HavenColors.BgPrimary.copy(alpha = 0.97f),
            ),
        )))
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(if (television) 20.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                item.title,
                style = if (television) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                color = HavenColors.TextPrimary,
                maxLines = if (television) 2 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.featuredMetadata,
                style = MaterialTheme.typography.labelLarge,
                color = HavenColors.TextPrimary,

            )
            if (television) item.overview?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = HavenColors.TextPrimary.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HavenButton(
                text = "Ver vista previa", onClick = onOpenDetail,
                leadingIcon = {
                    Icon(painterResource(DesignR.drawable.ic_haven_info), null,
                        tint = HavenColors.BgPrimary, modifier = Modifier.size(20.dp))
                },
            )
        }
    }
}

/** Home-local static poster: shared poster content currently crossfades its image. */
@Composable
internal fun HomePosterContent(
    title: String,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
    rating: Double? = null,
) {
    Column(modifier) {
        Box(Modifier.clip(RoundedCornerShape(14.dp))) {
            HavenPosterImage(posterUrl, null, modifier = Modifier.fillMaxWidth(), crossfadeMillis = 0,
                aspectRatio = if (HavenTheme.spacing.gutter >= 40.dp) 16f / 9f else 2f / 3f,
                contentScale = if (HavenTheme.spacing.gutter >= 40.dp) androidx.compose.ui.layout.ContentScale.Fit else androidx.compose.ui.layout.ContentScale.Crop)
            badge?.let {
                Text(
                    it,
                    Modifier.align(Alignment.TopStart).padding(8.dp)
                        .havenGlass(
                            shape = HavenGlassTokens.PillShape,
                            tint = HavenColors.SurfaceBase,
                            style = HavenGlassStyle.Overlay,
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    color = HavenColors.TextPrimary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Text(title, Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
            style = MaterialTheme.typography.titleSmall, color = HavenColors.TextPrimary,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val metadata = listOfNotNull(subtitle?.takeIf { it.isNotBlank() }, rating?.let { String.format("%.1f / 10", it) })
        if (metadata.isNotEmpty()) Text(metadata.joinToString(" · "), Modifier.padding(4.dp),
            style = MaterialTheme.typography.bodyLarge, color = HavenColors.TextSecondary,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
