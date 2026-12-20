package com.akashiverse.core.data

import com.akashiverse.core.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveStreamHealthPolicyTest {

    @Test
    fun `rejects geo-blocked candidates and ranks HTTPS CDN above raw IP relays`() {
        val rawIpEspn = Channel(
            id = "raw-espn",
            name = "ESPN",
            url = "http://190.83.2.182:8090/play/a01/index.m3u8",
            group = "Deportes",
        )
        val geoBlocked = Channel(
            id = "geo-espn",
            name = "ESPN [Geo-blocked]",
            url = "https://cdn.example.com/espn/index.m3u8",
            group = "Deportes",
        )
        val healthyHttps = Channel(
            id = "iptv-redbull",
            name = "Red Bull TV",
            url = "https://rbmn-live.akamaized.net/hls/live/590964/BoRB-AT/master.m3u8",
            group = "Deportes",
        )

        assertTrue(LiveStreamHealthPolicy.isRawIpStreamUrl(rawIpEspn.url))
        assertTrue(LiveStreamHealthPolicy.isPrioritySportsChannel(rawIpEspn.name))
        assertTrue(LiveStreamHealthPolicy.isReliablePublicChannelCandidate(rawIpEspn))
        assertFalse(LiveStreamHealthPolicy.isReliablePublicChannelCandidate(geoBlocked))
        assertTrue(LiveStreamHealthPolicy.isReliablePublicChannelCandidate(healthyHttps))
        assertTrue(
            LiveStreamHealthPolicy.channelReliabilityScore(healthyHttps) >
                LiveStreamHealthPolicy.channelReliabilityScore(rawIpEspn),
        )
    }

    @Test
    fun `rejects ended playlists and DRM manifests while extracting AES-128 key uri`() {
        val live = "#EXTM3U\n#EXT-X-VERSION:3\n#EXTINF:6.0,\nseg1.ts"
        val endedVod = "#EXTM3U\n#EXTINF:6.0,\nseg1.ts\n#EXT-X-ENDLIST"
        val drm = "#EXTM3U\n#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"https://drm.example/key\"\n#EXTINF:6.0,\nseg1.ts"
        val aes = "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"https://keys.example/k.key\"\n#EXTINF:6.0,\nseg1.ts"

        assertTrue(LiveStreamHealthPolicy.isHealthyLiveHlsManifest(live))
        assertFalse(LiveStreamHealthPolicy.isHealthyLiveHlsManifest(endedVod))
        assertFalse(LiveStreamHealthPolicy.isHealthyLiveHlsManifest(drm))
        assertTrue(LiveStreamHealthPolicy.isHealthyLiveHlsManifest(aes))
        assertEquals("https://keys.example/k.key", LiveStreamHealthPolicy.extractAes128KeyUri(aes))
    }

    @Test
    fun `accepts MPEG-TS and fMP4 binary media bytes and rejects HTML error bodies`() {
        val tsBytes = byteArrayOf(0x47, 0x40, 0x11, 0x10)
        val mp4Bytes = byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
        val htmlBytes = "<!DOCTYPE html><html>Forbidden</html>".toByteArray()

        assertTrue(LiveStreamHealthPolicy.isBinaryMediaSegment(tsBytes, "video/mp2t"))
        assertTrue(LiveStreamHealthPolicy.isBinaryMediaSegment(mp4Bytes, "video/mp4"))
        assertFalse(LiveStreamHealthPolicy.isBinaryMediaSegment(htmlBytes, "text/html"))
        assertFalse(LiveStreamHealthPolicy.isBinaryMediaSegment(htmlBytes, "application/octet-stream"))
    }
}
