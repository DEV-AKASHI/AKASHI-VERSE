package com.akashiverse.feature.settings.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.akashiverse.core.domain.repository.AppUpdateRepository
import com.akashiverse.core.domain.repository.IptvRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.ApiUrlPolicy
import com.akashiverse.core.model.AppUpdateState
import com.akashiverse.core.model.CatalogRegionPreference
import com.akashiverse.core.model.PlaylistSource
import com.akashiverse.core.model.PlaylistSourceKind
import com.akashiverse.core.model.RecommendedPlaylists
import com.akashiverse.core.model.StartDestinationPreference
import com.akashiverse.core.model.SubtitleBackgroundStyle
import com.akashiverse.core.model.VideoQualityPreference
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.PlaybackSettingsSection
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.resetSection
import com.akashiverse.core.network.PlaybackConnectionMonitor
import com.akashiverse.feature.settings.ApiConnectionProbe
import com.akashiverse.feature.settings.RealDebridVerifyResult
import com.akashiverse.core.model.ViewerProfile

/**
 * Ajustes: fuentes M3U, URL de `peliapi` y «Explorar».
 *
 * Activar Explorar exige el PIN cuando existe; el PIN se escribe en
 * `SettingsRepository`, que lo guarda con hash y nunca lo devuelve. La URL base se
 * guarda en el mismo repositorio y `ProviderBootstrap` vuelve a registrar el
 * proveedor en caliente, sin recompilar ni reiniciar.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val iptvRepository: IptvRepository,
    private val libraryRepository: LibraryRepository? = null,
    @ApplicationContext private val appContext: Context? = null,
    private val connectionMonitor: PlaybackConnectionMonitor? = null,
    private val appUpdateRepository: AppUpdateRepository? = null,
    private val programGuideRepository: com.akashiverse.core.domain.repository.ProgramGuideRepository? = null,
    private val librarySyncRepository: com.akashiverse.core.domain.repository.LibrarySyncRepository? = null,
) : ViewModel() {

    constructor(
        settingsRepository: SettingsRepository,
        iptvRepository: IptvRepository,
    ) : this(settingsRepository, iptvRepository, null, null, null, null)

    private val localUi = MutableStateFlow(
        LocalUi(
            appVersionName = appUpdateRepository?.currentVersionName.orEmpty(),
            appVersionCode = appUpdateRepository?.currentVersionCode ?: 0,
            githubUpdatesRepo = appUpdateRepository?.githubRepository.orEmpty(),
            appUpdateState = appUpdateRepository?.state?.value ?: AppUpdateState.Idle,
        ),
    )
    private val connectionProbe = ApiConnectionProbe()
    private var connectionJob: Job? = null
    private var connectionRequestId = 0L

    init {
        viewModelScope.launch {
            combine(settingsRepository.peliapiBaseUrl, settingsRepository.activeProfile) { url, profile ->
                url to profile.id
            }.distinctUntilChanged().drop(1).collect { invalidateConnection() }
        }
        connectionMonitor?.let { monitor ->
            viewModelScope.launch {
                monitor.status.collect { status -> localUi.update { it.copy(networkLabel = status.label) } }
            }
            viewModelScope.launch {
                monitor.lastPlaybackIssues.collect { issues ->
                    localUi.update { it.copy(lastPlaybackIssues = issues) }
                }
            }
        }
        appUpdateRepository?.let { updater ->
            viewModelScope.launch {
                updater.state.collect { updateState ->
                    localUi.update { it.copy(appUpdateState = updateState) }
                }
            }
        }
    }

    init {
        viewModelScope.launch { settingsRepository.viewerProfiles.collect { profiles -> localUi.update { it.copy(profiles = profiles) } } }
        viewModelScope.launch { settingsRepository.activeProfile.collect { profile -> localUi.update { it.copy(profile = profile) } } }
        viewModelScope.launch { settingsRepository.realDebridToken.collect { token -> localUi.update { it.copy(realDebridConfigured = token.isNotBlank()) } } }
        viewModelScope.launch { settingsRepository.realDebridStatusLabel.collect { label -> localUi.update { it.copy(realDebridStatusLabel = label) } } }
        viewModelScope.launch { settingsRepository.hybridLiveTvEnabled.collect { enabled -> localUi.update { it.copy(hybridLiveTvEnabled = enabled) } } }
    }

    init { programGuideRepository?.let { repo -> viewModelScope.launch {
        repo.state.collect { guide -> localUi.update { it.copy(programGuide = guide) } }
    } } }
    fun saveProgramGuide(url: String) { viewModelScope.launch {
        try { programGuideRepository?.configure(url) }
        catch (error: IllegalArgumentException) { localUi.update { it.copy(message = error.message) } }
    } }
    fun refreshProgramGuide() { viewModelScope.launch { programGuideRepository?.refresh(force = true) } }

    init { librarySyncRepository?.let { repo -> viewModelScope.launch {
        repo.state.collect { sync -> localUi.update { it.copy(librarySync = sync) } }
    } } }
    fun createLibraryPairing() { viewModelScope.launch { librarySyncRepository?.createPairing() } }
    fun joinLibrary(code: String) { viewModelScope.launch { librarySyncRepository?.join(code) } }
    fun syncLibrary() { viewModelScope.launch { librarySyncRepository?.synchronize() } }
    fun unlinkLibrary() { viewModelScope.launch { librarySyncRepository?.unlink() } }

    fun selectProfile(id: String) { viewModelScope.launch {
        settingsRepository.selectProfile(id)
        localUi.update { it.copy(message = "Perfil cambiado. Tu biblioteca y progreso ya están actualizados.") }
    } }

    fun createProfile(name: String) = changeProfile { settingsRepository.createProfile(name) }
    fun renameProfile(name: String) = changeProfile { settingsRepository.renameActiveProfile(name) }

    private fun changeProfile(action: suspend () -> Unit) { viewModelScope.launch {
        try { action(); localUi.update { it.copy(message = "Perfil guardado") } }
        catch (error: IllegalArgumentException) { localUi.update { it.copy(message = error.message ?: "Revisa el nombre del perfil") } }
    } }

    fun updatePreferences(transform: (PlaybackPreferences) -> PlaybackPreferences) {
        viewModelScope.launch { settingsRepository.updatePublicPlaybackPreferences(transform) }
    }

    fun resetSection(section: PlaybackSettingsSection) {
        updatePreferences { it.resetSection(section) }
    }

    fun resetPlaybackPreferences() { viewModelScope.launch {
        settingsRepository.updatePublicPlaybackPreferences { PlaybackPreferences(preferredQuality = VideoQualityPreference.AUTO) }
        localUi.update { it.copy(message = "Ajustes generales restablecidos. Se conservan los ajustes guardados por título.") }
    } }

    init {
        viewModelScope.launch {
            val sizeLabel = withContext(Dispatchers.IO) { computeCacheSizeLabel() }
            localUi.update { it.copy(cacheSizeLabel = sizeLabel) }
        }
    }

    val state: StateFlow<SettingsUiState> = combine(
        settingsRepository.exploreEnabled,
        settingsRepository.peliapiBaseUrl,
        settingsRepository.publicPlaybackPreferences,
        iptvRepository.observeSources(),
        localUi,
    ) { exploreEnabled, baseUrl, playback, sources, pin ->
        SettingsUiState(
            isLoading = false,
            exploreEnabled = exploreEnabled,
            pinConfigured = pin.configured,
            pinPromptVisible = pin.promptVisible,
            pinError = pin.error,
            playback = playback,
            profiles = pin.profiles,
            activeProfile = pin.profile,
            peliapiBaseUrl = baseUrl,
            connectionStatus = pin.connectionStatus,
            networkLabel = pin.networkLabel,
            connectionCheckedAtMs = pin.connectionCheckedAtMs,
            lastPlaybackIssue = pin.lastPlaybackIssues[pin.profile.id],
            isTestingConnection = pin.isTestingConnection,
            cacheSizeLabel = pin.cacheSizeLabel,
            sources = sources,
            message = pin.message,
            appVersionName = pin.appVersionName,
            appVersionCode = pin.appVersionCode,
            githubUpdatesRepo = pin.githubUpdatesRepo,
            appUpdateState = pin.appUpdateState,
            programGuide = pin.programGuide,
            librarySync = pin.librarySync,
            realDebridConfigured = pin.realDebridConfigured,
            realDebridStatusLabel = pin.realDebridStatusLabel,
            isVerifyingRealDebrid = pin.isVerifyingRealDebrid,
            hybridLiveTvEnabled = pin.hybridLiveTvEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = SettingsUiState(),
    )

    init {
        viewModelScope.launch {
            localUi.update { it.copy(configured = settingsRepository.hasPin()) }
        }
    }

    /** Activar «Explorar» sin PIN lo habilita; con PIN configurado abre el diálogo. */
    fun setExploreEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                settingsRepository.setExploreEnabled(false)
                localUi.update { it.copy(promptVisible = false, error = null) }
                return@launch
            }
            if (!settingsRepository.hasPin()) {
                settingsRepository.setExploreEnabled(true)
                return@launch
            }
            localUi.update { it.copy(promptVisible = true, error = null) }
        }
    }

    fun submitPin(pin: String) {
        viewModelScope.launch {
            if (!PIN_REGEX.matches(pin)) {
                localUi.update { it.copy(error = PIN_FORMAT_ERROR) }
                return@launch
            }
            if (settingsRepository.verifyPin(pin)) {
                settingsRepository.setExploreEnabled(true)
                localUi.update { it.copy(promptVisible = false, error = null) }
            } else {
                localUi.update { it.copy(error = PIN_INVALID_ERROR) }
            }
        }
    }

    fun cancelPinPrompt() {
        localUi.update { it.copy(promptVisible = false, error = null) }
    }

    /** `null` o vacío elimina el PIN; con PIN configurado «Explorar» seguirá protegido. */
    fun configurePin(pin: String?) {
        val normalized = pin?.trim().orEmpty()
        if (normalized.isNotEmpty() && !PIN_REGEX.matches(normalized)) {
            localUi.update { it.copy(error = PIN_FORMAT_ERROR) }
            return
        }
        viewModelScope.launch {
            settingsRepository.setPin(normalized.ifEmpty { null })
            val configured = settingsRepository.hasPin()
            localUi.update {
                it.copy(
                    configured = configured,
                    promptVisible = it.promptVisible && configured,
                    error = null,
                    message = if (configured) PIN_SAVED_MESSAGE else PIN_REMOVED_MESSAGE,
                )
            }
        }
    }

    fun setPreferredQuality(quality: VideoQualityPreference) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(preferredQuality = quality) }
        }
    }

    fun setPreferredAudioLanguage(language: String?) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(preferredAudioLanguage = language) }
        }
    }

    fun setMovieAudioLanguage(language: String?) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(movieAudioLanguage = language, audioLanguagePriorities = it.audioLanguagePriorities - MediaType.MOVIE) }
        }
    }

    fun setSeriesAudioLanguage(language: String?) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(seriesAudioLanguage = language, audioLanguagePriorities = it.audioLanguagePriorities - MediaType.SERIES) }
        }
    }

    fun setAnimeAudioLanguage(language: String?) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(animeAudioLanguage = language, audioLanguagePriorities = it.audioLanguagePriorities - MediaType.ANIME) }
        }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(subtitlesEnabled = enabled) }
        }
    }

    fun setSubtitleFontScale(scale: Float) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(subtitleFontScale = scale) }
        }
    }

    fun setAutoPlayNextEpisode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(autoPlayNextEpisode = enabled) }
        }
    }

    fun setPostPlaybackRecommendations(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(postPlaybackRecommendations = enabled) }
        }
    }

    fun setPreferredSubtitleLanguage(language: String?) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(preferredSubtitleLanguage = language) }
        }
    }

    fun setSubtitleBackground(style: SubtitleBackgroundStyle) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(subtitleBackground = style) }
        }
    }

    fun setWifiOnlyHighQuality(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(wifiOnlyHighQuality = enabled) }
        }
    }

    fun setWarnOnMobileData(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(warnOnMobileData = enabled) }
        }
    }

    fun setStartDestination(destination: StartDestinationPreference) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(startDestination = destination) }
        }
    }

    fun setCatalogRegion(region: CatalogRegionPreference) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(catalogRegion = region) }
        }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(defaultPlaybackSpeed = speed) }
        }
    }

    fun setSeekIncrementSeconds(seconds: Int) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(seekIncrementSeconds = seconds) }
        }
    }

    fun setRememberPlaybackPosition(remember: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(rememberPlaybackPosition = remember) }
        }
    }

    fun setSkipIntroButtonEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences { it.copy(skipIntroButtonEnabled = enabled) }
        }
    }

    fun setAutoNextCountdownSeconds(seconds: Int) {
        viewModelScope.launch {
            settingsRepository.updatePublicPlaybackPreferences {
                it.copy(autoNextCountdownSeconds = seconds.coerceIn(3, 30))
            }
        }
    }

    fun testHavenConnection() {
        invalidateConnection()
        val requestId = connectionRequestId
        connectionJob = viewModelScope.launch {
            val baseUrl = settingsRepository.peliapiBaseUrl.first()
            val profileId = settingsRepository.currentProfileId
            localUi.update { it.copy(isTestingConnection = true, connectionStatus = "Probando API configurada...") }
            val result = connectionProbe.check(baseUrl)
            if (requestId == connectionRequestId &&
                settingsRepository.currentProfileId == profileId &&
                settingsRepository.peliapiBaseUrl.first() == baseUrl
            ) {
                localUi.update {
                    it.copy(
                        isTestingConnection = false,
                        connectionStatus = result,
                        connectionCheckedAtMs = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    private fun invalidateConnection() {
        connectionRequestId++
        connectionJob?.cancel()
        connectionJob = null
        localUi.update {
            it.copy(isTestingConnection = false, connectionStatus = null, connectionCheckedAtMs = null)
        }
    }

    fun clearImageCache() {
        viewModelScope.launch {
            val updatedSize = withContext(Dispatchers.IO) {
                appContext?.cacheDir?.let { dir ->
                    File(dir, "image_cache").deleteRecursively()
                }
                computeCacheSizeLabel()
            }
            localUi.update {
                it.copy(
                    cacheSizeLabel = updatedSize,
                    message = "Caché de imágenes liberada",
                )
            }
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            libraryRepository?.clearHistory()
            localUi.update { it.copy(message = "Historial de reproducción eliminado") }
        }
    }

    private fun computeCacheSizeLabel(): String {
        val dir = appContext?.cacheDir ?: return "0 MB"
        val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }

    /**
     * Cambia la URL base de `peliapi`. Vacío restaura el default del build (`debug`
     * apunta a `NewApp/.env` o `http://10.0.2.2:5555`). Solo se aceptan esquemas http/https.
     */
    fun setPeliapiBaseUrl(url: String) {
        val normalized = ApiUrlPolicy.normalize(url)
        if (normalized.isNotEmpty() && !ApiUrlPolicy.isValidHttpUrl(normalized)) {
            localUi.update { it.copy(message = PELIAPI_URL_INVALID) }
            return
        }
        viewModelScope.launch {
            settingsRepository.setPeliapiBaseUrl(normalized.ifEmpty { null })
            localUi.update {
                it.copy(
                    message = if (normalized.isEmpty()) PELIAPI_URL_CLEARED else PELIAPI_URL_SAVED,
                )
            }
        }
    }

    /**
     * Agrega una lista del catálogo público y la descarga al momento.
     *
     * El usuario decide cuándo importar; nada se agrega en segundo plano. El id de la
     * lista es estable, así que repetir la acción actualiza la misma fuente.
     */
    fun addRecommendedSource(recommendedId: String) {
        val recommended = RecommendedPlaylists.byId(recommendedId) ?: return
        viewModelScope.launch {
            val source = recommended.toPlaylistSource()
            iptvRepository.addSource(source)
            val message = iptvRepository.refresh(source.id).fold(
                onSuccess = { count -> "«${source.name}» agregada: $count canales" },
                onFailure = { error -> error.message ?: REFRESH_ERROR },
            )
            localUi.update { it.copy(message = message) }
        }
    }

    fun addSource(name: String, url: String) {
        val normalizedName = name.trim()
        val normalizedUrl = url.trim()
        when {
            normalizedName.isEmpty() || normalizedUrl.isEmpty() -> {
                localUi.update { it.copy(message = SOURCE_REQUIRED) }
                return
            }
            !normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://") -> {
                localUi.update { it.copy(message = SOURCE_URL_INVALID) }
                return
            }
        }
        viewModelScope.launch {
            val source = PlaylistSource(
                id = "m3u:${normalizedUrl.hashCode().toUInt().toString(16)}",
                name = normalizedName,
                kind = PlaylistSourceKind.REMOTE_URL,
                url = normalizedUrl,
            )
            iptvRepository.addSource(source)
            val message = iptvRepository.refresh(source.id).fold(
                onSuccess = { count -> sourceAddedMessage(count) },
                onFailure = { error -> error.message ?: REFRESH_ERROR },
            )
            localUi.update { it.copy(message = message) }
        }
    }

    fun removeSource(sourceId: String) {
        viewModelScope.launch { iptvRepository.removeSource(sourceId) }
    }

    fun refreshSource(sourceId: String) {
        viewModelScope.launch {
            val message = iptvRepository.refresh(sourceId).fold(
                onSuccess = { count -> sourceRefreshedMessage(count) },
                onFailure = { error -> error.message ?: REFRESH_ERROR },
            )
            localUi.update { it.copy(message = message) }
        }
    }

    fun checkForAppUpdates() {
        val updater = appUpdateRepository ?: return
        viewModelScope.launch {
            updater.checkForUpdates(force = true)
        }
    }

    fun downloadAppUpdate() {
        val updater = appUpdateRepository ?: return
        val release = when (val current = updater.state.value) {
            is AppUpdateState.Available -> current.release
            is AppUpdateState.Error -> current.release
            else -> null
        } ?: return
        viewModelScope.launch {
            updater.downloadUpdate(release)
        }
    }

    fun clearDownloadedAppUpdates() {
        val updater = appUpdateRepository ?: return
        updater.clearDownloadedUpdates()
        localUi.update { it.copy(message = "Descargas de actualización eliminadas") }
    }

    fun verifyAndSaveRealDebridToken(rawToken: String) {
        val clean = rawToken.trim()
        if (clean.isEmpty()) {
            localUi.update { it.copy(message = "Pega tu token API de Real-Debrid para verificarlo.") }
            return
        }
        viewModelScope.launch {
            localUi.update { it.copy(isVerifyingRealDebrid = true, message = null) }
            val baseUrl = settingsRepository.peliapiBaseUrl.first()
            when (val result = connectionProbe.verifyRealDebrid(baseUrl, clean)) {
                is RealDebridVerifyResult.Verified -> {
                    settingsRepository.setRealDebridToken(clean)
                    settingsRepository.setRealDebridStatusLabel(result.statusLabel)
                    localUi.update {
                        it.copy(
                            isVerifyingRealDebrid = false,
                            realDebridConfigured = true,
                            realDebridStatusLabel = result.statusLabel,
                            message = result.message,
                        )
                    }
                }
                is RealDebridVerifyResult.Failed -> {
                    localUi.update {
                        it.copy(
                            isVerifyingRealDebrid = false,
                            message = result.message,
                        )
                    }
                }
            }
        }
    }

    fun disconnectRealDebrid() {
        viewModelScope.launch {
            settingsRepository.setRealDebridToken(null)
            settingsRepository.setRealDebridStatusLabel(null)
            localUi.update {
                it.copy(
                    realDebridConfigured = false,
                    realDebridStatusLabel = null,
                    message = "Real-Debrid desconectado de este dispositivo.",
                )
            }
        }
    }

    fun setHybridLiveTvEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHybridLiveTvEnabled(enabled)
            localUi.update {
                it.copy(
                    hybridLiveTvEnabled = enabled,
                    message = if (enabled) {
                        "Canales híbridos activados en TV en vivo (ESPN, DAZN y deportes)."
                    } else {
                        "Canales híbridos desactivados: solo señales nativas directas."
                    },
                )
            }
        }
    }

    fun notifyUpdateMessage(message: String) {
        localUi.update { it.copy(message = message) }
    }

    fun consumeMessage() {
        localUi.update { it.copy(message = null) }
    }

    private fun sourceAddedMessage(count: Int): String = "Fuente agregada: $count canales"

    private fun sourceRefreshedMessage(count: Int): String = "Fuente actualizada: $count canales"

    private data class LocalUi(
        val profiles: List<ViewerProfile> = listOf(ViewerProfile.Default),
        val profile: ViewerProfile = ViewerProfile.Default,
        val configured: Boolean = false,
        val promptVisible: Boolean = false,
        val error: String? = null,
        val message: String? = null,
        val connectionStatus: String? = null,
        val networkLabel: String = "Red no disponible",
        val connectionCheckedAtMs: Long? = null,
        val lastPlaybackIssues: Map<String, String> = emptyMap(),
        val isTestingConnection: Boolean = false,
        val cacheSizeLabel: String = "0 MB",
        val appVersionName: String = "",
        val appVersionCode: Int = 0,
        val githubUpdatesRepo: String = "",
        val appUpdateState: AppUpdateState = AppUpdateState.Idle,
        val programGuide: com.akashiverse.core.model.ProgramGuideState = com.akashiverse.core.model.ProgramGuideState(),
        val librarySync: com.akashiverse.core.model.LibrarySyncState = com.akashiverse.core.model.LibrarySyncState(),
        val realDebridConfigured: Boolean = false,
        val realDebridStatusLabel: String? = null,
        val isVerifyingRealDebrid: Boolean = false,
        val hybridLiveTvEnabled: Boolean = true,
    )

    private companion object {
        val PIN_REGEX = Regex("\\d{4,6}")
        val URL_REGEX = Regex("^https?://\\S+$")

        const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        const val PIN_FORMAT_ERROR = "El PIN debe tener entre 4 y 6 dígitos"
        const val PIN_INVALID_ERROR = "PIN incorrecto"
        const val PIN_SAVED_MESSAGE = "PIN guardado"
        const val PIN_REMOVED_MESSAGE = "PIN eliminado"
        const val PELIAPI_URL_SAVED = "URL de Haven API guardada"
        const val PELIAPI_URL_CLEARED = "URL restaurada al valor por defecto"
        const val PELIAPI_URL_INVALID = "La URL debe empezar por http:// o https://"
        const val SOURCE_REQUIRED = "Nombre y URL son obligatorios"
        const val SOURCE_URL_INVALID = "La URL debe empezar por http:// o https://"
        const val REFRESH_ERROR = "No se pudo refrescar la fuente"
    }
}
