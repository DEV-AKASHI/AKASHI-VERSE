package com.akashiverse.core.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.akashiverse.core.designsystem.theme.HavenColors

/** Eight original HAVEN characters, authored as vectors; no raster downloads or animation. */
@Composable
fun HavenProfileAvatar(avatarId: String, modifier: Modifier = Modifier, description: String? = null) {
    Canvas(modifier.aspectRatio(1f).clip(AvatarFrame).semantics { if (description != null) contentDescription = description }) {
        val ratio = size.width / 100f
        scale(ratio, ratio, pivot = Offset.Zero) { character(avatarId) }
    }
}
private val AvatarFrame = RoundedCornerShape(percent = 22)

private fun DrawScope.character(id: String) {
    val ink = HavenColors.BgPrimary
    val light = HavenColors.TextPrimary
    val accent = when (id) {
        "fox" -> HavenColors.StatusWarning; "owl" -> HavenColors.AvatarViolet
        "cat" -> HavenColors.StatusSuccess; "ghost" -> HavenColors.AvatarIce
        "manta" -> HavenColors.AvatarRose; "bear" -> HavenColors.TextSecondary
        else -> HavenColors.AccentPrimary
    }
    fun polygon(color: Color, vararg points: Pair<Float, Float>) {
        drawPath(Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.first, p.second) else lineTo(p.first, p.second) }; close() }, color)
    }
    fun eye(x: Float, y: Float = 48f, radius: Float = 3.4f) { drawCircle(ink, radius, Offset(x, y)) }
    drawRoundRect(accent.copy(alpha = .14f), Offset.Zero, Size(100f, 100f), CornerRadius(22f))
    drawCircle(accent.copy(alpha = .10f), 52f, Offset(85f, 10f))
    when (id) {
        "fox" -> {
            polygon(accent, 20f to 18f, 45f to 33f, 59f to 33f, 81f to 18f, 76f to 62f, 50f to 83f, 24f to 62f)
            polygon(ink, 26f to 29f, 36f to 37f, 27f to 45f)
            polygon(ink, 73f to 29f, 64f to 37f, 73f to 45f)
            polygon(light, 25f to 58f, 45f to 55f, 50f to 76f)
            polygon(light, 75f to 58f, 55f to 55f, 50f to 76f)
            eye(38f); eye(62f); polygon(ink, 45f to 65f, 55f to 65f, 50f to 71f)
        }
        "owl" -> {
            polygon(accent, 22f to 23f, 38f to 31f, 63f to 31f, 78f to 23f, 75f to 71f, 50f to 85f, 25f to 71f)
            drawCircle(light, 17f, Offset(36f, 49f)); drawCircle(light, 17f, Offset(64f, 49f))
            eye(36f, 49f, 5f); eye(64f, 49f, 5f)
            polygon(HavenColors.StatusWarning, 44f to 60f, 56f to 60f, 50f to 70f)
            drawLine(ink, Offset(29f, 33f), Offset(43f, 37f), 4f)
            drawLine(ink, Offset(57f, 37f), Offset(71f, 33f), 4f)
        }
        "robot" -> {
            drawLine(accent, Offset(50f, 15f), Offset(50f, 28f), 4f); drawCircle(light, 4f, Offset(50f, 15f))
            drawRoundRect(accent, Offset(19f, 28f), Size(62f, 52f), CornerRadius(12f))
            drawRoundRect(ink, Offset(27f, 37f), Size(46f, 22f), CornerRadius(8f))
            drawRoundRect(light, Offset(34f, 43f), Size(5f, 9f), CornerRadius(2f))
            drawRoundRect(light, Offset(61f, 43f), Size(5f, 9f), CornerRadius(2f))
            drawLine(ink, Offset(40f, 68f), Offset(60f, 68f), 4f)
            drawRoundRect(accent, Offset(11f, 43f), Size(6f, 20f), CornerRadius(3f))
            drawRoundRect(accent, Offset(83f, 43f), Size(6f, 20f), CornerRadius(3f))
        }
        "cat" -> {
            polygon(accent, 24f to 17f, 43f to 32f, 58f to 32f, 76f to 17f, 79f to 65f, 66f to 80f, 34f to 80f, 21f to 65f)
            eye(37f, 49f); eye(63f, 49f)
            polygon(ink, 46f to 60f, 54f to 60f, 50f to 65f)
            drawLine(ink, Offset(50f, 64f), Offset(50f, 70f), 2f)
            listOf(55f, 63f).forEach { y ->
                drawLine(light, Offset(12f, y), Offset(31f, y + 3f), 2f)
                drawLine(light, Offset(69f, y + 3f), Offset(88f, y), 2f)
            }
        }
        "ghost" -> {
            drawPath(Path().apply {
                moveTo(24f, 79f); lineTo(24f, 44f); cubicTo(24f, 10f, 76f, 10f, 76f, 44f)
                lineTo(76f, 79f); lineTo(64f, 71f); lineTo(51f, 81f); lineTo(38f, 71f); close()
            }, accent)
            eye(39f, 45f, 4f); eye(61f, 45f, 4f)
            drawOval(ink, Offset(45f, 58f), Size(10f, 12f))
        }
        "manta" -> {
            drawPath(Path().apply {
                moveTo(9f, 58f); quadraticTo(20f, 26f, 42f, 38f); quadraticTo(50f, 15f, 58f, 38f)
                quadraticTo(80f, 26f, 91f, 58f); quadraticTo(67f, 51f, 53f, 76f)
                lineTo(50f, 88f); lineTo(47f, 76f); quadraticTo(33f, 51f, 9f, 58f); close()
            }, accent)
            eye(42f, 49f); eye(58f, 49f)
            drawArc(ink, 15f, 150f, false, Offset(43f, 54f), Size(14f, 10f), style = Stroke(2.5f))
        }
        "bear" -> {
            drawCircle(accent, 13f, Offset(28f, 31f)); drawCircle(accent, 13f, Offset(72f, 31f))
            drawCircle(ink, 6f, Offset(28f, 31f)); drawCircle(ink, 6f, Offset(72f, 31f))
            drawCircle(light, 32f, Offset(50f, 53f)); eye(36f, 48f); eye(64f, 48f)
            drawOval(accent, Offset(35f, 57f), Size(30f, 22f)); drawOval(ink, Offset(44f, 59f), Size(12f, 8f))
            drawLine(ink, Offset(50f, 65f), Offset(50f, 72f), 2f)
        }
        else -> {
            drawCircle(accent, 35f, Offset(50f, 49f))
            drawRoundRect(light, Offset(18f, 32f), Size(64f, 36f), CornerRadius(16f))
            drawRoundRect(ink, Offset(23f, 37f), Size(54f, 26f), CornerRadius(12f))
            drawCircle(accent, 4f, Offset(39f, 49f)); drawCircle(accent, 4f, Offset(61f, 49f))
            drawLine(light.copy(alpha = .5f), Offset(29f, 41f), Offset(40f, 41f), 2f)
            drawRoundRect(accent, Offset(35f, 77f), Size(30f, 10f), CornerRadius(5f))
            drawCircle(light, 3f, Offset(50f, 20f))
        }
    }
}
