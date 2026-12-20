package com.akashiverse.core.model

data class PortableFavorite(val id: String, val title: String, val imageUrl: String? = null)
data class PortableProgress(val mediaId: String, val episodeId: String?, val positionMs: Long, val durationMs: Long, val updatedAt: Long)
data class PortableWatchedEpisode(val mediaId: String, val episodeId: String)
data class PublicLibrarySnapshot(
    val favorites: List<PortableFavorite> = emptyList(),
    val history: List<PortableProgress> = emptyList(),
    val watched: List<PortableWatchedEpisode> = emptyList(),
) {
    fun normalized(): PublicLibrarySnapshot = copy(
        favorites = favorites.filter { isPortableMediaId(it.id) && it.title.isNotBlank() }
            .distinctBy { it.id }.sortedBy { it.id },
        history = history.filter { isPortableMediaId(it.mediaId) && (it.episodeId == null || isPortableMediaId(it.episodeId)) }
            .distinctBy { it.mediaId }.sortedBy { it.mediaId },
        watched = watched.filter { isPortableMediaId(it.mediaId) && isPortableMediaId(it.episodeId) }
            .distinct().sortedWith(compareBy({ it.mediaId }, { it.episodeId })),
    )
}

private val portableIdPattern = Regex("(?:[a-z][a-z0-9_-]*:)?(?:movie|series|anime)(?:@[a-z0-9_-]+)?:[^\\s]+", RegexOption.IGNORE_CASE)

fun isPortableMediaId(id: String): Boolean = id.length <= 512 &&
    !id.startsWith("explore:", true) && portableIdPattern.matches(id)

/** Three-way merge preserves remote removals and local edits made while a request was in flight. */
fun mergePublicLibraries(base: PublicLibrarySnapshot, local: PublicLibrarySnapshot, remote: PublicLibrarySnapshot): PublicLibrarySnapshot {
    fun <T> merge(old: List<T>, changed: List<T>, incoming: List<T>, key: (T) -> String): List<T> {
        val a = old.associateBy(key); val b = changed.associateBy(key); val c = incoming.associateBy(key)
        return (a.keys + b.keys + c.keys).mapNotNull { id -> if (b[id] != a[id]) b[id] else c[id] }
    }
    return PublicLibrarySnapshot(
        merge(base.favorites, local.favorites, remote.favorites) { it.id },
        merge(base.history, local.history, remote.history) { it.mediaId },
        merge(base.watched, local.watched, remote.watched) { "${it.mediaId}\n${it.episodeId}" },
    ).normalized()
}

data class LibrarySyncState(
    val linked: Boolean = false, val syncing: Boolean = false, val pairingCode: String? = null,
    val pairingExpiresAtMs: Long? = null, val lastSyncedAtMs: Long? = null, val message: String? = null,
)
