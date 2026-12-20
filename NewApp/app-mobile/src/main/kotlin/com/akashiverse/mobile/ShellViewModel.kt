package com.akashiverse.mobile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.akashiverse.core.domain.repository.AppUpdateRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.AppUpdateRelease
import com.akashiverse.core.model.AppUpdateState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado que la navegación necesita: si «Explorar» está activo, destino inicial y avisos de actualización. */
@HiltViewModel
class ShellViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val appUpdateRepository: AppUpdateRepository,
) : ViewModel() {

    init {
        viewModelScope.launch {
            appUpdateRepository.checkForUpdates(force = false)
        }
    }

    val activeProfileId = settingsRepository.activeProfile.map { it.id }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), settingsRepository.currentProfileId)

    val exploreEnabled: StateFlow<Boolean> = settingsRepository.exploreEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
            initialValue = false,
        )

    /** Null until the active profile's public preferences have loaded. */
    val startDestinationRoute: StateFlow<String?> = settingsRepository.publicPlaybackPreferences
        .map { it.startDestination.routeKey }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
            initialValue = null,
        )

    val availableUpdate: StateFlow<AppUpdateRelease?> = combine(
        appUpdateRepository.state,
        appUpdateRepository.dismissedBannerTag,
    ) { updateState, dismissedTag ->
        val release = when (updateState) {
            is AppUpdateState.Available -> updateState.release
            is AppUpdateState.ReadyToInstall -> updateState.release
            else -> null
        }
        release?.takeUnless { it.tagName == dismissedTag }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = null,
    )

    fun dismissUpdateBanner(tagName: String) {
        appUpdateRepository.dismissBanner(tagName)
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
    }
}
