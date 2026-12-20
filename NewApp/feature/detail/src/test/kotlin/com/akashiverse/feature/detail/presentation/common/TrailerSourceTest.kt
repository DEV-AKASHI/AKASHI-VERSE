package com.akashiverse.feature.detail.presentation.common

import com.akashiverse.core.model.StreamFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrailerSourceTest {
    @Test
    fun `native preview preserves signed stream queries and recognizes case insensitive paths`() {
        val signed = "https://cdn.example/trailer.M3U8?token=abc&expires=123#video"
        val source = directTrailerSource(signed)
        assertEquals(signed, source?.url)
        assertEquals(StreamFormat.HLS, source?.format)
        assertEquals(StreamFormat.MP4, directTrailerSource(" https://cdn.example/trailer.mp4 ")?.format)
    }

    @Test
    fun `page links are not passed to native preview as video streams`() {
        listOf(
            "https://www.youtube.com/watch?v=trailer",
            "https://youtu.be/trailer",
            "https://embed.example/player?url=trailer.mp4",
            "https://embed.example/player#trailer.mp4",
            "file:///tmp/trailer.mp4",
            "javascript:trailer.mp4",
            "https://",
            "",
        ).forEach { assertNull(it, directTrailerSource(it)) }
    }
}
