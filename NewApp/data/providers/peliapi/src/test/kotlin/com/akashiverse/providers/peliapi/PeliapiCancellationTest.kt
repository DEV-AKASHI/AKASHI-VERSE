package com.akashiverse.providers.peliapi

import java.lang.reflect.Proxy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class PeliapiCancellationTest {
    @Test
    fun `cancelar preflight no dispara mas peticiones a proveedores`() = runBlocking {
        val calls = mutableListOf<String>()
        val api = Proxy.newProxyInstance(
            PeliapiApi::class.java.classLoader,
            arrayOf(PeliapiApi::class.java),
        ) { _, method, _ ->
            calls += method.name
            if (method.name == "info") return@newProxyInstance ApiEnvelope(success = true,
                data = InfoDto(slug = "demo", title = "Demo", type = "movie"))
            if (method.name == "preflight") throw CancellationException("cancelled")
            throw AssertionError("Unexpected request: ${method.name}")
        } as PeliapiApi
        try {
            PeliapiProvider(api).getStreamSources("movie:demo")
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertEquals(listOf("info", "preflight"), calls)
        }
    }
}
