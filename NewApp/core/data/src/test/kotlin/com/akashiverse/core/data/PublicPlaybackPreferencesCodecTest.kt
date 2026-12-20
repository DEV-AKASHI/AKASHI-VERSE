package com.akashiverse.core.data

import com.akashiverse.core.model.*
import com.akashiverse.core.testing.fake.FakeSettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PublicPlaybackPreferencesCodecTest {
    @Test fun `malformed JSON unknown enum names and unexpected field types are safe`() {
        listOf(null, "", "{broken", "[]", "null", "42").forEach {
            assertThat(PublicPlaybackPreferencesCodec.decode(it)).isEqualTo(PublicPlaybackPreferencesCodec.defaults)
        }
        val decoded = PublicPlaybackPreferencesCodec.decode("""{
            "preferredQuality":"FUTURE_QUALITY", "subtitleBackground":{}, "subtitleTextColor":"PINK",
            "subtitlePosition":[], "wifiQualityMode":"UNKNOWN", "mobileQualityMode":false,
            "tvQualityMode":null, "catalogRegion":7, "startDestination":"UNKNOWN",
            "subtitlesEnabled":{}, "seekIncrementSeconds":[], "interfaceTextScale":{},
            "audioLanguagePriorities":{"UNKNOWN":["en"],"MOVIE":{},"ANIME":["ja",42,{},"original"]},
            "reduceMotion":true, "controlsTimeoutSeconds":8
        }""")
        assertThat(decoded).isEqualTo(PublicPlaybackPreferencesCodec.defaults.copy(
            audioLanguagePriorities = mapOf(MediaType.ANIME to listOf("ja", "original")),
            reduceMotion = true, controlsTimeoutSeconds = 8,
        ))
    }

    @Test fun `public values clamp finite ranges and normalize language priority lists`() {
        val normalized = PublicPlaybackPreferencesCodec.normalize(PlaybackPreferences(
            preferredAudioLanguage = "ENG", movieAudioLanguage = "<script>", seriesAudioLanguage = " ES-mx ",
            animeAudioLanguage = "original", preferredSubtitleLanguage = "original",
            subtitleFontScale = Float.NaN, defaultPlaybackSpeed = Float.POSITIVE_INFINITY,
            interfaceTextScale = Float.NEGATIVE_INFINITY, subtitleOffsetMs = Int.MIN_VALUE,
            seekIncrementSeconds = -1, autoNextCountdownSeconds = 90, controlsTimeoutSeconds = Int.MAX_VALUE,
            effectiveAudioLanguages = listOf("en"),
            audioLanguagePriorities = mapOf(MediaType.MOVIE to listOf("EN", "en", "garbage", "es-mx", "ja", "fr", "de", "original")),
        ))
        assertThat(normalized.preferredAudioLanguage).isEqualTo("en")
        assertThat(normalized.movieAudioLanguage).isNull()
        assertThat(normalized.seriesAudioLanguage).isEqualTo("es-419")
        assertThat(normalized.animeAudioLanguage).isEqualTo("original")
        assertThat(normalized.preferredSubtitleLanguage).isNull()
        assertThat(normalized.subtitleFontScale).isEqualTo(1f)
        assertThat(normalized.defaultPlaybackSpeed).isEqualTo(1f)
        assertThat(normalized.interfaceTextScale).isEqualTo(1f)
        assertThat(normalized.subtitleOffsetMs).isEqualTo(-10_000)
        assertThat(normalized.seekIncrementSeconds).isEqualTo(5)
        assertThat(normalized.autoNextCountdownSeconds).isEqualTo(30)
        assertThat(normalized.controlsTimeoutSeconds).isEqualTo(15)
        assertThat(normalized.audioLanguagePriorities[MediaType.MOVIE]).containsExactly("en", "es-419", "ja", "fr", "de").inOrder()
        assertThat(normalized.effectiveAudioLanguages).isEmpty()
        assertThat(PublicPlaybackPreferencesCodec.encode(normalized)).doesNotContain("effectiveAudioLanguages")
        assertThat(PublicPlaybackPreferencesCodec.decode(PublicPlaybackPreferencesCodec.encode(normalized))).isEqualTo(normalized)
    }

    @Test fun `explicit null language choices survive restart`() {
        val value = PublicPlaybackPreferencesCodec.defaults.copy(
            preferredAudioLanguage = null, movieAudioLanguage = null, seriesAudioLanguage = null,
            animeAudioLanguage = null, preferredSubtitleLanguage = null,
        )
        assertThat(PublicPlaybackPreferencesCodec.decode(PublicPlaybackPreferencesCodec.encode(value))).isEqualTo(value)
    }

    @Test fun `keep controls visible and finite extremes survive with matching fake validation`() = runTest {
        val input = PublicPlaybackPreferencesCodec.defaults.copy(
            subtitleFontScale = -10f, defaultPlaybackSpeed = 30f, interfaceTextScale = 30f,
            subtitleOffsetMs = Int.MAX_VALUE, seekIncrementSeconds = Int.MAX_VALUE,
            autoNextCountdownSeconds = -10, controlsTimeoutSeconds = 0,
            effectiveAudioLanguages = listOf("ja"), strictQualityLimit = true,
        )
        val expected = input.copy(subtitleFontScale = 0.75f, defaultPlaybackSpeed = 2f,
            interfaceTextScale = 1.5f, subtitleOffsetMs = 10_000, seekIncrementSeconds = 30,
            autoNextCountdownSeconds = 3, effectiveAudioLanguages = emptyList(), strictQualityLimit = false)
        val storage = SettingsMemoryPreferences()
        val repository = SettingsRepositoryImpl(storage)
        val fake = FakeSettingsRepository()
        repository.updatePublicPlaybackPreferences { input }
        fake.updatePublicPlaybackPreferences { input }
        assertThat(repository.publicPlaybackPreferences.first()).isEqualTo(expected)
        assertThat(fake.publicPlaybackPreferences.first()).isEqualTo(expected)
        assertThat(SettingsRepositoryImpl(storage).publicPlaybackPreferences.first()).isEqualTo(expected)
        assertThat(PublicPlaybackPreferencesCodec.encode(expected)).doesNotContain("strictQualityLimit")
    }

    @Test fun `corrupt saved public fields never remigrate legacy or leak explore records`() = runTest {
        val storage = SettingsMemoryPreferences()
        storage.edit().putBoolean("public_playback:principal:initialized", true)
            .putString("public_playback:principal:preferences", "{broken")
            .putString("playback_quality", "P360")
            .putString("public_title_playback:principal:movie:one", "UNKNOWN|en|bad|es|NaN|UNKNOWN|UNKNOWN|UNKNOWN|999999")
            .putString("public_title_playback:principal:movie:empty", "UNKNOWN||||NaN|BAD|BAD|BAD|oops")
            .putString("public_title_playback:principal:explore:private", "P720|en")
            .putInt("public_title_playback:principal:movie:wrongtype", 42).apply()
        val repository = SettingsRepositoryImpl(storage)
        assertThat(repository.publicPlaybackPreferences.first()).isEqualTo(PublicPlaybackPreferencesCodec.defaults)
        assertThat(repository.publicTitlePlaybackOverrides.first()).containsExactly(
            "movie:one", TitlePlaybackOverride(audioLanguage = "en", subtitleLanguage = "es", subtitleOffsetMs = 10_000),
        )
        storage.edit().putInt("public_playback:principal:preferences", 123).apply()
        assertThat(SettingsRepositoryImpl(storage).publicPlaybackPreferences.first()).isEqualTo(PublicPlaybackPreferencesCodec.defaults)
    }

    @Test fun `public title writes clamp and normalize before emission and restart`() = runTest {
        val storage = SettingsMemoryPreferences()
        val repository = SettingsRepositoryImpl(storage)
        repository.setPublicTitlePlaybackOverride("movie:one", TitlePlaybackOverride(
            audioLanguage = "eng", subtitleLanguage = "es-mx", subtitleFontScale = 50f, subtitleOffsetMs = -999_999,
        ))
        val expected = TitlePlaybackOverride(audioLanguage = "en", subtitleLanguage = "es-419", subtitleFontScale = 1.75f, subtitleOffsetMs = -10_000)
        assertThat(repository.publicTitlePlaybackOverrides.first()).containsExactly("movie:one", expected)
        assertThat(SettingsRepositoryImpl(storage).publicTitlePlaybackOverrides.first()).containsExactly("movie:one", expected)
        repository.setPublicTitlePlaybackOverride("movie:one", TitlePlaybackOverride(audioLanguage = "garbage", subtitleFontScale = Float.NaN))
        assertThat(repository.publicTitlePlaybackOverrides.first()).isEmpty()
    }
}
