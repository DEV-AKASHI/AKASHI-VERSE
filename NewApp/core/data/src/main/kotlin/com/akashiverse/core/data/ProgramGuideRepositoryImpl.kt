package com.akashiverse.core.data

import android.content.Context
import com.akashiverse.core.domain.repository.ProgramGuideRepository
import com.akashiverse.core.model.ProgramGuideState
import com.akashiverse.iptv.parser.XmlTvParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.PushbackInputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgramGuideRepositoryImpl @Inject constructor(@ApplicationContext context: Context, client: OkHttpClient) : ProgramGuideRepository {
    private val preferences = context.getSharedPreferences("haven_program_guide", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(ProgramGuideState(url = preferences.getString("url", "").orEmpty()))
    override val state = mutable.asStateFlow()
    private val mutex = Mutex()
    private val http = client.newBuilder().callTimeout(20, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).build()

    override suspend fun configure(url: String) {
        val clean = url.trim()
        require(clean.isEmpty() || runCatching { URI(clean).let {
            it.scheme.equals("https", true) && !it.host.isNullOrBlank() && it.userInfo == null && it.fragment == null
        } }.getOrDefault(false)) { "Escribe la URL HTTPS de tu guía XMLTV" }
        mutex.withLock {
            preferences.edit().putString("url", clean).apply()
            mutable.value = ProgramGuideState(url = clean)
        }
        if (clean.isNotEmpty()) refresh(force = true)
    }

    override suspend fun refresh(force: Boolean) = withContext(Dispatchers.IO) {
        if (!mutex.tryLock()) return@withContext
        try {
            val before = mutable.value
            if (before.url.isBlank() || (!force && before.updatedAtMs?.let { System.currentTimeMillis() - it < 15 * 60_000L } == true)) return@withContext
            mutable.value = before.copy(refreshing = true, error = null)
            try {
                val programs = http.newCall(Request.Builder().url(before.url).build()).execute().use { response ->
                    check(response.isSuccessful) { "Guía no disponible" }
                    val body = checkNotNull(response.body)
                    require(body.contentLength() <= 8L * 1024 * 1024) { "Guía demasiado grande" }
                    val input = PushbackInputStream(body.byteStream(), 2)
                    val a = input.read(); val b = input.read()
                    if (b != -1) input.unread(b)
                    if (a != -1) input.unread(a)
                    val xml = if (a == 0x1f && b == 0x8b) GZIPInputStream(input) else input
                    XmlTvParser().parse(xml, System.currentTimeMillis())
                }
                ensureActive()
                mutable.value = before.copy(channels = programs.groupBy { it.channelId }, updatedAtMs = System.currentTimeMillis())
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                mutable.value = before.copy(error = "No se pudo actualizar la guía. Revisa la URL y vuelve a intentarlo.")
            } finally { mutable.value = mutable.value.copy(refreshing = false) }
        } finally { mutex.unlock() }
    }
}
