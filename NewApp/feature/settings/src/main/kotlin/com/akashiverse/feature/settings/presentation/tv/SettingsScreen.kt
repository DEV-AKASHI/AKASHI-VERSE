package com.akashiverse.feature.settings.presentation.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akashiverse.feature.settings.presentation.common.SettingsContent
import com.akashiverse.feature.settings.presentation.common.SettingsViewModel

/**
 * Ajustes en TV. Los campos de texto se editan con el IME del televisor; el resto de
 * controles son botones y un switch enfocables por D-Pad.
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsContent(
        state = state,
        onSelectProfile = viewModel::selectProfile,
        onCreateProfile = viewModel::createProfile,
        onRenameProfile = viewModel::renameProfile,
        onResetPlaybackPreferences = viewModel::resetPlaybackPreferences,
        onUpdatePreferences = viewModel::updatePreferences,
        onResetSection = viewModel::resetSection,
        onExploreChange = viewModel::setExploreEnabled,
        onSubmitPin = viewModel::submitPin,
        onCancelPin = viewModel::cancelPinPrompt,
        onConfigurePin = viewModel::configurePin,
        onSelectQuality = viewModel::setPreferredQuality,
        onSelectAudioLanguage = viewModel::setPreferredAudioLanguage,
        onSelectMovieAudioLanguage = viewModel::setMovieAudioLanguage,
        onSelectSeriesAudioLanguage = viewModel::setSeriesAudioLanguage,
        onSelectAnimeAudioLanguage = viewModel::setAnimeAudioLanguage,
        onSubtitlesEnabledChange = viewModel::setSubtitlesEnabled,
        onSelectSubtitleLanguage = viewModel::setPreferredSubtitleLanguage,
        onSubtitleFontScaleChange = viewModel::setSubtitleFontScale,
        onSubtitleBackgroundChange = viewModel::setSubtitleBackground,
        onAutoPlayNextChange = viewModel::setAutoPlayNextEpisode,
        onPostPlaybackRecommendationsChange = viewModel::setPostPlaybackRecommendations,
        onStartDestinationChange = viewModel::setStartDestination,
        onCatalogRegionChange = viewModel::setCatalogRegion,
        onDefaultPlaybackSpeedChange = viewModel::setDefaultPlaybackSpeed,
        onSeekIncrementSecondsChange = viewModel::setSeekIncrementSeconds,
        onRememberPlaybackPositionChange = viewModel::setRememberPlaybackPosition,
        onSkipIntroButtonEnabledChange = viewModel::setSkipIntroButtonEnabled,
        onAutoNextCountdownChange = viewModel::setAutoNextCountdownSeconds,
        onWifiOnlyHighQualityChange = viewModel::setWifiOnlyHighQuality,
        onWarnOnMobileDataChange = viewModel::setWarnOnMobileData,
        onSetPeliapiUrl = viewModel::setPeliapiBaseUrl,
        onCreateLibraryPairing = viewModel::createLibraryPairing, onJoinLibrary = viewModel::joinLibrary,
        onSyncLibrary = viewModel::syncLibrary, onUnlinkLibrary = viewModel::unlinkLibrary,
        onSaveProgramGuide = viewModel::saveProgramGuide, onRefreshProgramGuide = viewModel::refreshProgramGuide,
        onVerifyRealDebridToken = viewModel::verifyAndSaveRealDebridToken,
        onDisconnectRealDebrid = viewModel::disconnectRealDebrid,
        onHybridLiveTvChange = viewModel::setHybridLiveTvEnabled,
        onTestConnection = viewModel::testHavenConnection,
        onClearImageCache = viewModel::clearImageCache,
        onClearWatchHistory = viewModel::clearWatchHistory,
        onAddSource = viewModel::addSource,
        onAddRecommendedSource = viewModel::addRecommendedSource,
        onRefreshSource = viewModel::refreshSource,
        onRemoveSource = viewModel::removeSource,
        onConsumeMessage = viewModel::consumeMessage,
        onCheckAppUpdates = viewModel::checkForAppUpdates,
        onDownloadAppUpdate = viewModel::downloadAppUpdate,
        onClearAppUpdateDownloads = viewModel::clearDownloadedAppUpdates,
        onAppUpdateFeedback = viewModel::notifyUpdateMessage,
        modifier = modifier,
    )
}
