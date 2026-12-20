package com.akashiverse.feature.settings.presentation.common

import com.akashiverse.core.model.AppUpdateState
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.ViewerProfile
import com.akashiverse.core.model.PlaylistSource
import com.akashiverse.core.model.RecommendedPlaylist
import com.akashiverse.core.model.RecommendedPlaylists

/**
 * Ajustes: reproducción, listas M3U, control parental de «Explorar» y servidor avanzado.
 *
 * El estado nunca publica el PIN, solo si existe y si hay que pedirlo.
 */
data class SettingsUiState(
    val isLoading: Boolean = true,
    val exploreEnabled: Boolean = false,
    val pinConfigured: Boolean = false,
    val pinPromptVisible: Boolean = false,
    val pinError: String? = null,
    val playback: PlaybackPreferences = PlaybackPreferences(),
    val profiles: List<ViewerProfile> = listOf(ViewerProfile.Default),
    val activeProfile: ViewerProfile = ViewerProfile.Default,
    val peliapiBaseUrl: String = "",
    val connectionStatus: String? = null,
    val isTestingConnection: Boolean = false,
    val cacheSizeLabel: String = "0 MB",
    val sources: List<PlaylistSource> = emptyList(),
    val recommendedSources: List<RecommendedPlaylist> = RecommendedPlaylists.all,
    val message: String? = null,
    val networkLabel: String = "Red no disponible",
    val connectionCheckedAtMs: Long? = null,
    val lastPlaybackIssue: String? = null,
    val appVersionName: String = "",
    val appVersionCode: Int = 0,
    val githubUpdatesRepo: String = "",
    val librarySync: com.akashiverse.core.model.LibrarySyncState = com.akashiverse.core.model.LibrarySyncState(),
    val programGuide: com.akashiverse.core.model.ProgramGuideState = com.akashiverse.core.model.ProgramGuideState(),
    val appUpdateState: AppUpdateState = AppUpdateState.Idle,
    val realDebridConfigured: Boolean = false,
    val realDebridStatusLabel: String? = null,
    val isVerifyingRealDebrid: Boolean = false,
    val hybridLiveTvEnabled: Boolean = true,
)
