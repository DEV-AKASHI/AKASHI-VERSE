package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import org.junit.Assert.*
import org.junit.Test

class PlaybackOwnershipTest {
    @Test fun `old movie session cannot save or stop the newer movie on the shared controller`() {
        val first = StreamSource("https://cdn.test/first.mp4", format = StreamFormat.MP4)
        val second = first.copy(url = "https://cdn.test/second.mp4")
        assertFalse(ownsPlaybackSource(first, second))
        assertFalse(ownsPlaybackSource(first, null))
        assertTrue(ownsPlaybackSource(first, first.copy(quality = "1080p")))
        assertFalse(ownsPlaybackSource(first, first.copy(headers = mapOf("Referer" to "another-session"))))
    }
}
