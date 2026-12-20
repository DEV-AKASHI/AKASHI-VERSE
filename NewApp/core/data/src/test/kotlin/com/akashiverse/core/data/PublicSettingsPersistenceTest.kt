package com.akashiverse.core.data

import android.content.SharedPreferences
import app.cash.turbine.test
import com.akashiverse.core.model.*
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import com.google.common.truth.Truth.assertThat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PublicSettingsPersistenceTest {
    @Test fun `migration snapshots legacy on first public use and stays frozen afterwards`() = runTest {
        val storage = SettingsMemoryPreferences()
        val repository = SettingsRepositoryImpl(storage)
        assertThat(storage.getAll()).isEmpty()
        repository.updatePlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.P720) }
        repository.setTitlePlaybackOverride("movie:one", completeTitle())
        assertThat(repository.publicPlaybackPreferences.first().preferredQuality).isEqualTo(VideoQualityPreference.P720)
        assertThat(repository.publicTitlePlaybackOverrides.first()).containsKey("movie:one")
        repository.updatePlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.P480) }
        assertThat(repository.publicPlaybackPreferences.first().preferredQuality).isEqualTo(VideoQualityPreference.P720)

        val fake = FakeSettingsRepository()
        fake.updatePlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.P720) }
        fake.setTitlePlaybackOverride("movie:one", completeTitle())
        assertThat(fake.publicPlaybackPreferences.first().preferredQuality).isEqualTo(VideoQualityPreference.P720)
        assertThat(fake.publicTitlePlaybackOverrides.first()).containsKey("movie:one")
        fake.updatePlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.P480) }
        assertThat(fake.publicPlaybackPreferences.first().preferredQuality).isEqualTo(VideoQualityPreference.P720)
    }

    @Test fun `principal migrates legacy once without rewriting legacy bytes or importing explore titles`() = runTest {
        val storage = SettingsMemoryPreferences()
        storage.edit().putString("playback_quality", "P720")
            .putString("playback_audio_movie", "en")
            .putString("title_playback:movie:one", "P1080|en|true|es")
            .putString("title_playback:explore:private", "P480|ja|false|")
            .putBoolean("explore_enabled", true).putString("explore_pin", "unchanged").apply()
        val legacyBytes = storage.getAll()
        val repository = SettingsRepositoryImpl(storage)

        assertThat(repository.publicPlaybackPreferences.first().preferredQuality).isEqualTo(VideoQualityPreference.P720)
        assertThat(repository.publicPlaybackPreferences.first().movieAudioLanguage).isEqualTo("en")
        assertThat(repository.publicTitlePlaybackOverrides.first().keys).containsExactly("movie:one")
        assertThat(storage.getAll().filterKeys { it in legacyBytes }).isEqualTo(legacyBytes)
        repository.updatePublicPlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.P360) }
        repository.setPublicTitlePlaybackOverride("movie:one", null)
        repository.updatePlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.UHD_4K) }
        repository.setTitlePlaybackOverride("movie:later", TitlePlaybackOverride(audioLanguage = "ja"))

        val restarted = SettingsRepositoryImpl(storage)
        assertThat(restarted.publicPlaybackPreferences.first().preferredQuality).isEqualTo(VideoQualityPreference.P360)
        assertThat(restarted.publicTitlePlaybackOverrides.first()).isEmpty()
        assertThat(restarted.titlePlaybackOverrides.first().keys).containsAtLeast("explore:private", "movie:later")
        assertThat(storage.getString("title_playback:explore:private", null)).isEqualTo("P480|ja|false|")
    }

    @Test fun `all public fields round trip and profiles restore independent titles after restart`() = runTest {
        val storage = SettingsMemoryPreferences()
        val repository = SettingsRepositoryImpl(storage)
        val principalPreferences = completePreferences()
        val principalTitle = completeTitle()
        repository.updatePublicPlaybackPreferences { principalPreferences.copy(effectiveAudioLanguages = listOf("en")) }
        repository.setPublicTitlePlaybackOverride("movie:shared", principalTitle)
        repository.createProfile("Familia")
        val familyId = repository.currentProfileId
        assertThat(repository.publicPlaybackPreferences.first()).isEqualTo(publicDefaults())
        assertThat(repository.publicTitlePlaybackOverrides.first()).isEmpty()
        repository.updatePublicPlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.P480, reduceMotion = true) }
        repository.setPublicTitlePlaybackOverride("movie:shared", TitlePlaybackOverride(audioLanguage = "ja"))

        val restarted = SettingsRepositoryImpl(storage)
        assertThat(restarted.currentProfileId).isEqualTo(familyId)
        assertThat(restarted.publicPlaybackPreferences.first().preferredQuality).isEqualTo(VideoQualityPreference.P480)
        assertThat(restarted.publicTitlePlaybackOverrides.first()["movie:shared"]?.audioLanguage).isEqualTo("ja")
        restarted.selectProfile(ViewerProfile.DEFAULT_ID)
        assertThat(restarted.publicPlaybackPreferences.first()).isEqualTo(principalPreferences)
        assertThat(restarted.publicTitlePlaybackOverrides.first()).containsExactly("movie:shared", principalTitle)
        restarted.setPublicTitlePlaybackOverride("movie:shared", null)
        restarted.selectProfile(familyId)
        assertThat(restarted.publicTitlePlaybackOverrides.first()["movie:shared"]?.audioLanguage).isEqualTo("ja")
    }

    @Test fun `profile switches update already collected public flows`() = runTest {
        val repository = SettingsRepositoryImpl(SettingsMemoryPreferences())
        repository.updatePublicPlaybackPreferences { it.copy(preferredQuality = VideoQualityPreference.P720) }
        repository.setPublicTitlePlaybackOverride("movie:one", completeTitle())
        repository.publicPlaybackPreferences.test {
            assertThat(awaitItem().preferredQuality).isEqualTo(VideoQualityPreference.P720)
            repository.createProfile("Otro")
            assertThat(awaitItem()).isEqualTo(publicDefaults())
            repository.selectProfile(ViewerProfile.DEFAULT_ID)
            assertThat(awaitItem().preferredQuality).isEqualTo(VideoQualityPreference.P720)
        }
        repository.publicTitlePlaybackOverrides.test {
            assertThat(awaitItem().keys).containsExactly("movie:one")
            repository.selectProfile(repository.viewerProfiles.first().last().id)
            assertThat(awaitItem()).isEmpty()
            repository.selectProfile(ViewerProfile.DEFAULT_ID)
            assertThat(awaitItem().keys).containsExactly("movie:one")
        }
    }

    @Test fun `public explore writes are ignored without affecting legacy configuration`() = runTest {
        val storage = SettingsMemoryPreferences()
        val repository = SettingsRepositoryImpl(storage)
        repository.publicPlaybackPreferences.first()
        repository.setTitlePlaybackOverride("explore:private", completeTitle())
        val before = storage.getAll()
        repository.setPublicTitlePlaybackOverride("explore:private", completeTitle())
        repository.setPublicTitlePlaybackOverride("explore:private", null)
        repository.setPublicTitlePlaybackOverride("", completeTitle())
        assertThat(storage.getAll()).isEqualTo(before)
        assertThat(repository.publicTitlePlaybackOverrides.first()).isEmpty()
        assertThat(repository.titlePlaybackOverrides.first()).containsKey("explore:private")
        assertThat(storage.getString("title_playback:explore:private", null)).isEqualTo("P1080|en|true|es")
    }

    @Test fun `legacy updates retain exactly the historical preference keys and four title fields`() = runTest {
        val storage = SettingsMemoryPreferences()
        val repository = SettingsRepositoryImpl(storage)
        val publicBefore = repository.publicPlaybackPreferences.first()
        val before = storage.getAll()
        repository.updatePlaybackPreferences { completePreferences() }
        repository.setTitlePlaybackOverride("explore:private", completeTitle())
        assertThat((storage.getAll().keys - before.keys)).containsExactly(
            "playback_quality", "playback_audio_lang", "playback_audio_movie", "playback_audio_series",
            "playback_audio_anime", "playback_subs_enabled", "playback_subs_lang", "playback_subs_scale",
            "playback_subs_bg", "playback_auto_next", "post_playback_recommendations", "playback_wifi_only_hq",
            "playback_warn_mobile_data", "general_start_destination", "general_catalog_region",
            "playback_default_speed", "playback_seek_increment_sec", "playback_remember_position",
            "playback_skip_intro_btn", "playback_auto_next_countdown", "title_playback:explore:private",
        )
        assertThat(storage.getString("title_playback:explore:private", null)).isEqualTo("P1080|en|true|es")
        assertThat(repository.publicPlaybackPreferences.first()).isEqualTo(publicBefore)
    }

    @Test fun `queued transform keeps its captured owner when profile switches while waiting`() = runTest {
        val repository = SettingsRepositoryImpl(SettingsMemoryPreferences())
        repository.createProfile("Familia")
        val familyId = repository.currentProfileId
        repository.selectProfile(ViewerProfile.DEFAULT_ID)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val running = async(Dispatchers.Default) {
            repository.updatePublicPlaybackPreferences {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                it.copy(subtitlesEnabled = true)
            }
        }
        try {
            check(entered.await(5, TimeUnit.SECONDS))
            // Undispatched starts enqueue these calls in a known order on the held mutex.
            val switch = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { repository.selectProfile(familyId) }
            var transforms = 0
            val queued = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                repository.updatePublicPlaybackPreferences {
                    transforms++
                    it.copy(reduceMotion = true)
                }
            }
            val queuedTitle = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                repository.setPublicTitlePlaybackOverride("movie:one", completeTitle())
            }
            release.countDown()
            running.await()
            switch.await()
            queued.await()
            queuedTitle.await()
            assertThat(transforms).isEqualTo(1)
            assertThat(repository.publicPlaybackPreferences.first()).isEqualTo(publicDefaults())
            assertThat(repository.publicTitlePlaybackOverrides.first()).isEmpty()
            repository.selectProfile(ViewerProfile.DEFAULT_ID)
            assertThat(repository.publicPlaybackPreferences.first().subtitlesEnabled).isTrue()
            assertThat(repository.publicPlaybackPreferences.first().reduceMotion).isTrue()
            assertThat(repository.publicTitlePlaybackOverrides.first()).containsExactly("movie:one", completeTitle())
        } finally {
            release.countDown()
        }
    }

    @Test fun `fake separates legacy from public and isolates title removals by profile`() = runTest {
        val legacyTitle = TitlePlaybackOverride(audioLanguage = "en")
        val fake = FakeSettingsRepository(
            initialPlayback = PlaybackPreferences(preferredQuality = VideoQualityPreference.P720),
            initialTitleOverrides = mapOf("movie:one" to legacyTitle, "explore:private" to legacyTitle),
        )
        assertThat(fake.publicPlaybackPreferences.first().preferredQuality).isEqualTo(VideoQualityPreference.P720)
        assertThat(fake.publicTitlePlaybackOverrides.first().keys).containsExactly("movie:one")
        fake.updatePublicPlaybackPreferences { it.copy(reduceMotion = true, effectiveAudioLanguages = listOf("ja")) }
        fake.setPublicTitlePlaybackOverride("movie:one", null)
        fake.setPublicTitlePlaybackOverride("explore:another", legacyTitle)
        assertThat(fake.playbackPreferences.first().reduceMotion).isFalse()
        assertThat(fake.titlePlaybackOverrides.first().keys).containsExactly("movie:one", "explore:private")
        assertThat(fake.titleOverrideChanges).isEmpty()
        assertThat(fake.publicPlaybackPreferences.first().effectiveAudioLanguages).isEmpty()
        fake.createProfile("Otro")
        assertThat(fake.publicPlaybackPreferences.first()).isEqualTo(publicDefaults())
        fake.setPublicTitlePlaybackOverride("movie:one", completeTitle())
        fake.selectProfile(ViewerProfile.DEFAULT_ID)
        assertThat(fake.publicTitlePlaybackOverrides.first()).isEmpty()
        assertThat(fake.publicPlaybackPreferences.first().reduceMotion).isTrue()
        fake.updatePlaybackPreferences { it.copy(reduceMotion = false) }
        assertThat(fake.publicPlaybackPreferences.first().reduceMotion).isTrue()
        assertThat(FakeSettingsRepository().publicPlaybackPreferences.first()).isEqualTo(publicDefaults())
    }

    private fun publicDefaults() = PlaybackPreferences(preferredQuality = VideoQualityPreference.AUTO)

    private fun completePreferences() = PlaybackPreferences(
        preferredQuality = VideoQualityPreference.P1080, preferredAudioLanguage = "en", movieAudioLanguage = "fr",
        seriesAudioLanguage = "pt", animeAudioLanguage = "ko", subtitlesEnabled = true, preferredSubtitleLanguage = "ja",
        subtitleFontScale = 1.5f, subtitleBackground = SubtitleBackgroundStyle.HIGH_CONTRAST,
        autoPlayNextEpisode = false, postPlaybackRecommendations = false, wifiOnlyHighQuality = true,
        warnOnMobileData = true, startDestination = StartDestinationPreference.ANIME, catalogRegion = CatalogRegionPreference.GLOBAL,
        defaultPlaybackSpeed = 1.5f, seekIncrementSeconds = 20, rememberPlaybackPosition = false,
        skipIntroButtonEnabled = false, autoNextCountdownSeconds = 8,
        audioLanguagePriorities = mapOf(MediaType.MOVIE to listOf("en", "es-419", "original"), MediaType.ANIME to listOf("ja", "en")),
        subtitlesOnAudioFallback = true, subtitleTextColor = SubtitleTextColor.YELLOW, subtitlePosition = SubtitlePosition.RAISED,
        subtitleOffsetMs = -750, wifiQualityMode = StreamingQualityMode.BALANCED, mobileQualityMode = StreamingQualityMode.DATA_SAVER,
        tvQualityMode = StreamingQualityMode.BALANCED, interfaceTextScale = 1.2f, reduceMotion = true,
        controlsTimeoutSeconds = 10, doubleTapSeekEnabled = false,
    )

    private fun completeTitle() = TitlePlaybackOverride(
        audioLanguage = "en", preferredQuality = VideoQualityPreference.P1080, subtitlesEnabled = true,
        subtitleLanguage = "es", subtitleFontScale = 1.5f, subtitleBackground = SubtitleBackgroundStyle.NONE,
        subtitleTextColor = SubtitleTextColor.CYAN, subtitlePosition = SubtitlePosition.TOP, subtitleOffsetMs = 1250,
    )
}

/** SharedPreferences contract in memory: no Android runtime, disk, or mocking framework. */
internal class SettingsMemoryPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any>()
    override fun getAll(): Map<String, *> = synchronized(values) { values.toMap() }
    override fun contains(key: String) = synchronized(values) { key in values }
    override fun getString(key: String, defValue: String?): String? = synchronized(values) { values[key] as String? ?: defValue }
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = synchronized(values) { (values[key] as Set<String>?)?.toSet() ?: defValues }
    override fun getInt(key: String, defValue: Int) = synchronized(values) { values[key] as Int? ?: defValue }
    override fun getLong(key: String, defValue: Long) = synchronized(values) { values[key] as Long? ?: defValue }
    override fun getFloat(key: String, defValue: Float) = synchronized(values) { values[key] as Float? ?: defValue }
    override fun getBoolean(key: String, defValue: Boolean) = synchronized(values) { values[key] as Boolean? ?: defValue }
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val changes = mutableMapOf<String, Any?>()
        private var clear = false
        override fun putString(key: String, value: String?) = apply { changes[key] = value }
        override fun putStringSet(key: String, values: Set<String>?) = apply { changes[key] = values?.toSet() }
        override fun putInt(key: String, value: Int) = apply { changes[key] = value }
        override fun putLong(key: String, value: Long) = apply { changes[key] = value }
        override fun putFloat(key: String, value: Float) = apply { changes[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { changes[key] = value }
        override fun remove(key: String) = apply { changes[key] = null }
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean {
            synchronized(values) {
                if (clear) values.clear()
                changes.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
            }
            return true
        }
        override fun apply() { commit() }
    }
}
