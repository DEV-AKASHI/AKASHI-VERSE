package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.TitlePlaybackOverride
import com.akashiverse.core.model.ViewerProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/**
 * Preferencias. «Explorar» permanece desactivado hasta activación explícita y la URL de
 * `peliapi` se puede cambiar en caliente para probar contra una red local.
 */
interface SettingsRepository {
    val viewerProfiles: Flow<List<ViewerProfile>> get() = flowOf(listOf(ViewerProfile.Default))
    val activeProfile: Flow<ViewerProfile> get() = flowOf(ViewerProfile.Default)
    val currentProfileId: String get() = ViewerProfile.DEFAULT_ID
    val accountOwnerId: String? get() = null
    suspend fun createProfile(name: String) { error("Los perfiles no están disponibles") }
    suspend fun renameActiveProfile(name: String) { error("Los perfiles no están disponibles") }
    suspend fun selectProfile(id: String) {}
    suspend fun updateLocalProfile(id: String, name: String, avatarId: String) { error("Perfiles no disponibles") }
    suspend fun deleteLocalProfile(id: String) { error("Perfiles no disponibles") }
    suspend fun useAccountProfiles(ownerId: String?, profiles: List<ViewerProfile> = emptyList()) { error("Cuentas no disponibles") }

    val exploreEnabled: Flow<Boolean>
    suspend fun setExploreEnabled(enabled: Boolean)

    val playbackPreferences: Flow<PlaybackPreferences>
    suspend fun updatePlaybackPreferences(transform: (PlaybackPreferences) -> PlaybackPreferences)

    /** Profile-scoped preferences for public content; legacy/adult configuration stays untouched. */
    val publicPlaybackPreferences: Flow<PlaybackPreferences> get() = playbackPreferences
    suspend fun updatePublicPlaybackPreferences(transform: (PlaybackPreferences) -> PlaybackPreferences) = updatePlaybackPreferences(transform)
    val publicTitlePlaybackOverrides: Flow<Map<String, TitlePlaybackOverride>> get() = titlePlaybackOverrides
    suspend fun setPublicTitlePlaybackOverride(mediaId: String, titleOverride: TitlePlaybackOverride?) = setTitlePlaybackOverride(mediaId, titleOverride)

    /**
     * Configuración fijada por título, indexada por `mediaId`. Un registro de una serie o
     * anime se aplica a todos sus episodios; el de una película, solo a esa película.
     */
    val titlePlaybackOverrides: Flow<Map<String, TitlePlaybackOverride>>

    /** `null` elimina el override y devuelve el título a las preferencias globales. */
    suspend fun setTitlePlaybackOverride(mediaId: String, titleOverride: TitlePlaybackOverride?)

    /**
     * URL base efectiva del proveedor `peliapi`. Si el usuario no configuró ninguna, emite el
     * valor por defecto del build (en `debug`, `http://10.0.2.2:3000` para el emulador).
     */
    val peliapiBaseUrl: Flow<String>

    /** `null` o vacío borra el valor y vuelve al default del build. */
    suspend fun setPeliapiBaseUrl(url: String?)

    suspend fun hasPin(): Boolean
    suspend fun setPin(pin: String?)
    suspend fun verifyPin(pin: String): Boolean

    val recentChannels: Flow<List<String>> get() = flowOf(emptyList())
    suspend fun rememberChannel(channelId: String) {}

    val hiddenChannels: Flow<Set<String>> get() = emptyFlow()
    suspend fun hideChannel(channelId: String) {}
    suspend fun restoreHiddenChannels() {}

    val hiddenRecommendations: Flow<Set<String>> get() = flowOf(emptySet())
    suspend fun setRecommendationHidden(key: String, hidden: Boolean) {}
    suspend fun restoreHiddenRecommendations() {}

    val realDebridToken: Flow<String> get() = flowOf("")
    suspend fun setRealDebridToken(token: String?) {}
    val realDebridStatusLabel: Flow<String?> get() = flowOf(null)
    suspend fun setRealDebridStatusLabel(label: String?) {}

    val hybridLiveTvEnabled: Flow<Boolean> get() = flowOf(true)
    suspend fun setHybridLiveTvEnabled(enabled: Boolean) {}
}
