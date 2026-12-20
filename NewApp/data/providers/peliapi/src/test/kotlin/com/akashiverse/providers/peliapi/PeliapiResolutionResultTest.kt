package com.akashiverse.providers.peliapi

import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeliapiResolutionResultTest {
    @Test
    fun anApiResolutionWithNoSourcesDoesNotRepeatTheEntireCascade() = runBlocking {
        val calls = mutableListOf<String>()
        val api = Proxy.newProxyInstance(PeliapiApi::class.java.classLoader, arrayOf(PeliapiApi::class.java)) { _, method, _ ->
            calls += method.name
            when (method.name) {
                "info" -> ApiEnvelope(success = true, data = InfoDto(slug = "pati", title = "Pati", type = "series"))
                "preflight" -> ApiEnvelope(success = true, data = PreflightDto(resolutionHandled = true))
                else -> throw AssertionError("Unexpected repeated resolution: ${method.name}")
            }
        } as PeliapiApi
        val result = PeliapiProvider(api).getStreamSources("series@pelisplus:pati:s1:e2").getOrThrow()
        assertTrue(result.isEmpty())
        assertEquals(listOf("info", "preflight"), calls)
    }
}
