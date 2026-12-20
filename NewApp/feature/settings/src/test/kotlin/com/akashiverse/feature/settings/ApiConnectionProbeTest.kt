package com.akashiverse.feature.settings

import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiConnectionProbeTest {
    @Test fun `health endpoint retains full proxy prefix and encoded path`() {
        assertEquals("https://example.test/haven%20api/health",
            ApiConnectionProbe.healthEndpoint(" https://example.test/haven%20api/ ")?.toString())
        assertEquals("http://127.0.0.1:5555/health",
            ApiConnectionProbe.healthEndpoint("http://127.0.0.1:5555")?.toString())
        listOf("ftp://example.test", "http://", "https://u:secret@example.test/", "https://example.test/?key=secret")
            .forEach { assertNull(ApiConnectionProbe.healthEndpoint(it)) }
    }

    @Test fun `accepts haven health shape and rejects unrelated success bodies`() {
        assertTrue(ApiConnectionProbe.isHealthyResponse(HEALTH))
        listOf("<html>ok</html>", "{}", "{\"success\":true,\"status\":\"ok\"}",
            "{\"success\":true,\"status\":\"ok\",\"uptimeSec\":\"3\"}",
            "{\"success\":false,\"status\":\"ok\",\"uptimeSec\":3}")
            .forEach { assertFalse(ApiConnectionProbe.isHealthyResponse(it)) }
    }

    @Test fun `uses monotonic elapsed time and always disconnects`() = runBlocking {
        val response = Response(HEALTH)
        val times = ArrayDeque(listOf(1_000_000_000L, 1_123_000_000L))
        val result = ApiConnectionProbe({ response }, { times.removeFirst() }).check("http://localhost/haven")
        assertEquals("API disponible · 123 ms", result)
        assertTrue(response.disconnected)
        assertFalse(response.instanceFollowRedirects)
        assertTrue(response.connectTimeout in 1..8_000)
        assertTrue(response.readTimeout in 1..8_000)
    }

    @Test fun `rejects HTML redirects oversized responses and server failures`() = runBlocking {
        val responses = listOf(
            Response("<html>ok</html>", type = "text/html"),
            Response(HEALTH, type = "text/html"),
            Response(HEALTH, code = 302),
            Response(HEALTH, code = 503),
            Response(" ".repeat(16_385) + HEALTH),
        )
        for (response in responses) {
            assertFalse(ApiConnectionProbe({ response }).check("http://localhost").startsWith("API disponible"))
            assertTrue(response.disconnected)
        }
    }

    @Test fun `exceptions never expose server URLs or credentials`() = runBlocking {
        val result = ApiConnectionProbe({ throw IOException("https://secret:token@private.test/video") })
            .check("http://localhost")
        assertEquals("Sin respuesta de la API configurada", result)
    }

    @Test fun `cancelling a request disconnects its blocking transport`() = runBlocking {
        val entered = CountDownLatch(1)
        val released = CountDownLatch(1)
        val response = object : Response(HEALTH) {
            override fun getResponseCode(): Int {
                entered.countDown()
                check(released.await(2, TimeUnit.SECONDS))
                return 200
            }
            override fun disconnect() { super.disconnect(); released.countDown() }
        }
        val request = async(Dispatchers.Default) { ApiConnectionProbe({ response }).check("http://localhost") }
        try {
            assertTrue(withContext(Dispatchers.IO) { entered.await(2, TimeUnit.SECONDS) })
            request.cancelAndJoin()
            assertTrue(request.isCancelled)
            assertTrue(response.disconnected)
        } finally {
            released.countDown()
        }
    }

    @Test fun `debrid verify endpoint requires https except loopback`() {
        assertEquals(
            "https://example.test/api/v1/debrid/verify",
            ApiConnectionProbe.debridVerifyEndpoint("https://example.test/")?.toString(),
        )
        assertEquals(
            "http://127.0.0.1:5555/api/v1/debrid/verify",
            ApiConnectionProbe.debridVerifyEndpoint("http://127.0.0.1:5555")?.toString(),
        )
        assertNull(ApiConnectionProbe.debridVerifyEndpoint("http://remote.example.test"))
        assertNull(ApiConnectionProbe.debridVerifyEndpoint("https://user:pass@example.test"))
    }

    @Test fun `debrid verify response parses premium account and 401 failures`() {
        val ok = ApiConnectionProbe.parseDebridVerifyResponse(
            200,
            """{"success":true,"account":{"username":"akashi","isPremium":true,"premiumDaysLeft":30}}""",
        )
        assertTrue(ok is RealDebridVerifyResult.Verified)
        assertEquals("Premium · akashi (30 días)", (ok as RealDebridVerifyResult.Verified).statusLabel)

        val bad = ApiConnectionProbe.parseDebridVerifyResponse(401, """{"success":false,"error":"Token inválido"}""")
        assertTrue(bad is RealDebridVerifyResult.Failed)
        assertTrue((bad as RealDebridVerifyResult.Failed).message.contains("inválido", ignoreCase = true))
    }

    private open class Response(
        private val body: String,
        private val code: Int = 200,
        private val type: String = "application/json; charset=utf-8",
    ) : HttpURLConnection(URL("http://localhost")) {
        @Volatile var disconnected = false
        override fun connect() = Unit
        override fun disconnect() { disconnected = true }
        override fun usingProxy() = false
        override fun getResponseCode() = code
        override fun getContentType() = type
        override fun getInputStream() = ByteArrayInputStream(body.toByteArray())
    }

    private companion object {
        const val HEALTH = "{\"success\":true,\"status\":\"ok\",\"uptimeSec\":42,\"activePages\":0}"
    }
}
