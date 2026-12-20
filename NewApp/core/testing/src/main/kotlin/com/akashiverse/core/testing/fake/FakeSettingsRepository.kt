package com.akashiverse.core.testing.fake

import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.TitlePlaybackOverride
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.ViewerProfile
import com.akashiverse.core.model.audioLanguageCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Preferencias en memoria. El PIN se compara en claro: solo existe para tests. */
class FakeSettingsRepository(
    exploreEnabled: Boolean = false,
    initialPin: String? = null,
    peliapiBaseUrl: String = "",
    initialPlayback: PlaybackPreferences? = null,
    initialTitleOverrides: Map<String, TitlePlaybackOverride> = emptyMap(),
) : SettingsRepository {
    private val publicMutex = Mutex()
    private val hasInitialPlayback = initialPlayback != null
    private var legacyPlaybackUpdated = false
    private val profiles = MutableStateFlow(listOf(ViewerProfile.Default))
    private val active = MutableStateFlow(ViewerProfile.Default)
    override val viewerProfiles: Flow<List<ViewerProfile>> = profiles
    override val activeProfile: Flow<ViewerProfile> = active
    override val currentProfileId: String get() = active.value.id
    override suspend fun createProfile(name: String) {
        publicMutex.withLock {
            val clean = ViewerProfile.cleanName(name)
            require(clean.isNotBlank() && profiles.value.size < ViewerProfile.MAX_PROFILES)
            require(profiles.value.none { it.name.equals(clean, true) })
            val profile = ViewerProfile("profile-${profiles.value.size}", clean)
            profiles.value += profile
            activateProfile(profile)
        }
    }
    override suspend fun selectProfile(id: String) {
        publicMutex.withLock {
            val profile = profiles.value.first { it.id == id }
            activateProfile(profile)
        }
    }
    override suspend fun renameActiveProfile(name: String) {
        publicMutex.withLock {
            val changed = active.value.copy(name = ViewerProfile.cleanName(name))
            profiles.value = profiles.value.map { if (it.id == changed.id) changed else it }
            active.value = changed
        }
    }

    private fun activateProfile(profile: ViewerProfile) {
        val settings = if (publicState.value != null) publicSettingsFor(profile.id) else null
        active.value = profile
        publicState.value = settings
    }

    private val explore = MutableStateFlow(exploreEnabled)
    private val baseUrl = MutableStateFlow(peliapiBaseUrl)
    private val playback = MutableStateFlow(initialPlayback ?: PlaybackPreferences())
    private val titleOverrides = MutableStateFlow(initialTitleOverrides)
    private data class PublicSettings(
        val profileId: String,
        val playback: PlaybackPreferences,
        val titles: Map<String, TitlePlaybackOverride>,
    )
    private val publicByProfile = mutableMapOf<String, PublicSettings>()
    private val publicState = MutableStateFlow<PublicSettings?>(null)

    private fun publicSettingsFor(owner: String): PublicSettings = publicByProfile.getOrPut(owner) {
        if (owner == ViewerProfile.DEFAULT_ID) {
            PublicSettings(owner, normalizePublic(if (hasInitialPlayback || legacyPlaybackUpdated) playback.value else publicDefaults()),
                titleOverrides.value.filterKeys(::isPublicMediaId).mapNotNull { (id, value) ->
                    normalizePublicTitle(value)?.let { id to it }
                }.toMap())
        } else PublicSettings(owner, publicDefaults(), emptyMap())
    }

    private fun observePublicSettings(): Flow<PublicSettings> = flow {
        publicMutex.withLock {
            if (publicState.value == null) publicState.value = publicSettingsFor(currentProfileId)
        }
        emitAll(publicState.filterNotNull())
    }
    private var pin: String? = initialPin
    private val recommendationHidden = MutableStateFlow<Set<String>>(emptySet())
    override val hiddenRecommendations: Flow<Set<String>> = recommendationHidden

    override suspend fun setRecommendationHidden(key: String, hidden: Boolean) {
        recommendationHidden.update { if (hidden) it + key else it - key }
    }

    override suspend fun restoreHiddenRecommendations() { recommendationHidden.value = emptySet() }

    val exploreChanges: MutableList<Boolean> = mutableListOf()
    val baseUrlChanges: MutableList<String> = mutableListOf()
    val titleOverrideChanges: MutableList<Pair<String, TitlePlaybackOverride?>> = mutableListOf()
    val publicTitleOverrideChanges: MutableList<Pair<String, TitlePlaybackOverride?>> = mutableListOf()

    override val exploreEnabled: Flow<Boolean> = explore

    override val playbackPreferences: Flow<PlaybackPreferences> = playback

    override val titlePlaybackOverrides: Flow<Map<String, TitlePlaybackOverride>> = titleOverrides

    override val publicPlaybackPreferences: Flow<PlaybackPreferences> = observePublicSettings().map { it.playback }
    override val publicTitlePlaybackOverrides: Flow<Map<String, TitlePlaybackOverride>> = observePublicSettings().map { it.titles }

    override suspend fun updatePublicPlaybackPreferences(transform: (PlaybackPreferences) -> PlaybackPreferences) {
        val owner = currentProfileId
        publicMutex.withLock {
            val current = publicSettingsFor(owner)
            val updated = current.copy(playback = normalizePublic(transform(current.playback)))
            publicByProfile[owner] = updated
            if (currentProfileId == owner) publicState.value = updated
        }
    }

    override suspend fun setPublicTitlePlaybackOverride(mediaId: String, titleOverride: TitlePlaybackOverride?) {
        if (!isPublicMediaId(mediaId)) return
        val owner = currentProfileId
        publicMutex.withLock {
            val current = publicSettingsFor(owner)
            val value = normalizePublicTitle(titleOverride)
            publicTitleOverrideChanges += mediaId to value
            val titles = if (value == null) current.titles - mediaId else current.titles + (mediaId to value)
            val updated = current.copy(titles = titles)
            publicByProfile[owner] = updated
            if (currentProfileId == owner) publicState.value = updated
        }
    }

    private fun publicDefaults() = PlaybackPreferences(preferredQuality = VideoQualityPreference.AUTO)
    private fun isPublicMediaId(id: String) = id.isNotBlank() && !id.trimStart().startsWith("explore:", ignoreCase = true)
    private fun language(value: String?): String? =
        if (value?.trim().equals("original", ignoreCase = true)) "original" else audioLanguageCode(value)
    private fun Float.finiteIn(min: Float, max: Float, fallback: Float) = if (isFinite()) coerceIn(min, max) else fallback

    // core:testing deliberately has no dependency on the production data codec.
    private fun normalizePublic(value: PlaybackPreferences) = value.copy(
        preferredAudioLanguage = language(value.preferredAudioLanguage),
        movieAudioLanguage = language(value.movieAudioLanguage),
        seriesAudioLanguage = language(value.seriesAudioLanguage),
        animeAudioLanguage = language(value.animeAudioLanguage),
        preferredSubtitleLanguage = audioLanguageCode(value.preferredSubtitleLanguage),
        audioLanguagePriorities = value.audioLanguagePriorities.mapValues { (_, codes) ->
            codes.mapNotNull(::language).distinct().take(5)
        }.filterValues { it.isNotEmpty() },
        effectiveAudioLanguages = emptyList(),
        strictQualityLimit = false,
        subtitleFontScale = value.subtitleFontScale.finiteIn(0.75f, 1.75f, 1f),
        subtitleOffsetMs = value.subtitleOffsetMs.coerceIn(-10_000, 10_000),
        defaultPlaybackSpeed = value.defaultPlaybackSpeed.finiteIn(0.5f, 2f, 1f),
        seekIncrementSeconds = value.seekIncrementSeconds.coerceIn(5, 30),
        autoNextCountdownSeconds = value.autoNextCountdownSeconds.coerceIn(3, 30),
        interfaceTextScale = value.interfaceTextScale.finiteIn(0.85f, 1.5f, 1f),
        controlsTimeoutSeconds = value.controlsTimeoutSeconds.coerceIn(0, 15),
    )

    private fun normalizePublicTitle(value: TitlePlaybackOverride?) = value?.copy(
        audioLanguage = language(value.audioLanguage),
        subtitleLanguage = audioLanguageCode(value.subtitleLanguage),
        subtitleFontScale = value.subtitleFontScale?.takeIf { it.isFinite() }?.coerceIn(0.75f, 1.75f),
        subtitleOffsetMs = value.subtitleOffsetMs?.coerceIn(-10_000, 10_000),
    )?.takeUnless { it.isEmpty }

    override val peliapiBaseUrl: Flow<String> = baseUrl

    override suspend fun setExploreEnabled(enabled: Boolean) {
        exploreChanges += enabled
        explore.value = enabled
    }

    override suspend fun updatePlaybackPreferences(
        transform: (PlaybackPreferences) -> PlaybackPreferences,
    ) {
        publicMutex.withLock {
            playback.value = transform(playback.value)
            legacyPlaybackUpdated = true
        }
    }

    override suspend fun setTitlePlaybackOverride(
        mediaId: String,
        titleOverride: TitlePlaybackOverride?,
    ) {
        publicMutex.withLock {
            titleOverrideChanges += mediaId to titleOverride
            titleOverrides.value = if (titleOverride == null || titleOverride.isEmpty) {
                titleOverrides.value - mediaId
            } else {
                titleOverrides.value + (mediaId to titleOverride)
            }
        }
    }

    override suspend fun setPeliapiBaseUrl(url: String?) {
        val normalized = url?.trim().orEmpty()
        baseUrlChanges += normalized
        baseUrl.value = normalized
    }

    override suspend fun hasPin(): Boolean = pin != null

    override suspend fun setPin(pin: String?) {
        this.pin = pin?.takeIf { it.isNotBlank() }
    }

    override suspend fun verifyPin(pin: String): Boolean = this.pin?.let { it == pin } ?: false
}
