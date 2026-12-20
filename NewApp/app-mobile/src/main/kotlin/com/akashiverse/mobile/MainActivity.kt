package com.akashiverse.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.core.designsystem.theme.HavenTheme
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.PlaybackPreferences
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/**
 * Única actividad de la app móvil.
 *
 * Todo el contenido es Compose, con fondo oscuro de HAVEN y edge-to-edge: las barras
 * del sistema son transparentes con íconos claros, y el `Scaffold` raíz aplica los
 * insets de seguridad.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var librarySyncRepository: com.akashiverse.core.domain.repository.LibrarySyncRepository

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
                interfaceTextScale = preferences.interfaceTextScale,
                reduceMotion = preferences.reduceMotion,
            ) {
                val identity = androidx.compose.runtime.remember { NativeIdentity(this@MainActivity) }
                com.akashiverse.feature.settings.presentation.identity.HavenIdentityHost(
                    googleSignIn = identity::signIn, scanCode = identity::scan,
                ) { HavenMobileApp() }
            }
        }
    }
}
