package com.akashiverse.core.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Punto de entrada mínimo para que las pantallas de reproducción obtengan el controlador
 * compartido sin arrastrar Hilt a las features. El controlador es `@Singleton`: VOD y zapping
 * usan la misma instancia de ExoPlayer.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface HavenPlayerEntryPoint {
    fun playerController(): HavenPlayerController
}

/** Controlador de reproducción de toda la app, recordado por composición. */
@Composable
fun rememberHavenPlayerController(): HavenPlayerController {
    val context = LocalContext.current
    return remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            HavenPlayerEntryPoint::class.java,
        ).playerController()
    }
}
