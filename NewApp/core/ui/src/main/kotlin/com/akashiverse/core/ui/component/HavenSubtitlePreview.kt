package com.akashiverse.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenTheme

@Composable
fun HavenSubtitlePreview(fontScale: Float, backgroundAlpha: Float, modifier: Modifier = Modifier,
    textColor: Color = HavenColors.TextPrimary, bottomPadding: Float = 0.08f) {
    Box(modifier.fillMaxWidth().havenGlass(MaterialTheme.shapes.medium)
        .heightIn(min = 112.dp).padding(HavenTheme.spacing.md), contentAlignment = when {
            bottomPadding >= 0.5f -> Alignment.TopCenter
            bottomPadding >= 0.15f -> Alignment.Center
            else -> Alignment.BottomCenter
        }) {
        Text("Así se verán tus subtítulos", color = textColor,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize * fontScale),
            modifier = Modifier.background(HavenColors.BgPrimary.copy(alpha = backgroundAlpha.coerceIn(0f, 1f)), MaterialTheme.shapes.small)
                .padding(HavenTheme.spacing.xs))
    }
}
