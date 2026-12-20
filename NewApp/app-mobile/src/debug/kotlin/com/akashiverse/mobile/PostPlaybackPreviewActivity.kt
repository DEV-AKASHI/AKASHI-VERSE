package com.akashiverse.mobile

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.akashiverse.core.designsystem.theme.HavenSpacing
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.designsystem.theme.HavenTypography
import com.akashiverse.core.designsystem.theme.HavenTvTypography
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.feature.player.presentation.common.PostPlaybackPanel
import org.json.JSONArray

/** Native layout fixture, available only in debug builds and absent from the normal navigation. */
class PostPlaybackPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = intent.getBooleanExtra("tv", false)
        requestedOrientation = if (tv) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val fixtures = runCatching {
            val data = JSONArray(assets.open("postplay-preview.json").bufferedReader().use { it.readText() })
            (0 until data.length()).map { index ->
                val item = data.getJSONObject(index)
                MediaItem(id = item.getString("id"), title = item.getString("title"), type = MediaType.MOVIE,
                    posterUrl = item.optString("posterUrl").takeIf { !item.isNull("posterUrl") && it.isNotBlank() },
                    backdropUrl = item.optString("backdropUrl").takeIf { !item.isNull("backdropUrl") && it.isNotBlank() },
                    overview = item.optString("overview").takeIf { !item.isNull("overview") && it.isNotBlank() },
                    year = item.optInt("year").takeIf { it > 0 })
            }
        }.getOrDefault(emptyList())
        setContent {
            var saved by remember { mutableStateOf(emptySet<String>()) }
            var hidden by remember { mutableStateOf(emptySet<String>()) }
            var lastHidden by remember { mutableStateOf<String?>(null) }
            HavenTheme(spacing = if (tv) HavenSpacing.Tv else HavenSpacing(), typography = if (tv) HavenTvTypography else HavenTypography) {
                PostPlaybackPanel(
                    title = "El contenido que acabas de ver",
                    items = if (intent.getStringExtra("mode") in listOf("empty", "loading")) emptyList() else fixtures.filter { it.id !in hidden },
                    loading = intent.getStringExtra("mode") == "loading", failed = false,
                    favoriteIds = saved, hiddenCount = hidden.size, canUndo = lastHidden != null,
                    onOpenMedia = { Toast.makeText(this, "Abrir detalles", Toast.LENGTH_SHORT).show() },
                    onToggleFavorite = { saved = if (it in saved) saved - it else saved + it },
                    onHide = { hidden = hidden + it; lastHidden = it },
                    onUndo = { lastHidden?.let { hidden = hidden - it }; lastHidden = null },
                    onRestore = { hidden = emptySet(); lastHidden = null }, onRetry = { },
                    onReplay = { finish() }, onBrowse = { finish() }, onClose = { finish() },
                    modifier = Modifier.safeDrawingPadding(),
                )
            }
        }
    }
}
