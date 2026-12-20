package com.akashiverse.core.data

import com.akashiverse.core.model.ApiUrlPolicy
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ApiUrlPolicyPersistenceTest {
    @Test fun `stored localhost or LAN URL never overrides public HTTPS default`() = runTest {
        val publicTunnel = "https://haven-live.trycloudflare.com"
        listOf(
            "http://127.0.0.1:5555",
            "http://localhost:5555",
            "http://10.0.2.2:5555",
            "http://192.168.1.239:5555",
            "http://10.0.0.12:5555",
        ).forEach { localUrl ->
            val storage = SettingsMemoryPreferences()
            storage.edit().putString("peliapi_base_url", localUrl).apply()
            val repo = SettingsRepositoryImpl(storage, defaultPeliapiUrl = publicTunnel)
            assertThat(repo.peliapiBaseUrl.first()).isEqualTo(publicTunnel)
        }
    }

    @Test fun `user edited public HTTPS URL persists across restarts and takes priority`() = runTest {
        val buildDefault = "https://initial-tunnel.trycloudflare.com"
        val userChosen = "https://custom-haven.example.com/"
        val storage = SettingsMemoryPreferences()
        val repo = SettingsRepositoryImpl(storage, defaultPeliapiUrl = buildDefault)

        repo.setPeliapiBaseUrl(userChosen)
        assertThat(repo.peliapiBaseUrl.first()).isEqualTo("https://custom-haven.example.com")

        val restarted = SettingsRepositoryImpl(storage, defaultPeliapiUrl = "https://newer-tunnel.trycloudflare.com")
        assertThat(restarted.peliapiBaseUrl.first()).isEqualTo("https://custom-haven.example.com")
    }

    @Test fun `rotated quick tunnel default replaces stale quick tunnel from earlier build`() = runTest {
        val oldTunnel = "https://old-expired.trycloudflare.com"
        val newTunnel = "https://fresh-live.trycloudflare.com"
        val storage = SettingsMemoryPreferences()
        storage.edit()
            .putString("peliapi_base_url", oldTunnel)
            .putString("peliapi_last_default_url", oldTunnel)
            .apply()

        val repo = SettingsRepositoryImpl(storage, defaultPeliapiUrl = newTunnel)
        assertThat(repo.peliapiBaseUrl.first()).isEqualTo(newTunnel)

        // Manual quick-tunnel update saved in Settings after this build is still preserved.
        val manualTunnel = "https://manual-updated.trycloudflare.com"
        repo.setPeliapiBaseUrl(manualTunnel)
        val restartedSameBuild = SettingsRepositoryImpl(storage, defaultPeliapiUrl = newTunnel)
        assertThat(restartedSameBuild.peliapiBaseUrl.first()).isEqualTo(manualTunnel)
    }

    @Test fun `candidate ordering prioritizes public HTTPS and omits hardcoded localhost or LAN`() {
        val candidates = ApiUrlPolicy.orderedReachableCandidates(
            configured = "http://127.0.0.1:5555",
            defaultUrl = "https://haven-live.trycloudflare.com",
        )
        assertThat(candidates).containsExactly("https://haven-live.trycloudflare.com")

        val bothPublic = ApiUrlPolicy.orderedReachableCandidates(
            configured = "https://user-chosen.example.com/",
            defaultUrl = "https://haven-live.trycloudflare.com",
        )
        assertThat(bothPublic).containsExactly(
            "https://user-chosen.example.com",
            "https://haven-live.trycloudflare.com",
        ).inOrder()
    }
}
