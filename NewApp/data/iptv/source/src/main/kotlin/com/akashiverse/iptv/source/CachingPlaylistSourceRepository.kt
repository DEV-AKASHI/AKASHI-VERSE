package com.akashiverse.iptv.source

import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.PlaylistSource
import kotlinx.coroutines.CancellationException

/** Repositorio con caché temporal; el refrescado periódico se decidirá después. */
class CachingPlaylistSourceRepository(
    private val loader: PlaylistLoader = PlaylistLoader(),
    private val cache: PlaylistCache = PlaylistCache(),
    private val ttlMs: Long = DEFAULT_TTL_MS,
) : PlaylistSourceRepository {

    override suspend fun load(source: PlaylistSource): Result<List<Channel>> = try {
        val cached = cache.get(source.id, ttlMs)
        if (cached != null) return Result.success(cached)

        val channels = loader.load(source)
        if (channels.isNotEmpty()) cache.put(source.id, channels)
        Result.success(channels)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Throwable) {
        Result.failure(error)
    }

    fun invalidate(sourceId: String) = cache.invalidate(sourceId)

    companion object {
        const val DEFAULT_TTL_MS: Long = 30L * 60L * 1_000L
    }
}
