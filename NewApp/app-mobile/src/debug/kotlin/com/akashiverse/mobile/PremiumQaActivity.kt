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
import com.akashiverse.iptv.parser.XmlTvParser
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Isolated on-device integration checks. Never uses the production API or app preferences. */
class PremiumQaActivity : ComponentActivity() {
    private class IsolatedContext(base: Context, private val name: String) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(key: String, mode: Int) = super.getSharedPreferences("qa_${name}_$key", mode)
        override fun getDatabasePath(key: String): File = super.getDatabasePath("qa_${name}_$key")
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = TextView(this).apply { text = "Comprobando integración aislada…"; textSize = 20f }
        setContentView(view)
        lifecycleScope.launch {
            val checks = JSONArray()
            var failure: String? = null
            suspend fun verify(name: String, body: suspend () -> Unit) {
                body(); checks.put(name)
            }
            try {
                withContext(Dispatchers.IO) {
                    verify("XMLTV Android: horario real y rechazo de DTD") {
                        val now = XmlTvParser.timestamp("20261217120000 +0000")!!
                        val xml = """<tv><programme channel="qa" start="20261217110000 +0000" stop="20261217130000 +0000"><title>Noticias</title></programme></tv>"""
                        val parsed = XmlTvParser().parse(xml.byteInputStream(), now)
                        check(ProgramGuideState(channels = parsed.groupBy { it.channelId }).schedule("qa", now)?.current?.title == "Noticias")
                        check(runCatching { XmlTvParser().parse("<!DOCTYPE tv [<!ENTITY x 'bad'>]><tv/>".byteInputStream(), now) }.isFailure)
                        check(XmlTvParser.timestamp("20260230120000 +0000") == null)
                    }
                    data class Device(val settings: SettingsRepositoryImpl, val library: LibraryRepositoryImpl, val sync: LibrarySyncRepositoryImpl)
                    fun device(name: String): Device {
                        val ctx = IsolatedContext(this@PremiumQaActivity, name)
                        val settings = SettingsRepositoryImpl(ctx)
                        val configured = object : SettingsRepository by settings {
                            override val peliapiBaseUrl = flowOf("http://127.0.0.1:5564")
                        }
                        val db = DatabaseModule.provideDatabase(ctx)
                        val library = LibraryRepositoryImpl(db.favoriteDao(), db.watchHistoryDao(), db.episodeWatchDao(), configured, db.librarySyncDao())
                        return Device(settings, library, LibrarySyncRepositoryImpl(ctx, configured, library))
                    }
                    val name = System.currentTimeMillis().toString()
                    val a = device("${name}_a"); val b = device("${name}_b")
                    val movie = "movie@pelisplus:qa-film"
                    val series = "series@pelisplus:qa-series"
                    val episode = "$series:s1:e1"
                    a.library.toggleFavorite(Favorite(movie, FavoriteKind.VOD, "Película QA"))
                    a.library.saveProgress(WatchProgress(series, episode, 300_000, 1_200_000, 100))
                    a.library.markEpisodeWatched(series, episode, true)
                    a.library.toggleFavorite(Favorite("explore:movie:private", FavoriteKind.VOD, "Privado"))
                    b.library.toggleFavorite(Favorite("anime@animeflv:qa-anime", FavoriteKind.VOD, "Anime QA"))
                    verify("Vinculación real HTTP + Room: unión inicial y progreso") {
                        a.sync.createPairing()
                        val code = checkNotNull(a.sync.state.value.pairingCode) { a.sync.state.value.message.orEmpty() }
                        b.sync.join(code)
                        check(b.sync.state.value.linked) { b.sync.state.value.message.orEmpty() }
                        b.sync.synchronize(); a.sync.synchronize()
                        check(b.library.getProgress(series)?.positionMs == 300_000L) { b.sync.state.value.message.orEmpty() }
                        check(b.library.observeCompletedEpisodes(series).first().contains(episode))
                        check(a.library.isFavorite("anime@animeflv:qa-anime"))
                        check(!b.library.isFavorite("explore:movie:private"))
                    }
                    verify("Eliminación remota y continuación en el minuto cinco") {
                        b.library.removeFavorite(movie)
                        b.library.saveProgress(WatchProgress(series, episode, 360_000, 1_200_000, 200))
                        b.sync.synchronize(); a.sync.synchronize()
                        check(!a.library.isFavorite(movie))
                        check(a.library.getProgress(series)?.positionMs == 360_000L)
                    }
                    verify("Perfil aislado, recientes persistidos y desvinculación sin borrar biblioteca") {
                        a.settings.rememberChannel("qa-channel")
                        a.settings.createProfile("Otro QA")
                        val other = a.settings.viewerProfiles.first().first { it.name == "Otro QA" }
                        a.settings.selectProfile(other.id)
                        check(!a.library.isFavorite("anime@animeflv:qa-anime"))
                        check(a.settings.recentChannels.first().isEmpty())
                        a.settings.selectProfile(ViewerProfile.DEFAULT_ID)
                        check(a.settings.recentChannels.first() == listOf("qa-channel"))
                        b.sync.unlink()
                        check(!b.sync.state.value.linked)
                        check(b.library.getProgress(series)?.positionMs == 360_000L)
                    }
                }
            } catch (error: Exception) { failure = "${error.javaClass.simpleName}: ${error.message}" }
            val report = JSONObject().put("passed", failure == null).put("checks", checks).put("error", failure)
            withContext(Dispatchers.IO) { File(filesDir, "premium-qa.json").writeText(report.toString(2)) }
            view.text = report.toString(2)
        }
    }
}
