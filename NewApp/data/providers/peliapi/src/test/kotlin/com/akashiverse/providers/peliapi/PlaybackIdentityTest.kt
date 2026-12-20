package com.akashiverse.providers.peliapi

import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackIdentityTest {
    @Test
    fun fallbackRejectsCandidateWhoseDetailBelongsToAnotherMovie() {
        val (streams, requests) = fallbackScenario(title = "Different Movie")
        assertTrue("A different movie must never be played as recovery", streams.isEmpty())
        assertEquals(0, requests)
    }

    @Test
    fun fallbackRejectsAnotherReleaseOfTheSameTitle() {
        val (streams, requests) = fallbackScenario(year = "1998")
        assertTrue(streams.isEmpty())
        assertEquals(0, requests)
    }

    @Test
    fun fallbackKeepsTheWorkingSourceWhenTheDetailMatches() {
        val (streams, requests) = fallbackScenario()
        assertEquals(1, streams.size)
        assertEquals(1, requests)
    }

    private fun fallbackScenario(title: String = "Selected Movie", year: String = "2023") = runBlocking {
        var suppliedServerRequests = 0
        val api = Proxy.newProxyInstance(
            PeliapiApi::class.java.classLoader,
            arrayOf(PeliapiApi::class.java),
        ) { _, method, args ->
            when (method.name) {
                "info" -> ApiEnvelope(success = true, data = if (args!![0] == "original") {
                    InfoDto(slug = "original", title = "Selected Movie", type = "movie", year = "2023")
                } else {
                    InfoDto(slug = "candidate", title = title, type = "movie", year = year,
                        servers = listOf(ServerDto(embedUrl = "https://cdn.example/wrong.mp4")))
                })
                "search" -> ApiEnvelope(success = true, data = listOf(MediaItemDto(
                    slug = "candidate", title = "Selected Movie", type = "movie", year = 2023, provider = "other",
                )))
                "preflight" -> {
                    val request = args!![0] as PreflightRequestDto
                    val servers = if (request.servers.isNullOrEmpty()) emptyList() else {
                        suppliedServerRequests++
                        listOf(PreflightServerDto(directUrl = "https://cdn.example/wrong.mp4"))
                    }
                    ApiEnvelope(success = true, data = PreflightDto(servers = servers))
                }
                else -> throw AssertionError("Unexpected request: ${method.name}")
            }
        } as PeliapiApi

        val result = PeliapiProvider(api).getStreamSources("movie@primary:original").getOrThrow()
        result to suppliedServerRequests
    }
}
