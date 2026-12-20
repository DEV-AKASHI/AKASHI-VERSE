package com.akashiverse.core.network

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceHeadersTest {
    private val client = OkHttpFactory.create().newBuilder().addInterceptor { chain ->
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(200).message("OK").body("".toResponseBody()).build()
    }.build()

    @Test fun preservesResolvedUserAgentAndReferer() {
        val request = Request.Builder().url("https://example.invalid/video.m3u8")
            .header("User-Agent", "Resolved-Player-Agent").header("Referer", "https://player.example/").build()
        client.newCall(request).execute().use { response ->
            assertEquals("Resolved-Player-Agent", response.request.header("User-Agent"))
            assertEquals("https://player.example/", response.request.header("Referer"))
        }
    }

    @Test fun suppliesDefaultUserAgentToApiRequests() {
        client.newCall(Request.Builder().url("https://example.invalid/api").build()).execute().use { response ->
            assertEquals(OkHttpFactory.DEFAULT_USER_AGENT, response.request.header("User-Agent"))
        }
    }
}
