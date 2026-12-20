package com.akashiverse.core.data.di

import com.akashiverse.core.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Configuración de `peliapi` leída de [SettingsRepository].
 *
 * No guarda la URL: la expone como flujo para que [ProviderBootstrap] vuelva a registrar el
 * proveedor cuando el usuario cambia la dirección desde Ajustes, sin reiniciar la app.
 */
@Singleton
class PeliapiConfig @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    /** URL base normalizada (sin espacios) y sin repeticiones consecutivas. */
    val baseUrl: Flow<String> = settingsRepository.peliapiBaseUrl
        .map(String::trim)
        .distinctUntilChanged()

    /** Token personal de Real-Debrid leído cifrado desde Android Keystore. */
    val realDebridToken: Flow<String> = settingsRepository.realDebridToken
        .map(String::trim)
        .distinctUntilChanged()

    /** Habilita o deshabilita canales híbridos embed en TV en vivo. */
    val hybridLiveTvEnabled: Flow<Boolean> = settingsRepository.hybridLiveTvEnabled
        .distinctUntilChanged()

    /** Persiste una URL pública descubierta automáticamente tras un cambio de túnel. */
    suspend fun persistDiscoveredUrl(url: String) {
        settingsRepository.setPeliapiBaseUrl(url)
    }
}
