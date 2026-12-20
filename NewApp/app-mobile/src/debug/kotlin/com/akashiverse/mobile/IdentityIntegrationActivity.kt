package com.akashiverse.mobile

import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.akashiverse.core.data.*
import com.akashiverse.core.database.DatabaseModule
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Device integration checks against the loopback QA fixture. Never contacts Google or production API. */
class IdentityIntegrationActivity : ComponentActivity() {
    private class TestContext(base: Context, private val name: String) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(key: String, mode: Int) = super.getSharedPreferences("identity_qa_${name}_$key", mode)
        override fun getDatabasePath(key: String): File = super.getDatabasePath("identity_qa_${name}_$key")
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = TextView(this).apply { text = "Comprobando perfiles y cuentas aislados…"; textSize = 20f }; setContentView(view)
        lifecycleScope.launch {
            val checks = JSONArray(); var failure: String? = null
            suspend fun verify(label: String, block: suspend () -> Unit) { block(); checks.put(label) }
            try {
                withContext(Dispatchers.IO) {
                    data class Device(val settings: SettingsRepositoryImpl, val library: LibraryRepositoryImpl, val account: AccountRepositoryImpl)
                    fun device(name: String): Device {
                        val ctx = TestContext(this@IdentityIntegrationActivity, name)
                        val settings = SettingsRepositoryImpl(ctx)
                        val configured = object : SettingsRepository by settings { override val peliapiBaseUrl = flowOf("http://127.0.0.1:5573") }
                        val db = DatabaseModule.provideDatabase(ctx)
                        val library = LibraryRepositoryImpl(db.favoriteDao(), db.watchHistoryDao(), db.episodeWatchDao(), configured, db.librarySyncDao())
                        return Device(settings, library, AccountRepositoryImpl(ctx, configured, library))
                    }
                    val run = System.currentTimeMillis().toString()
                    val a = device("${run}_a"); val b = device("${run}_b"); val c = device("${run}_c")
                    listOf(a,b,c).forEach { withTimeout(15000) { it.account.state.first { state -> !state.initializing } } }
                    a.settings.createProfile("Familia"); val guest = a.settings.currentProfileId
                    a.settings.updateLocalProfile(guest, "Familia", "bear")
                    a.library.saveProgress(WatchProgress("movie:local", positionMs = 123000, durationMs = 900000, updatedAt = 1))
                    verify("Cuenta e invitado no mezclan perfiles ni progreso") {
                        val challenge = a.account.googleChallenge()
                        a.account.signInGoogle(challenge.id, "qa-google-alice", "Móvil QA")
                        check(a.account.state.value.user != null)
                        check(a.settings.currentProfileId != guest)
                        check(a.library.getProgress("movie:local") == null)
                        a.account.saveProfile(null, "Luna", "fox")
                        val profile = a.settings.viewerProfiles.first().first { it.name == "Luna" }
                        check(profile.avatarId == "fox"); a.settings.selectProfile(profile.id)
                    }
                    verify("Vinculación dentro de la app: espera, revisión, aprobación y consumo") {
                        b.account.startDeviceLink("TV QA")
                        val code = checkNotNull(b.account.state.value.link).code
                        check(HavenDeviceCode.parse("HAVEN:LINK:$code") == code)
                        check(!b.account.pollDeviceLink())
                        a.account.previewDevice(code); check(a.account.state.value.preview?.name == "TV QA")
                        a.account.approveDevice(); check(b.account.pollDeviceLink())
                        check(a.account.state.value.user?.id == b.account.state.value.user?.id)
                        val profile = b.settings.viewerProfiles.first().first { it.name == "Luna" }
                        check(profile.avatarId == "fox"); b.settings.selectProfile(profile.id)
                    }
                    verify("Room y transporte nativo sincronizan minuto exacto, Mi lista y vistos") {
                        a.library.toggleFavorite(Favorite("series@pelisplus:qa", FavoriteKind.VOD, "Serie QA"))
                        a.library.saveProgress(WatchProgress("series@pelisplus:qa", "series@pelisplus:qa:s2:e4", 300000, 1200000, 200))
                        a.library.markEpisodeWatched("series@pelisplus:qa", "series@pelisplus:qa:s2:e3", true)
                        a.account.syncLibrary(); b.account.syncLibrary()
                        check(b.library.getProgress("series@pelisplus:qa")?.positionMs == 300000L)
                        check(b.library.isFavorite("series@pelisplus:qa"))
                        check(b.library.observeCompletedEpisodes("series@pelisplus:qa").first().contains("series@pelisplus:qa:s2:e3"))
                    }
                    verify("Otra cuenta no puede modificar perfiles ajenos; revocación y salida conservan el invitado") {
                        val challenge = c.account.googleChallenge(); c.account.signInGoogle(challenge.id, "qa-google-bob", "Otro móvil QA")
                        check(runCatching { c.account.saveProfile(a.settings.currentProfileId, "No autorizado", "cat") }.isFailure)
                        b.account.refreshDevices()
                        val mobile = b.account.state.value.devices.first { it.name == "Móvil QA" }
                        b.account.revokeDevice(mobile.id)
                        check(runCatching { a.account.refresh() }.isFailure)
                        a.account.signOut()
                        check(a.settings.currentProfileId == guest)
                        check(a.settings.activeProfile.first().avatarId == "bear")
                        check(a.library.getProgress("movie:local")?.positionMs == 123000L)
                        check(a.account.state.value.user == null)
                    }
                }
            } catch (error: Exception) { failure = "${error.javaClass.simpleName}: ${error.message}" }
            val report = JSONObject().put("passed", failure == null).put("checks", checks).put("error", failure)
            withContext(Dispatchers.IO) { File(filesDir, "identity-qa.json").writeText(report.toString(2)) }
            view.text = report.toString(2)
        }
    }
}
