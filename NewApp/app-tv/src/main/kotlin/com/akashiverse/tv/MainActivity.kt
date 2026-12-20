package com.akashiverse.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenSpacing
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.designsystem.theme.HavenTvTypography
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.PlaybackPreferences
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/**
 * Única actividad de la app de TV.
 *
 * Edge-to-edge y tema oscuro. El espaciado de 10 pies (`HavenSpacing.Tv`) se aplica
 * en la raíz para que todas las pantallas usen el gutter de 48 dp.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var librarySyncRepository: com.akashiverse.core.domain.repository.LibrarySyncRepository

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                delay(1000)
                while (true) { librarySyncRepository.synchronize(); delay(30_000) }
            }
        }

        setContent {
            val preferences by settingsRepository.publicPlaybackPreferences.collectAsStateWithLifecycle(
                initialValue = PlaybackPreferences(),
            )
            HavenTheme(
                spacing = HavenSpacing.Tv,
                typography = HavenTvTypography,
                interfaceTextScale = preferences.interfaceTextScale,
                reduceMotion = preferences.reduceMotion,
                minimalistTv = true,
            ) {
                com.akashiverse.feature.settings.presentation.identity.HavenIdentityHost(television = true) {
                    HavenTvApp(onExit = { finish() })
                }
            }
        }
    }
}
