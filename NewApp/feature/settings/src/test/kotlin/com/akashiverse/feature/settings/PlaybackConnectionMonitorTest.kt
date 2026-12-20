package com.akashiverse.feature.settings

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.akashiverse.core.model.PlaybackNetwork
import com.akashiverse.core.network.PlaybackConnectionMonitor
import com.akashiverse.core.testing.MainDispatcherRule
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Rule

class PlaybackConnectionMonitorTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val context = mockk<Context>()
    private val connectivity = mockk<ConnectivityManager>()
    private val uiMode = mockk<UiModeManager>()
    private val network = mockk<Network>()
    private val capabilities = mockk<NetworkCapabilities>()

    private fun monitor(tv: Boolean = false, transport: Int = NetworkCapabilities.TRANSPORT_WIFI): PlaybackConnectionMonitor {
        every { context.getSystemService(ConnectivityManager::class.java) } returns connectivity
        every { context.getSystemService(UiModeManager::class.java) } returns uiMode
        every { uiMode.currentModeType } returns if (tv) Configuration.UI_MODE_TYPE_TELEVISION else Configuration.UI_MODE_TYPE_NORMAL
        every { connectivity.activeNetwork } returns network
        every { connectivity.allNetworks } returns arrayOf(network)
        every { connectivity.getNetworkCapabilities(network) } returns capabilities
        every { connectivity.isActiveNetworkMetered } returns false
        every { capabilities.hasTransport(any()) } answers { firstArg<Int>() == transport }
        every { capabilities.hasCapability(any()) } returns false
        return PlaybackConnectionMonitor(context)
    }

    @Test fun `identifies wifi mobile TV other and offline without requiring validated internet`() {
        assertEquals(PlaybackNetwork.WIFI, monitor().currentNetwork())
        assertEquals(PlaybackNetwork.MOBILE, monitor(transport = NetworkCapabilities.TRANSPORT_CELLULAR).currentNetwork())
        assertEquals(PlaybackNetwork.TV, monitor(tv = true).currentNetwork())
        assertEquals(PlaybackNetwork.MOBILE, monitor(tv = true, transport = NetworkCapabilities.TRANSPORT_CELLULAR).currentNetwork())
        assertEquals(PlaybackNetwork.OTHER, monitor(transport = NetworkCapabilities.TRANSPORT_ETHERNET).currentNetwork())
        every { connectivity.activeNetwork } returns null
        every { connectivity.allNetworks } returns emptyArray()
        assertEquals(PlaybackNetwork.OFFLINE, PlaybackConnectionMonitor(context).currentNetwork())
    }

    @Test fun `local network with no internet route remains connected`() {
        val monitor = monitor()
        every { connectivity.activeNetwork } returns null
        assertEquals(PlaybackNetwork.WIFI, monitor.currentNetwork())
    }

    @Test fun `VPN honors cellular underlying transport`() {
        val monitor = monitor(transport = NetworkCapabilities.TRANSPORT_CELLULAR)
        every { capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) } returns true
        assertEquals(PlaybackNetwork.MOBILE, monitor.currentNetwork())
    }

    @Test fun `missing permission reports unknown instead of claiming offline`() {
        val monitor = monitor()
        every { connectivity.activeNetwork } throws SecurityException("permission denied")
        assertEquals(PlaybackNetwork.OTHER, monitor.currentNetwork())
    }

    @Test fun `issues stay scoped to profiles and arbitrary private text is discarded`() {
        val monitor = monitor()
        monitor.recordIssue("one", "La reproducción se interrumpió")
        monitor.recordIssue("two", "https://secret:token@source.test/video?signature=private")
        monitor.recordIssue("", "No se pudo conectar con la fuente")
        assertEquals(mapOf(
            "one" to "La reproducción se interrumpió",
            "two" to "No se pudo reproducir el contenido",
        ), monitor.lastPlaybackIssues.value)
        monitor.recordIssue("one", "No se pudo conectar con la fuente")
        assertEquals("No se pudo conectar con la fuente", monitor.lastPlaybackIssues.value["one"])
    }
}
