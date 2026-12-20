package com.akashiverse.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens
import com.akashiverse.core.designsystem.theme.LocalHavenMinimalistTv

/**
 * Fondo raíz de HAVEN:
 * - En móvil (`minimalistTv == false`): fondo obsidiana con 3 gradientes ambientales estáticos.
 * - En Android TV (`minimalistTv == true`): 1 solo `drawRect` opaco sólido (`BgPrimary`) para
 *   eliminar el overdraw de pantalla completa en GPUs Mali de gama baja.
 */
fun Modifier.havenBackdrop(): Modifier = this then HavenBackdropElement

private object HavenBackdropElement : ModifierNodeElement<HavenBackdropNode>() {
    override fun create(): HavenBackdropNode = HavenBackdropNode()
    override fun update(node: HavenBackdropNode) = Unit
    override fun InspectorInfo.inspectableProperties() {
        name = "havenBackdrop"
    }
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)
}

private class HavenBackdropNode :
    Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {

    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var topCyan: Brush? = null
    private var midSapphire: Brush? = null
    private var bottomTeal: Brush? = null

    override fun ContentDrawScope.draw() {
        drawRect(HavenColors.BgPrimary)
        if (!currentValueOf(LocalHavenMinimalistTv)) {
            val width = size.width.coerceAtLeast(1f)
            val height = size.height.coerceAtLeast(1f)
            if (width != cachedWidth || height != cachedHeight || topCyan == null) {
                cachedWidth = width
                cachedHeight = height
                val maxDim = maxOf(width, height)
                topCyan = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to HavenGlassTokens.BackdropCyan,
                        0.48f to HavenGlassTokens.BackdropCyanMid,
                        1f to Color.Transparent,
                    ),
                    center = Offset(width * 0.14f, height * 0.08f),
                    radius = maxDim * 0.72f,
                )
                midSapphire = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to HavenGlassTokens.BackdropSapphire,
                        0.52f to HavenGlassTokens.BackdropSapphireMid,
                        1f to Color.Transparent,
                    ),
                    center = Offset(width * 0.88f, height * 0.36f),
                    radius = maxDim * 0.78f,
                )
                bottomTeal = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to HavenGlassTokens.BackdropTeal,
                        0.65f to Color.Transparent,
                    ),
                    center = Offset(width * 0.45f, height * 0.96f),
                    radius = maxDim * 0.62f,
                )
            }
            topCyan?.let { drawRect(it) }
            midSapphire?.let { drawRect(it) }
            bottomTeal?.let { drawRect(it) }
        }
        drawContent()
    }
}

/**
 * Superficie adaptativa:
 * - En móvil (`minimalistTv == false`): cristal líquido estático con reflejo especular.
 * - En Android TV (`minimalistTv == true`): diseño minimalista plano (1 relleno sólido opaco +
 *   1 borde limpio de 1–2 dp, cero gradientes ni blending extra) para fluidez 60 fps y RAM baja.
 */
fun Modifier.havenGlass(
    shape: Shape = HavenGlassTokens.PanelShape,
    tint: Color = HavenColors.SurfaceBase,
    focused: Boolean = false,
    style: HavenGlassStyle = HavenGlassStyle.Panel,
    selected: Boolean = false,
): Modifier = clip(shape) then HavenSurfaceElement(shape, tint, focused, style, selected)

private data class HavenSurfaceElement(
    val shape: Shape,
    val tint: Color,
    val focused: Boolean,
    val style: HavenGlassStyle,
    val selected: Boolean,
) : ModifierNodeElement<HavenSurfaceNode>() {
    override fun create(): HavenSurfaceNode = HavenSurfaceNode(shape, tint, focused, style, selected)
    override fun update(node: HavenSurfaceNode) {
        if (node.shape != shape || node.tint != tint || node.focused != focused ||
            node.style != style || node.selected != selected
        ) {
            node.shape = shape
            node.tint = tint
            node.focused = focused
            node.style = style
            node.selected = selected
            node.invalidateDraw()
        }
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "havenGlass"
    }
}

private class HavenSurfaceNode(
    var shape: Shape,
    var tint: Color,
    var focused: Boolean,
    var style: HavenGlassStyle,
    var selected: Boolean,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    override fun ContentDrawScope.draw() {
        val outline = shape.createOutline(size, layoutDirection, this)
        val isTransparentBase = tint.alpha <= 0.01f
        val isSolidAccent = tint == HavenColors.AccentPrimary || tint == HavenColors.AccentBright

        if (currentValueOf(LocalHavenMinimalistTv)) {
            // Modo minimalista TV: 1 solo relleno sólido opaco + 1 trazo nítido, 0 gradientes.
            val flatFill = when {
                isSolidAccent -> tint
                isTransparentBase && (selected || focused) -> HavenColors.SurfaceHigh
                isTransparentBase -> Color.Transparent
                selected -> HavenColors.SurfaceHigh
                style == HavenGlassStyle.Control -> HavenColors.SurfaceAlt
                else -> tint
            }
            if (flatFill.alpha > 0.01f) {
                drawOutline(outline = outline, color = flatFill)
            }
            drawContent()
            when {
                focused -> drawOutline(
                    outline = outline,
                    color = HavenColors.AccentBright,
                    style = Stroke(width = 2.dp.toPx()),
                )
                selected && !isSolidAccent -> drawOutline(
                    outline = outline,
                    color = HavenColors.AccentPrimary,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                !isTransparentBase && !isSolidAccent -> drawOutline(
                    outline = outline,
                    color = HavenColors.Border,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            return
        }

        val (topAlpha, bottomAlpha, specularAlpha) = when (style) {
            HavenGlassStyle.Chrome -> Triple(
                HavenGlassTokens.ChromeTopAlpha,
                HavenGlassTokens.ChromeBottomAlpha,
                HavenGlassTokens.ChromeSpecularTop,
            )
            HavenGlassStyle.Panel -> Triple(
                HavenGlassTokens.PanelTopAlpha,
                HavenGlassTokens.PanelBottomAlpha,
                HavenGlassTokens.PanelSpecularTop,
            )
            HavenGlassStyle.Control -> Triple(
                HavenGlassTokens.ControlTopAlpha,
                HavenGlassTokens.ControlBottomAlpha,
                HavenGlassTokens.ControlSpecularTop,
            )
            HavenGlassStyle.Overlay -> Triple(
                HavenGlassTokens.OverlayTopAlpha,
                HavenGlassTokens.OverlayBottomAlpha,
                HavenGlassTokens.OverlaySpecularTop,
            )
        }

        val topColor = when {
            isSolidAccent -> tint
            isTransparentBase && selected -> HavenColors.SurfaceHigh.copy(alpha = 0.72f)
            isTransparentBase -> Color.Transparent
            selected -> HavenColors.SurfaceHigh.copy(alpha = (tint.alpha * topAlpha).coerceIn(0f, 0.92f))
            else -> {
                val lifted = if (tint == HavenColors.SurfaceBase) HavenColors.SurfaceAlt else tint
                lifted.copy(alpha = (tint.alpha * topAlpha).coerceIn(0f, 0.94f))
            }
        }
        val bottomColor = when {
            isSolidAccent -> HavenColors.AccentPrimary
            isTransparentBase && selected -> HavenColors.SurfaceBase.copy(alpha = 0.56f)
            isTransparentBase -> Color.Transparent
            else -> tint.copy(alpha = (tint.alpha * bottomAlpha).coerceIn(0f, 0.90f))
        }

        val bodyBrush = Brush.linearGradient(
            colors = listOf(topColor, bottomColor),
            start = Offset.Zero,
            end = Offset(size.width * 0.45f, size.height),
        )
        val sheenBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to HavenColors.GlassHighlight.copy(alpha = if (isSolidAccent) 0.24f else specularAlpha),
                0.22f to HavenColors.GlassHighlight.copy(alpha = if (isSolidAccent) 0.08f else specularAlpha * 0.38f),
                0.55f to Color.Transparent,
                0.78f to Color.Transparent,
                1f to if (isSolidAccent) Color.Transparent else HavenColors.AccentPrimary.copy(alpha = if (selected) 0.14f else 0.07f),
            ),
            startY = 0f,
            endY = size.height.coerceAtLeast(1f),
        )
        val borderBrush = when {
            focused -> null
            selected -> Brush.linearGradient(
                colorStops = arrayOf(
                    0f to HavenGlassTokens.SelectedEdgeLight,
                    0.42f to HavenGlassTokens.SelectedEdgeMid,
                    0.78f to HavenGlassTokens.EdgeShadow,
                    1f to HavenGlassTokens.SelectedEdgeDark,
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            isSolidAccent -> Brush.linearGradient(
                colors = listOf(
                    HavenColors.GlassHighlight.copy(alpha = 0.55f),
                    HavenColors.AccentBright.copy(alpha = 0.35f),
                    HavenColors.AccentPrimary.copy(alpha = 0.25f),
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            else -> Brush.linearGradient(
                colorStops = arrayOf(
                    0f to if (style == HavenGlassStyle.Chrome || style == HavenGlassStyle.Overlay) {
                        HavenGlassTokens.EdgeLightChrome
                    } else {
                        HavenGlassTokens.EdgeLight
                    },
                    0.34f to HavenGlassTokens.EdgeMiddle,
                    0.72f to HavenGlassTokens.EdgeShadow,
                    1f to HavenGlassTokens.EdgeDark,
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
        }

        val edgeStroke = Stroke(width = HavenGlassTokens.EdgeWidth.toPx())
        val focusStroke = Stroke(width = HavenGlassTokens.FocusWidth.toPx())

        if (!isTransparentBase || selected) {
            drawOutline(outline = outline, brush = bodyBrush)
            if (selected && !isSolidAccent) {
                drawOutline(outline = outline, color = HavenGlassTokens.SelectedTint)
            }
            drawOutline(outline = outline, brush = sheenBrush)
        }
        if (focused && !isSolidAccent) {
            drawOutline(outline = outline, color = HavenGlassTokens.FocusTopGlow)
        }

        drawContent()

        if (focused) {
            drawOutline(outline = outline, color = HavenColors.AccentBright, style = focusStroke)
        } else if ((!isTransparentBase || selected) && borderBrush != null) {
            drawOutline(outline = outline, brush = borderBrush, style = edgeStroke)
        }
    }
}

@Composable
fun HavenGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = HavenGlassTokens.PanelShape,
    tint: Color = HavenColors.SurfaceBase,
    focused: Boolean = false,
    style: HavenGlassStyle = HavenGlassStyle.Panel,
    selected: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.havenGlass(shape, tint, focused, style, selected), content = content)
}

/**
 * Borderless icon target for use inside floating glass chrome (top bar, search capsule, player bar).
 * Avoids box-in-box clutter while preserving a 48 dp touch/D-pad target and clear cyan focus.
 */
@Composable
fun HavenGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    shape: Shape = CircleShape,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale = rememberHavenFocusScale(interaction)

    Box(
        modifier = modifier
            .havenFocusScale(scale)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .havenGlass(
                shape = shape,
                tint = if (selected || focused) HavenColors.SurfaceHigh else Color.Transparent,
                focused = focused,
                style = HavenGlassStyle.Control,
                selected = selected,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center,
        content = content,
    )
}
