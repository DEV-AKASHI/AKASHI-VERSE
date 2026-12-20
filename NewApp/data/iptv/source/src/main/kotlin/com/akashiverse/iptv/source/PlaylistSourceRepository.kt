package com.akashiverse.iptv.source

import com.akashiverse.core.model.Channel
import com.akashiverse.core.model.PlaylistSource

/** Contrato para obtener canales de una fuente M3U/M3U8. */
interface PlaylistSourceRepository {
    suspend fun load(source: PlaylistSource): Result<List<Channel>>
}
