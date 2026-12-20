package com.akashiverse.iptv.source

import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.PlaylistSource
import com.akashiverse.core.model.PlaylistSourceKind
import com.akashiverse.core.network.OkHttpFactory
import com.akashiverse.iptv.parser.M3uParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/** Obtiene listas por red, archivo local o texto pegado. Parsea en streaming. */
class PlaylistLoader(
    private val okHttpClient: OkHttpClient = OkHttpFactory.create(),
) {
    suspend fun load(source: PlaylistSource): List<Channel> = withContext(Dispatchers.IO) {
        when (source.kind) {
            PlaylistSourceKind.REMOTE_URL -> {
                val url = source.url ?: return@withContext emptyList()
                val request = Request.Builder().url(url).build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList()
                    val body = response.body ?: return@use emptyList()
                    body.charStream().buffered().use { M3uParser.parse(it).toList() }
                }
            }
            PlaylistSourceKind.LOCAL_FILE -> {
                val path = source.filePath ?: return@withContext emptyList()
                File(path).bufferedReader().use { M3uParser.parse(it).toList() }
            }
            PlaylistSourceKind.RAW_TEXT -> {
                M3uParser.parse(source.rawText.orEmpty().lineSequence()).toList()
            }
        }
    }
}
