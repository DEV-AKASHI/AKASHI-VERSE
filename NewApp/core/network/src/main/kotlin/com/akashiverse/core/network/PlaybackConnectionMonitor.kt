package com.akashiverse.core.network

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import com.akashiverse.core.model.PlaybackNetwork
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update

/** Local network information, never a claim that an API or a stream is reachable. */
data class PlaybackConnectionStatus(
    val network: PlaybackNetwork,
    val label: String,
    val isMetered: Boolean,
    val isVpn: Boolean,
    val isTelevision: Boolean,
)

@Singleton
class PlaybackConnectionMonitor @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val uiMode = context.getSystemService(UiModeManager::class.java)
    private val issues = MutableStateFlow<Map<String, String>>(emptyMap())

    val lastPlaybackIssues: StateFlow<Map<String, String>> = issues.asStateFlow()

    /** Cold: registration exists only while collected, and cleanup always unregisters it. */
    val status: Flow<PlaybackConnectionStatus> = callbackFlow {
        val manager = connectivity
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(snapshot()) }
            override fun onLost(network: Network) { trySend(snapshot()) }
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(snapshot())
            }
            override fun onBlockedStatusChanged(network: Network, blocked: Boolean) { trySend(snapshot()) }
        }
        var registered = false
        try {
            manager?.registerNetworkCallback(
                NetworkRequest.Builder().clearCapabilities().build(), callback, Handler(Looper.getMainLooper()),
            )
            registered = manager != null
            trySend(snapshot())
        } catch (_: SecurityException) {
            trySend(unknownStatus())
        }
        awaitClose {
            if (registered) manager?.unregisterNetworkCallback(callback)
        }
    }.conflate().distinctUntilChanged().flowOn(Dispatchers.Main.immediate)

    fun currentNetwork(): PlaybackNetwork = snapshot().network

    /** Only fixed public copy is retained; exception text, URLs and credentials are discarded. */
    fun recordIssue(profileId: String, message: String) {
        if (profileId.isBlank()) return
        val safeMessage = message.takeIf { it in SAFE_MESSAGES } ?: DEFAULT_ISSUE
        issues.update { it + (profileId to safeMessage) }
    }

    private fun isTelevision(): Boolean = uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION

    private fun unknownStatus() = PlaybackConnectionStatus(
        PlaybackNetwork.OTHER, "Red no disponible", false, false, isTelevision(),
    )

    private fun snapshot(): PlaybackConnectionStatus {
        return try {
            val manager = connectivity ?: return unknownStatus()
            val tv = isTelevision()
            val default = manager.activeNetwork
            // A LAN/USB network may have no default internet route at all.
            val active = default ?: manager.allNetworks.firstOrNull()
            val capabilities = active?.let { manager.getNetworkCapabilities(it) }
            if (active == null) {
                PlaybackConnectionStatus(PlaybackNetwork.OFFLINE, "Sin conexión de red", false, false, tv)
            } else {
                val vpn = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                // Android normally merges underlying transports into VPN capabilities.
                // If the VPN hides them, conservatively inspect the other local networks.
                val transports = when {
                    vpn && capabilities?.hasPhysicalTransport() != true ->
                        manager.allNetworks.mapNotNull(manager::getNetworkCapabilities)
                            .filterNot { it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }
                    else -> listOfNotNull(capabilities)
                }
                val mobile = transports.any { it.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) }
                val wifi = transports.any { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }
                val metered = if (default != null) manager.isActiveNetworkMetered
                    else capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true
                val network = when {
                    mobile -> PlaybackNetwork.MOBILE
                    tv -> PlaybackNetwork.TV
                    wifi -> PlaybackNetwork.WIFI
                    else -> PlaybackNetwork.OTHER
                }
                val transportLabel = when {
                    mobile -> "Datos móviles"
                    wifi -> "Wi-Fi"
                    transports.any { it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) } -> "Ethernet"
                    else -> "Otra red"
                }
                val label = listOfNotNull(
                    "TV".takeIf { tv }, transportLabel,
                    "Uso medido".takeIf { metered }, "VPN".takeIf { vpn },
                ).joinToString(" · ")
                PlaybackConnectionStatus(network, label, metered, vpn, tv)
            }
        } catch (_: SecurityException) {
            unknownStatus()
        }
    }

    private fun NetworkCapabilities.hasPhysicalTransport(): Boolean =
        hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)

    private companion object {
        const val DEFAULT_ISSUE = "No se pudo reproducir el contenido"
        val SAFE_MESSAGES = setOf(
            DEFAULT_ISSUE,
            "No se pudo conectar con la fuente",
            "La reproducción se interrumpió",
            "El formato de video no es compatible",
            "Se agotó el tiempo de espera",
        )
    }
}
