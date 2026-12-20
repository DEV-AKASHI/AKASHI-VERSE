package com.akashiverse.core.data

import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HavenEndpointDiscoveryTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `extracts public https url from GitHub Gist API payload`() {
        val payload = """
            {
              "id": "fd46e3847cbcc092735113c7ccff87aa",
              "files": {
                "haven-endpoint.json": {
                  "filename": "haven-endpoint.json",
                  "content": "{\"apiUrl\":\"https://roland-implemented-metropolitan-revenues.trycloudflare.com/\",\"updatedAt\":\"2026-12-18T04:36:35Z\"}"
                }
              }
            }
        """.trimIndent()

        assertEquals(
            "https://roland-implemented-metropolitan-revenues.trycloudflare.com",
            HavenEndpointDiscovery.extractApiUrlFromPayload(payload, json),
        )
    }

    @Test
    fun `extracts public https url from direct raw JSON payload`() {
        val payload = """{"apiUrl":"https://api.example.com/","updatedAt":"2026-12-18T05:00:00Z"}"""

        assertEquals(
            "https://api.example.com",
            HavenEndpointDiscovery.extractApiUrlFromPayload(payload, json),
        )
    }

    @Test
    fun `rejects non-https and local or private addresses in discovery payload`() {
        assertNull(
            HavenEndpointDiscovery.extractApiUrlFromPayload("""{"apiUrl":"http://192.168.1.223:5555"}""", json),
        )
        assertNull(
            HavenEndpointDiscovery.extractApiUrlFromPayload("""{"apiUrl":"https://127.0.0.1:5555"}""", json),
        )
        assertNull(
            HavenEndpointDiscovery.extractApiUrlFromPayload("""{"apiUrl":"http://evil.trycloudflare.com"}""", json),
        )
        assertNull(
            HavenEndpointDiscovery.extractApiUrlFromPayload("not-json", json),
        )
    }

    @Test
    fun `validates trusted discovery hosts strictly`() {
        assertTrue(HavenEndpointDiscovery.isTrustedDiscoveryUrl("https://api.github.com/gists/fd46e3847cbcc092735113c7ccff87aa"))
        assertTrue(HavenEndpointDiscovery.isTrustedDiscoveryUrl("https://gist.githubusercontent.com/DEV-AKASHI/abc/raw/haven-endpoint.json"))
        assertFalse(HavenEndpointDiscovery.isTrustedDiscoveryUrl("http://api.github.com/gists/abc"))
        assertFalse(HavenEndpointDiscovery.isTrustedDiscoveryUrl("https://evil.example.com/haven-endpoint.json"))
    }

    @Test
    fun `fetchDiscoveredApiUrl parses live HTTP response from GitHub Gist API`() {
        val gistJson = """
            {
              "files": {
                "haven-endpoint.json": {
                  "content": "{\"apiUrl\":\"https://fresh-tunnel-test.trycloudflare.com\"}"
                }
              }
            }
        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(gistJson.toResponseBody("application/json".toMediaType()))
                        .build()
                },
            )
            .build()

        val result = HavenEndpointDiscovery.fetchDiscoveredApiUrl(
            discoveryUrl = "https://api.github.com/gists/fd46e3847cbcc092735113c7ccff87aa",
            okHttpClient = client,
            json = json,
        )
        assertEquals("https://fresh-tunnel-test.trycloudflare.com", result)
    }
}
