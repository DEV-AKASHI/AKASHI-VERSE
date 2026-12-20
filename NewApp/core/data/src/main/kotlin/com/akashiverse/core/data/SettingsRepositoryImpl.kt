package com.akashiverse.core.data

import android.content.Context
import android.content.SharedPreferences
import com.akashiverse.core.data.BuildConfig
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.ApiUrlPolicy
import com.akashiverse.core.model.CatalogRegionPreference
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.StartDestinationPreference
import com.akashiverse.core.model.SubtitleBackgroundStyle
import com.akashiverse.core.model.TitlePlaybackOverride
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.ViewerProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/** Preferencias almacenadas en SharedPreferences. El PIN se guarda solo como salt + hash SHA-256. */
@Singleton
class SettingsRepositoryImpl internal constructor(
    private val preferences: SharedPreferences,
    private val defaultPeliapiUrl: String = DEFAULT_PELIAPI_URL,
    private val secretVault: LibrarySyncVault? = null,
) : SettingsRepository {

    @Inject constructor(@ApplicationContext context: Context) :
        this(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
            DEFAULT_PELIAPI_URL,
            createSecretVault(context),
        )

    private val publicSettingsMutex = Mutex()
    private var accountOwner: String? = preferences.getString("viewer.account", null)
    override val accountOwnerId: String? get() = accountOwner
    private fun profilesKey() = accountOwner?.let { "viewer.account.$it.profiles" } ?: "viewer.profiles"
    private fun activeKey() = accountOwner?.let { "viewer.account.$it.active" } ?: "viewer.active"
    private val profilesState = MutableStateFlow(readProfiles())
    private val activeProfileState = MutableStateFlow(profilesState.value.firstOrNull {
        it.id == preferences.getString(activeKey(), ViewerProfile.DEFAULT_ID)
    } ?: ViewerProfile.Default)
    override val viewerProfiles: Flow<List<ViewerProfile>> = profilesState
    override val activeProfile: Flow<ViewerProfile> = activeProfileState
    override val currentProfileId: String get() = activeProfileState.value.id

    private fun readRecentChannels(profileId: String): List<String> =
        preferences.getString("public.recentChannels.$profileId", "").orEmpty().split('\n').filter { it.isNotBlank() }.take(12)
    private val recentChannelsState = MutableStateFlow(readRecentChannels(currentProfileId))
    override val recentChannels: Flow<List<String>> = recentChannelsState
    override suspend fun rememberChannel(channelId: String) = publicSettingsMutex.withLock {
        if (channelId.isBlank() || channelId.length > 512 || channelId.contains('\n')) return@withLock
        val profileId = currentProfileId
        val updated = (listOf(channelId) + readRecentChannels(profileId)).distinct().take(12)
        preferences.edit().putString("public.recentChannels.$profileId", updated.joinToString("\n")).apply()
        recentChannelsState.value = updated
    }

    private fun readProfiles(): List<ViewerProfile> {
        val records = preferences.getStringSet(profilesKey(), emptySet()).orEmpty().mapNotNull { record ->
            runCatching {
                val parts = record.split('|', limit = 3)
                val name = String(java.util.Base64.getDecoder().decode(parts[1]), Charsets.UTF_8)
                ViewerProfile(parts[0], ViewerProfile.cleanName(name), com.akashiverse.core.model.ProfileAvatar.safeId(parts.getOrNull(2))).takeIf {
                    it.id.matches(Regex("[a-zA-Z0-9_-]{1,64}")) && it.name.isNotBlank()
                }
            }.getOrNull()
        }.distinctBy { it.id }.take(ViewerProfile.MAX_PROFILES)
        val order = preferences.getString(profilesKey() + ".order", "").orEmpty().split('|')
        val sorted = records.sortedBy { order.indexOf(it.id).takeIf { pos -> pos >= 0 } ?: Int.MAX_VALUE }
        if (accountOwner != null) return sorted
        return (listOf(records.firstOrNull { it.id == ViewerProfile.DEFAULT_ID } ?: ViewerProfile.Default) +
            sorted.filter { it.id != ViewerProfile.DEFAULT_ID }).take(ViewerProfile.MAX_PROFILES)
    }

    private fun storeProfiles(profiles: List<ViewerProfile>) {
        preferences.edit().putStringSet(profilesKey(), profiles.map {
            it.id + "|" + java.util.Base64.getEncoder().encodeToString(it.name.toByteArray(Charsets.UTF_8)) + "|" + it.avatarId
        }.toSet()).putString(profilesKey() + ".order", profiles.joinToString("|") { it.id }).apply()
        profilesState.value = profiles
    }

    override suspend fun createProfile(name: String) {
        publicSettingsMutex.withLock {
            check(accountOwner == null) { "Administra los perfiles desde tu cuenta" }
            val clean = ViewerProfile.cleanName(name)
            require(clean.isNotBlank()) { "Escribe un nombre para el perfil" }
            require(profilesState.value.size < ViewerProfile.MAX_PROFILES) { "Puedes tener hasta 5 perfiles" }
            require(profilesState.value.none { it.name.equals(clean, true) }) { "Ya existe un perfil con ese nombre" }
            val profile = ViewerProfile(java.util.UUID.randomUUID().toString(), clean)
            storeProfiles(profilesState.value + profile)
            activateProfile(profile)
        }
    }

    override suspend fun renameActiveProfile(name: String) {
        publicSettingsMutex.withLock {
            check(accountOwner == null) { "Administra los perfiles desde tu cuenta" }
            val clean = ViewerProfile.cleanName(name)
            require(clean.isNotBlank()) { "Escribe un nombre para el perfil" }
            require(profilesState.value.none { it.id != currentProfileId && it.name.equals(clean, true) }) { "Ya existe un perfil con ese nombre" }
            val profile = activeProfileState.value.copy(name = clean)
            storeProfiles(profilesState.value.map { if (it.id == profile.id) profile else it })
            activeProfileState.value = profile
        }
    }

    override suspend fun selectProfile(id: String) {
        publicSettingsMutex.withLock {
            val profile = profilesState.value.firstOrNull { it.id == id } ?: return
            activateProfile(profile)
        }
    }

    override suspend fun updateLocalProfile(id: String, name: String, avatarId: String) = publicSettingsMutex.withLock {
        check(accountOwner == null) { "Administra los perfiles desde tu cuenta" }
        val clean = ViewerProfile.cleanName(name)
        require(clean.isNotBlank()) { "Escribe un nombre para el perfil" }
        require(profilesState.value.none { it.id != id && it.name.equals(clean, true) }) { "Ya existe un perfil con ese nombre" }
        val old = requireNotNull(profilesState.value.firstOrNull { it.id == id })
        val updated = old.copy(name = clean, avatarId = com.akashiverse.core.model.ProfileAvatar.safeId(avatarId))
        storeProfiles(profilesState.value.map { if (it.id == id) updated else it })
        if (currentProfileId == id) activeProfileState.value = updated
    }

    override suspend fun deleteLocalProfile(id: String) = publicSettingsMutex.withLock {
        check(accountOwner == null)
        require(id != ViewerProfile.DEFAULT_ID) { "El perfil principal conserva tu biblioteca original" }
        val remaining = profilesState.value.filterNot { it.id == id }
        require(remaining.isNotEmpty())
        storeProfiles(remaining)
        if (currentProfileId == id) activateProfile(remaining.first())
        val keys = preferences.all.keys.filter { it.startsWith("public_title_playback:$id:") } +
            listOf(publicPreferencesKey(id), publicInitializedKey(id), "public.recentChannels.$id")
        preferences.edit().also { edit -> keys.forEach(edit::remove) }.apply()
    }

    override suspend fun useAccountProfiles(ownerId: String?, profiles: List<ViewerProfile>) = publicSettingsMutex.withLock {
        if (ownerId != null) {
            val uuid = Regex("[0-9a-fA-F-]{36}")
            require(uuid.matches(ownerId) && profiles.size in 1..ViewerProfile.MAX_PROFILES)
            require(profiles.map { it.id }.distinct().size == profiles.size)
            require(profiles.all { uuid.matches(it.id) && it.name.isNotBlank() })
        }
        val previousId = currentProfileId
        val previousOwner = accountOwner
        accountOwner = ownerId
        val incoming = if (ownerId == null) readProfiles() else profiles.map {
            it.copy(name = ViewerProfile.cleanName(it.name), avatarId = com.akashiverse.core.model.ProfileAvatar.safeId(it.avatarId))
        }
        val selectedId = if (previousOwner == ownerId) previousId else preferences.getString(activeKey(), null)
        val selected = incoming.firstOrNull { it.id == selectedId } ?: incoming.first()
        val edit = preferences.edit()
        if (ownerId == null) edit.remove("viewer.account") else edit.putString("viewer.account", ownerId)
        edit.putStringSet(profilesKey(), incoming.map {
            it.id + "|" + java.util.Base64.getEncoder().encodeToString(it.name.toByteArray(Charsets.UTF_8)) + "|" + it.avatarId
        }.toSet()).putString(profilesKey() + ".order", incoming.joinToString("|") { it.id }).putString(activeKey(), selected.id)
        check(edit.commit())
        profilesState.value = incoming
        activateProfile(selected)
    }

    private fun activateProfile(profile: ViewerProfile) {
        val settings = if (publicSettingsState.value != null) readPublicSettings(profile.id) else null
        preferences.edit().putString(activeKey(), profile.id).apply()
        activeProfileState.value = profile
        recentChannelsState.value = readRecentChannels(currentProfileId)
        publicSettingsState.value = settings
    }

    private val exploreState = MutableStateFlow(preferences.getBoolean(KEY_EXPLORE, false))
    private val baseUrlState = MutableStateFlow(preferences.getString(KEY_PELIAPI_URL, null))
    private val lastAppliedDefaultUrlState = MutableStateFlow(preferences.getString(KEY_PELIAPI_LAST_DEFAULT, null))
    private val playbackState = MutableStateFlow(readPlaybackPreferences())
    private val titleOverridesState = MutableStateFlow(readTitleOverrides())
    private data class PublicSettings(
        val profileId: String,
        val playback: PlaybackPreferences,
        val titles: Map<String, TitlePlaybackOverride>,
    )
    private val publicSettingsState = MutableStateFlow<PublicSettings?>(null)

    private fun observePublicSettings(): Flow<PublicSettings> = flow {
        publicSettingsMutex.withLock {
            if (publicSettingsState.value == null) publicSettingsState.value = readPublicSettings(currentProfileId)
        }
        emitAll(publicSettingsState.filterNotNull())
    }

    override val publicPlaybackPreferences: Flow<PlaybackPreferences> = observePublicSettings().map { it.playback }
    override val publicTitlePlaybackOverrides: Flow<Map<String, TitlePlaybackOverride>> = observePublicSettings().map { it.titles }

    private fun publicPreferencesKey(owner: String) = "public_playback:$owner:preferences"
    private fun publicTitlesPrefix(owner: String) = "public_title_playback:$owner:"
    private fun publicInitializedKey(owner: String) = "public_playback:$owner:initialized"

    private fun readPublicSettings(owner: String): PublicSettings {
        val stored = preferences.all
        val titlePrefix = publicTitlesPrefix(owner)
        if (stored[publicInitializedKey(owner)] != true) {
            val playback = if (owner == ViewerProfile.DEFAULT_ID) {
                PublicPlaybackPreferencesCodec.normalize(readPlaybackPreferences())
            } else PublicPlaybackPreferencesCodec.defaults
            val titles = if (owner == ViewerProfile.DEFAULT_ID) {
                readTitleOverrides().filterKeys(PublicPlaybackPreferencesCodec::isPublicMediaId)
                    .mapNotNull { (id, value) -> PublicPlaybackPreferencesCodec.normalizeTitle(value)?.let { id to it } }.toMap()
            } else emptyMap()
            // One edit makes the migration marker and its snapshot inseparable. Legacy keys are never changed.
            val editor = preferences.edit()
                .putString(publicPreferencesKey(owner), PublicPlaybackPreferencesCodec.encode(playback))
                .putBoolean(publicInitializedKey(owner), true)
            titles.forEach { (id, value) -> editor.putString(titlePrefix + id, value.encode()) }
            editor.apply()
            return PublicSettings(owner, playback, titles)
        }
        val titles = stored.entries.mapNotNull { (key, raw) ->
            if (!key.startsWith(titlePrefix)) return@mapNotNull null
            val id = key.removePrefix(titlePrefix)
            if (!PublicPlaybackPreferencesCodec.isPublicMediaId(id)) return@mapNotNull null
            PublicPlaybackPreferencesCodec.normalizeTitle(TitlePlaybackOverride.decode(raw as? String))?.let { id to it }
        }.toMap()
        return PublicSettings(owner, PublicPlaybackPreferencesCodec.decode(stored[publicPreferencesKey(owner)] as? String), titles)
    }

    override suspend fun updatePublicPlaybackPreferences(transform: (PlaybackPreferences) -> PlaybackPreferences) {
        // Capture before suspension: a queued update still belongs to the profile that initiated it.
        val owner = currentProfileId
        publicSettingsMutex.withLock {
            val current = readPublicSettings(owner)
            val updated = PublicPlaybackPreferencesCodec.normalize(transform(current.playback))
            preferences.edit().putString(publicPreferencesKey(owner), PublicPlaybackPreferencesCodec.encode(updated)).apply()
            if (currentProfileId == owner) publicSettingsState.value = current.copy(playback = updated)
        }
    }

    override suspend fun setPublicTitlePlaybackOverride(mediaId: String, titleOverride: TitlePlaybackOverride?) {
        if (!PublicPlaybackPreferencesCodec.isPublicMediaId(mediaId)) return
        val owner = currentProfileId
        publicSettingsMutex.withLock {
            val current = readPublicSettings(owner)
            val updated = PublicPlaybackPreferencesCodec.normalizeTitle(titleOverride)
            val editor = preferences.edit()
            val key = publicTitlesPrefix(owner) + mediaId
            if (updated == null) editor.remove(key) else editor.putString(key, updated.encode())
            editor.apply()
            val titles = if (updated == null) current.titles - mediaId else current.titles + (mediaId to updated)
            if (currentProfileId == owner) publicSettingsState.value = current.copy(titles = titles)
        }
    }
    private val hiddenChannelsState = MutableStateFlow(
        preferences.getStringSet(KEY_HIDDEN_CHANNELS, emptySet())?.toSet() ?: emptySet(),
    )
    private val hiddenRecommendationsState = MutableStateFlow(
        preferences.getStringSet(KEY_HIDDEN_RECOMMENDATIONS, emptySet())?.toSet() ?: emptySet(),
    )
    override val hiddenRecommendations: Flow<Set<String>> = hiddenRecommendationsState

    private val realDebridTokenState = MutableStateFlow(readRealDebridToken())
    private val realDebridStatusState = MutableStateFlow(preferences.getString(KEY_RD_STATUS_LABEL, null))
    private val hybridLiveTvState = MutableStateFlow(preferences.getBoolean(KEY_HYBRID_LIVE_TV, true))

    override val realDebridToken: Flow<String> = realDebridTokenState
    override val realDebridStatusLabel: Flow<String?> = realDebridStatusState
    override val hybridLiveTvEnabled: Flow<Boolean> = hybridLiveTvState

    private fun readRealDebridToken(): String =
        secretVault?.get(VAULT_SCOPE_DEBRID, VAULT_KEY_RD_TOKEN)?.trim().orEmpty()

    override suspend fun setRealDebridToken(token: String?) {
        val clean = token?.trim().orEmpty()
        if (clean.isEmpty()) {
            secretVault?.let { runCatching { it.put(VAULT_SCOPE_DEBRID, VAULT_KEY_RD_TOKEN, "") } }
            preferences.edit().remove(KEY_RD_STATUS_LABEL).apply()
            realDebridTokenState.value = ""
            realDebridStatusState.value = null
            return
        }
        secretVault?.let { runCatching { it.put(VAULT_SCOPE_DEBRID, VAULT_KEY_RD_TOKEN, clean) } }
        realDebridTokenState.value = clean
    }

    override suspend fun setRealDebridStatusLabel(label: String?) {
        val clean = label?.trim()?.takeIf { it.isNotEmpty() }
        if (clean == null) {
            preferences.edit().remove(KEY_RD_STATUS_LABEL).apply()
        } else {
            preferences.edit().putString(KEY_RD_STATUS_LABEL, clean).apply()
        }
        realDebridStatusState.value = clean
    }

    override suspend fun setHybridLiveTvEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_HYBRID_LIVE_TV, enabled).apply()
        hybridLiveTvState.value = enabled
    }

    override suspend fun setRecommendationHidden(key: String, hidden: Boolean) {
        val next = if (hidden) hiddenRecommendationsState.value + key else hiddenRecommendationsState.value - key
        preferences.edit().putStringSet(KEY_HIDDEN_RECOMMENDATIONS, next).apply()
        hiddenRecommendationsState.value = next
    }

    override suspend fun restoreHiddenRecommendations() {
        preferences.edit().remove(KEY_HIDDEN_RECOMMENDATIONS).apply()
        hiddenRecommendationsState.value = emptySet()
    }

    override val exploreEnabled: Flow<Boolean> = exploreState

    override val playbackPreferences: Flow<PlaybackPreferences> = playbackState

    override val titlePlaybackOverrides: Flow<Map<String, TitlePlaybackOverride>> = titleOverridesState

    override val hiddenChannels: Flow<Set<String>> = hiddenChannelsState

    override val peliapiBaseUrl: Flow<String> = baseUrlState.map { configured ->
        ApiUrlPolicy.resolveEffectiveUrl(
            storedUrl = configured,
            defaultUrl = defaultPeliapiUrl,
            lastAppliedDefaultUrl = lastAppliedDefaultUrlState.value,
        )
    }

    override suspend fun setExploreEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_EXPLORE, enabled).apply()
        exploreState.value = enabled
    }

    override suspend fun updatePlaybackPreferences(
        transform: (PlaybackPreferences) -> PlaybackPreferences,
    ) {
        publicSettingsMutex.withLock {
            val updated = transform(playbackState.value)
            preferences.edit()
                .putString(KEY_PLAYBACK_QUALITY, updated.preferredQuality.name)
                .putString(KEY_PLAYBACK_AUDIO, updated.preferredAudioLanguage.orEmpty())
                .putString(KEY_PLAYBACK_AUDIO_MOVIE, updated.movieAudioLanguage.orEmpty())
                .putString(KEY_PLAYBACK_AUDIO_SERIES, updated.seriesAudioLanguage.orEmpty())
                .putString(KEY_PLAYBACK_AUDIO_ANIME, updated.animeAudioLanguage.orEmpty())
                .putBoolean(KEY_PLAYBACK_SUBS_ENABLED, updated.subtitlesEnabled)
                .putString(KEY_PLAYBACK_SUBS_LANG, updated.preferredSubtitleLanguage.orEmpty())
                .putFloat(KEY_PLAYBACK_SUBS_SCALE, updated.subtitleFontScale)
                .putString(KEY_PLAYBACK_SUBS_BG, updated.subtitleBackground.name)
                .putBoolean(KEY_PLAYBACK_AUTO_NEXT, updated.autoPlayNextEpisode)
                .putBoolean(KEY_POST_PLAYBACK_RECOMMENDATIONS, updated.postPlaybackRecommendations)
                .putBoolean(KEY_WIFI_ONLY_HQ, updated.wifiOnlyHighQuality)
                .putBoolean(KEY_WARN_MOBILE_DATA, updated.warnOnMobileData)
                .putString(KEY_START_DESTINATION, updated.startDestination.name)
                .putString(KEY_CATALOG_REGION, updated.catalogRegion.name)
                .putFloat(KEY_DEFAULT_SPEED, updated.defaultPlaybackSpeed)
                .putInt(KEY_SEEK_INCREMENT_SEC, updated.seekIncrementSeconds)
                .putBoolean(KEY_REMEMBER_POSITION, updated.rememberPlaybackPosition)
                .putBoolean(KEY_SKIP_INTRO_BTN, updated.skipIntroButtonEnabled)
                .putInt(KEY_AUTO_NEXT_COUNTDOWN, updated.autoNextCountdownSeconds)
                .apply()
            playbackState.value = updated
        }
    }

    private fun readPlaybackPreferences(): PlaybackPreferences {
        val quality = preferences.getString(KEY_PLAYBACK_QUALITY, null)
            ?.let { runCatching { VideoQualityPreference.valueOf(it) }.getOrNull() }
            ?: VideoQualityPreference.AUTO
        val audio = preferences.getString(KEY_PLAYBACK_AUDIO, "es")
            ?.takeIf { it.isNotBlank() }
        val movieAudio = preferences.getString(KEY_PLAYBACK_AUDIO_MOVIE, audio ?: "es")
            ?.takeIf { it.isNotBlank() }
        val seriesAudio = preferences.getString(KEY_PLAYBACK_AUDIO_SERIES, audio ?: "es")
            ?.takeIf { it.isNotBlank() }
        val animeAudio = preferences.getString(KEY_PLAYBACK_AUDIO_ANIME, "ja")
            ?.takeIf { it.isNotBlank() }
        val subsEnabled = preferences.getBoolean(KEY_PLAYBACK_SUBS_ENABLED, false)
        val subsLang = preferences.getString(KEY_PLAYBACK_SUBS_LANG, "es")
            ?.takeIf { it.isNotBlank() }
        val subsScale = preferences.getFloat(KEY_PLAYBACK_SUBS_SCALE, 1.0f).coerceIn(0.75f, 1.75f)
        val subsBg = preferences.getString(KEY_PLAYBACK_SUBS_BG, null)
            ?.let { runCatching { SubtitleBackgroundStyle.valueOf(it) }.getOrNull() }
            ?: SubtitleBackgroundStyle.SEMI_TRANSPARENT
        val autoNext = preferences.getBoolean(KEY_PLAYBACK_AUTO_NEXT, true)
        val wifiOnlyHq = preferences.getBoolean(KEY_WIFI_ONLY_HQ, false)
        val warnMobile = preferences.getBoolean(KEY_WARN_MOBILE_DATA, false)
        val startDest = preferences.getString(KEY_START_DESTINATION, null)
            ?.let { runCatching { StartDestinationPreference.valueOf(it) }.getOrNull() }
            ?: StartDestinationPreference.HOME
        val region = preferences.getString(KEY_CATALOG_REGION, null)
            ?.let { runCatching { CatalogRegionPreference.valueOf(it) }.getOrNull() }
            ?: CatalogRegionPreference.LATAM
        val defaultSpeed = preferences.getFloat(KEY_DEFAULT_SPEED, 1.0f).coerceIn(0.5f, 2.0f)
        val seekSec = preferences.getInt(KEY_SEEK_INCREMENT_SEC, 10).coerceIn(5, 30)
        val rememberPos = preferences.getBoolean(KEY_REMEMBER_POSITION, true)
        val skipIntroBtn = preferences.getBoolean(KEY_SKIP_INTRO_BTN, true)
        val autoNextCountdown = preferences.getInt(KEY_AUTO_NEXT_COUNTDOWN, 15).coerceIn(3, 30)
        return PlaybackPreferences(
            preferredQuality = quality,
            preferredAudioLanguage = audio,
            movieAudioLanguage = movieAudio,
            seriesAudioLanguage = seriesAudio,
            animeAudioLanguage = animeAudio,
            subtitlesEnabled = subsEnabled,
            preferredSubtitleLanguage = subsLang,
            subtitleFontScale = subsScale,
            subtitleBackground = subsBg,
            autoPlayNextEpisode = autoNext,
            postPlaybackRecommendations = preferences.getBoolean(KEY_POST_PLAYBACK_RECOMMENDATIONS, true),
            wifiOnlyHighQuality = wifiOnlyHq,
            warnOnMobileData = warnMobile,
            startDestination = startDest,
            catalogRegion = region,
            defaultPlaybackSpeed = defaultSpeed,
            seekIncrementSeconds = seekSec,
            rememberPlaybackPosition = rememberPos,
            skipIntroButtonEnabled = skipIntroBtn,
            autoNextCountdownSeconds = autoNextCountdown,
        )
    }

    override suspend fun setTitlePlaybackOverride(
        mediaId: String,
        titleOverride: TitlePlaybackOverride?,
    ) {
        if (mediaId.isBlank()) return
        publicSettingsMutex.withLock {
            val key = KEY_TITLE_PREFIX + mediaId
            val editor = preferences.edit()
            if (titleOverride == null || titleOverride.isEmpty) {
                editor.remove(key)
            } else {
                // The expanded model codec is public-only; adult/legacy records keep their four-field bytes.
                editor.putString(key, listOf(
                    titleOverride.preferredQuality?.name.orEmpty(), titleOverride.audioLanguage.orEmpty(),
                    titleOverride.subtitlesEnabled?.toString().orEmpty(), titleOverride.subtitleLanguage.orEmpty(),
                ).joinToString("|"))
            }
            editor.apply()
            titleOverridesState.value = if (titleOverride == null || titleOverride.isEmpty) {
                titleOverridesState.value - mediaId
            } else {
                titleOverridesState.value + (mediaId to titleOverride)
            }
        }
    }

    private fun readTitleOverrides(): Map<String, TitlePlaybackOverride> =
        preferences.all.entries
            .filter { it.key.startsWith(KEY_TITLE_PREFIX) }
            .mapNotNull { (key, raw) ->
                val mediaId = key.removePrefix(KEY_TITLE_PREFIX)
                val override = TitlePlaybackOverride.decode(raw as? String)
                if (mediaId.isBlank() || override == null) null else mediaId to override
            }
            .toMap()

    override suspend fun setPeliapiBaseUrl(url: String?) {
        val normalized = ApiUrlPolicy.normalize(url)
        val normalizedDefault = ApiUrlPolicy.normalize(defaultPeliapiUrl)
        if (normalized.isEmpty()) {
            preferences.edit()
                .remove(KEY_PELIAPI_URL)
                .remove(KEY_PELIAPI_LAST_DEFAULT)
                .apply()
            lastAppliedDefaultUrlState.value = null
            baseUrlState.value = null
        } else {
            preferences.edit()
                .putString(KEY_PELIAPI_URL, normalized)
                .putString(KEY_PELIAPI_LAST_DEFAULT, normalizedDefault)
                .apply()
            lastAppliedDefaultUrlState.value = normalizedDefault
            baseUrlState.value = normalized
        }
    }

    override suspend fun hasPin(): Boolean = preferences.contains(KEY_PIN)

    override suspend fun setPin(pin: String?) {
        if (pin.isNullOrBlank()) {
            preferences.edit().remove(KEY_PIN).apply()
            return
        }
        val salt = SecureRandom().generateSeed(SALT_BYTES)
        val stored = "${salt.hex()}:${hash(pin, salt).hex()}"
        preferences.edit().putString(KEY_PIN, stored).apply()
    }

    override suspend fun verifyPin(pin: String): Boolean {
        val stored = preferences.getString(KEY_PIN, null) ?: return false
        val parts = stored.split(':')
        if (parts.size != 2) return false
        val salt = parts[0].hexToBytes() ?: return false
        val expected = parts[1].hexToBytes() ?: return false
        return MessageDigest.isEqual(hash(pin, salt), expected)
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256")
            .digest(salt + pin.toByteArray(Charsets.UTF_8))

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun String.hexToBytes(): ByteArray? = runCatching {
        chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }.getOrNull()

    override suspend fun hideChannel(channelId: String) {
        val next = hiddenChannelsState.value + channelId
        preferences.edit().putStringSet(KEY_HIDDEN_CHANNELS, next).apply()
        hiddenChannelsState.value = next
    }

    override suspend fun restoreHiddenChannels() {
        preferences.edit().remove(KEY_HIDDEN_CHANNELS).apply()
        hiddenChannelsState.value = emptySet()
    }

    companion object {
        private const val PREFS_NAME = "haven_settings"
        private const val KEY_HIDDEN_RECOMMENDATIONS = "hidden_recommendations"
        private const val KEY_EXPLORE = "explore_enabled"
        private const val KEY_PIN = "explore_pin"
        private const val KEY_PELIAPI_URL = "peliapi_base_url"
        private const val KEY_PELIAPI_LAST_DEFAULT = "peliapi_last_default_url"
        private const val KEY_PLAYBACK_QUALITY = "playback_quality"
        private const val KEY_PLAYBACK_AUDIO = "playback_audio_lang"
        private const val KEY_PLAYBACK_AUDIO_MOVIE = "playback_audio_movie"
        private const val KEY_PLAYBACK_AUDIO_SERIES = "playback_audio_series"
        private const val KEY_PLAYBACK_AUDIO_ANIME = "playback_audio_anime"
        private const val KEY_PLAYBACK_SUBS_ENABLED = "playback_subs_enabled"
        private const val KEY_PLAYBACK_SUBS_LANG = "playback_subs_lang"
        private const val KEY_PLAYBACK_SUBS_SCALE = "playback_subs_scale"
        private const val KEY_PLAYBACK_SUBS_BG = "playback_subs_bg"
        private const val KEY_PLAYBACK_AUTO_NEXT = "playback_auto_next"
        private const val KEY_POST_PLAYBACK_RECOMMENDATIONS = "post_playback_recommendations"
        private const val KEY_WIFI_ONLY_HQ = "playback_wifi_only_hq"
        private const val KEY_WARN_MOBILE_DATA = "playback_warn_mobile_data"
        private const val KEY_START_DESTINATION = "general_start_destination"
        private const val KEY_CATALOG_REGION = "general_catalog_region"
        private const val KEY_DEFAULT_SPEED = "playback_default_speed"
        private const val KEY_SEEK_INCREMENT_SEC = "playback_seek_increment_sec"
        private const val KEY_REMEMBER_POSITION = "playback_remember_position"
        private const val KEY_SKIP_INTRO_BTN = "playback_skip_intro_btn"
        private const val KEY_AUTO_NEXT_COUNTDOWN = "playback_auto_next_countdown"
        private const val KEY_HIDDEN_CHANNELS = "livetv_hidden_channels"
        private const val KEY_HYBRID_LIVE_TV = "livetv_hybrid_enabled"
        private const val KEY_RD_STATUS_LABEL = "debrid_rd_status_label"
        private const val VAULT_SCOPE_DEBRID = "haven_debrid"
        private const val VAULT_KEY_RD_TOKEN = "rd_token"
        private const val KEY_TITLE_PREFIX = "title_playback:"
        private const val SALT_BYTES = 16

        /**
         * En `debug` lee `PELIAPI_URL` desde `NewApp/.env` (URL HTTPS pública del túnel si está configurada);
         * en `release` queda vacío para evitar hardcodear direcciones en el APK público.
         */
        private val DEFAULT_PELIAPI_URL: String = ApiUrlPolicy.normalize(BuildConfig.DEFAULT_PELIAPI_URL)

        private fun createSecretVault(context: Context): LibrarySyncVault? =
            try {
                LibrarySyncVault(context)
            } catch (_: Throwable) {
                null
            }
    }
}
