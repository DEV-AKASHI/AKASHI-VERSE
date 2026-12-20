package com.akashiverse.providers.registry

import com.akashiverse.core.model.CatalogSection
import com.akashiverse.core.model.MediaDetail
import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.ProviderInfo
import com.akashiverse.core.model.StreamSource
import com.akashiverse.providers.api.ContentProvider
import com.akashiverse.providers.api.ProviderErrorCode
import com.akashiverse.providers.api.ProviderException
import kotlinx.coroutines.CancellationException

/**
 * Registro dinámico con proveedor activo, prioridades y fallback.
 *
 * Prioridad menor = mayor preferencia. Si el proveedor activo falla o devuelve una lista vacía,
 * se prueba el resto de proveedores habilitados en orden de prioridad.
 */
class ProviderRegistry(initialProviders: List<ContentProvider> = emptyList()) {

    private data class Entry(
        val provider: ContentProvider,
        var priority: Int,
        var enabled: Boolean = true,
    )

    private val lock = Any()
    private val entries = LinkedHashMap<String, Entry>()
    private var activeId: String? = null

    init {
        initialProviders.forEach { register(it) }
    }

    /** Registra o reemplaza un proveedor por su id. */
    fun register(provider: ContentProvider, priority: Int = DEFAULT_PRIORITY) {
        require(provider.info.id.isNotBlank()) { "El id del proveedor no puede estar vacío" }
        synchronized(lock) {
            entries[provider.info.id] = Entry(provider, priority)
            if (activeId == null) activeId = provider.info.id
        }
    }

    /** Quita un proveedor del registro. */
    fun unregister(providerId: String): Boolean = synchronized(lock) {
        val removed = entries.remove(providerId) != null
        if (activeId == providerId) activeId = entries.keys.firstOrNull()
        removed
    }

    /** Activa o desactiva un proveedor sin borrarlo. */
    fun setEnabled(providerId: String, enabled: Boolean): Boolean = synchronized(lock) {
        entries[providerId]?.let {
            it.enabled = enabled
            if (!enabled && activeId == providerId) {
                activeId = candidatesLocked().firstOrNull()?.info?.id
            }
            true
        } ?: false
    }

    /** Cambia la prioridad de un proveedor. Menor valor = primero. */
    fun setPriority(providerId: String, priority: Int): Boolean = synchronized(lock) {
        entries[providerId]?.let {
            it.priority = priority
            true
        } ?: false
    }

    /** Fija el proveedor preferido, o lo limpia con null. */
    fun setActive(providerId: String?): Boolean = synchronized(lock) {
        if (providerId == null) {
            activeId = null
            true
        } else {
            val entry = entries[providerId]
            if (entry?.enabled == true) {
                activeId = providerId
                true
            } else {
                false
            }
        }
    }

    /** Estado actual de los proveedores registrados. */
    fun providers(): List<ProviderInfo> = synchronized(lock) {
        entries.values.map { it.provider.info.copy(isEnabled = it.enabled) }
    }

    /** Proveedor activo, si está habilitado. */
    fun activeProvider(): ContentProvider? = synchronized(lock) {
        activeId?.let { id -> entries[id]?.takeIf { it.enabled }?.provider }
    }

    suspend fun homeCatalog(): Result<List<CatalogSection>> = firstSuccessful { it.getHomeCatalog() }

    suspend fun search(query: String, page: Int = 1): Result<List<MediaItem>> =
        firstSuccessful { it.search(query, page) }

    suspend fun discover(
        type: MediaType? = null,
        genre: String? = null,
        year: Int? = null,
        sort: String? = null,
        page: Int = 1,
    ): Result<List<MediaItem>> = firstSuccessful { it.discover(type, genre, year, sort, page) }

    suspend fun getDetail(mediaId: String): Result<MediaDetail> =
        firstSuccessful { it.getDetail(mediaId) }

    suspend fun getStreamSources(episodeIdOrMediaId: String): Result<List<StreamSource>> =
        firstSuccessful { it.getStreamSources(episodeIdOrMediaId) }

    suspend fun resolvePreviewUrl(
        title: String,
        type: MediaType,
        year: Int? = null,
    ): String? {
        val providers = synchronized(lock) { candidatesLocked() }
        for (provider in providers) {
            val found = runCatching { provider.resolvePreviewUrl(title, type, year) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    private fun candidatesLocked(): List<ContentProvider> {
        val enabled = entries.values.filter { it.enabled }
        val active = activeId?.let { id -> enabled.firstOrNull { it.provider.info.id == id } }
        val rest = enabled
            .filter { it.provider.info.id != active?.provider?.info?.id }
            .sortedWith(compareBy<Entry> { it.priority }.thenBy { it.provider.info.id })
        return (listOfNotNull(active) + rest).map { it.provider }
    }

    private fun candidates(): List<ContentProvider> = synchronized(lock) { candidatesLocked() }

    private suspend fun <T> firstSuccessful(block: suspend (ContentProvider) -> Result<T>): Result<T> {
        val candidates = candidates()
        if (candidates.isEmpty()) {
            return Result.failure(
                ProviderException(
                    "Estamos teniendo dificultades con la conexión del servidor de Haven API.",
                    ProviderErrorCode.UNSUPPORTED,
                ),
            )
        }

        var lastFailure: Throwable? = null
        var lastSuccess: Result<T>? = null

        for (provider in candidates) {
            val result = try {
                block(provider)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                Result.failure(error)
            }

            if (result.isSuccess) {
                val value = result.getOrNull()
                if (value == null || (value is Collection<*> && value.isEmpty())) {
                    lastSuccess = result
                    continue
                }
                return result
            }
            lastFailure = result.exceptionOrNull()
        }

        return lastSuccess ?: Result.failure(
            lastFailure ?: ProviderException(
                "Estamos teniendo dificultades con la conexión del servidor. Intenta de nuevo en unos momentos.",
                ProviderErrorCode.UNKNOWN,
            ),
        )
    }

    companion object {
        const val DEFAULT_PRIORITY: Int = 100
    }
}
