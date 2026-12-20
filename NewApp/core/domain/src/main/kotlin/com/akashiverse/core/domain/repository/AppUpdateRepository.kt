package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.AppUpdateRelease
import com.akashiverse.core.model.AppUpdateState
import kotlinx.coroutines.flow.StateFlow

/**
 * Servicio interno de actualizaciones vía GitHub Releases.
 * Comprueba versiones nuevas, descarga el APK de la variante actual (móvil o TV)
 * verificando su SHA-256 cuando existe y prepara su instalación nativa.
 */
interface AppUpdateRepository {
    val currentVersionName: String
    val currentVersionCode: Int
    val githubRepository: String
    val state: StateFlow<AppUpdateState>
    val dismissedBannerTag: StateFlow<String?>

    suspend fun checkForUpdates(force: Boolean = false): Result<AppUpdateRelease?>
    suspend fun downloadUpdate(release: AppUpdateRelease): Result<String>
    fun dismissBanner(tagName: String)
    fun clearDownloadedUpdates()
}
