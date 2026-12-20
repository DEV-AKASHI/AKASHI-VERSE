package com.akashiverse.iptv.source

import com.akashiverse.core.model.Channel

/** Caché en memoria por fuente. Sin persistencia ni listas incluidas en el repositorio. */
class PlaylistCache {
    private data class Entry(val channels: List<Channel>, val loadedAtMs: Long)

    private val lock = Any()
    private val entries = LinkedHashMap<String, Entry>()

    fun get(id: String, ttlMs: Long): List<Channel>? = synchronized(lock) {
        val entry = entries[id]
        when {
            entry == null -> null
            System.currentTimeMillis() - entry.loadedAtMs > ttlMs -> {
                entries.remove(id)
                null
            }
            else -> entry.channels
        }
    }

    fun put(id: String, channels: List<Channel>) {
        synchronized(lock) {
            entries[id] = Entry(channels, System.currentTimeMillis())
        }
    }

    fun invalidate(id: String) {
        synchronized(lock) { entries.remove(id) }
    }

    fun clear() {
        synchronized(lock) { entries.clear() }
    }
}
