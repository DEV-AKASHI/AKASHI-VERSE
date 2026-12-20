package com.akashiverse.providers.explore

import com.akashiverse.core.model.ExploreFeed
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ExploreProviderTest {

    @Test
    fun `getCatalog de XVideos hace fallback al espejo cuando primario falla`() = runTest {
        val requestedHosts = mutableListOf<String>()
        val client = clientWithHandler { url ->
            requestedHosts += url
            if (url.startsWith("https://www.xvideos.es")) {
                503 to ""
            } else {
                200 to listingHtml("/video.mirror1/1/0/mirror_item", "Mirror Item")
            }
        }

        val result = ExploreProvider(client).getCatalog(
            feed = ExploreFeed.TOP_DAY,
            page = 1,
            providerId = ExploreProvider.PROVIDER_ID,
        )
        assertTrue(result.isSuccess)
        val items = result.getOrThrow().first().items
        assertEquals(1, items.size)
        assertEquals("Mirror Item", items.first().title)
        assertEquals(
            listOf("https://www.xvideos.es/best", "https://www.xvideos.com/best"),
            requestedHosts,
        )
    }

    @Test
    fun `getCatalog de XVideos hace fallback al espejo cuando primario devuelve listado vacio`() = runTest {
        val requestedHosts = mutableListOf<String>()
        val client = clientWithHandler { url ->
            requestedHosts += url
            if (url.startsWith("https://www.xvideos.es")) {
                200 to "<html><body>sin tarjetas</body></html>"
            } else {
                200 to listingHtml("/video.mirror2/2/0/backup_item", "Backup Item")
            }
        }

        val result = ExploreProvider(client).getCatalog(
            feed = ExploreFeed.TOP_DAY,
            page = 1,
            providerId = ExploreProvider.PROVIDER_ID,
        )
        assertTrue(result.isSuccess)
        assertEquals("Backup Item", result.getOrThrow().first().items.first().title)
        assertEquals(2, requestedHosts.size)
    }

    @Test
    fun `getHomeCatalog combina resultados de multiples proveedores aunque uno falle`() = runTest {
        val client = clientWithHandler { url ->
            when {
                url.contains("xvideos.es") -> 503 to ""
                url.contains("xvideos.com") -> 200 to listingHtml("/video.xv1/1/0/xv_item", "XVideos Hit")
                url.contains("xnxx.com") -> 200 to xnxxListingHtml("/video-xn1/xn_item", "XNXX Hit")
                url.contains("eporner.com/api/v2/video/search") -> 200 to epornerJson("ep1", "Eporner Hit")
                else -> 404 to ""
            }
        }

        val result = ExploreProvider(client).getHomeCatalog()
        assertTrue(result.isSuccess)
        val items = result.getOrThrow().first().items
        assertEquals(3, items.size)
        assertEquals(
            setOf("explore_xv", "explore_xn", "explore_ep"),
            items.mapNotNull { it.providerId }.toSet(),
        )
    }

    @Test
    fun `search envia paginacion real y usa espejo ante fallo primario`() = runTest {
        val requestedUrls = mutableListOf<String>()
        val client = clientWithHandler { url ->
            requestedUrls += url
            if (url.startsWith("https://www.xvideos.es")) {
                throw IOException("Unable to resolve host www.xvideos.es")
            }
            200 to listingHtml("/video.p2/3/0/page_two", "Page Two")
        }

        val result = ExploreProvider(client).search(
            query = "latina",
            page = 2,
            feed = ExploreFeed.BEST,
            providerId = ExploreProvider.PROVIDER_ID,
        )
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrThrow().size)
        assertEquals(
            listOf(
                "https://www.xvideos.es/?k=latina&p=1&sort=rating",
                "https://www.xvideos.com/?k=latina&p=1&sort=rating",
            ),
            requestedUrls,
        )
    }

    @Test
    fun `getStreamSources adjunta Referer del espejo usado y User-Agent`() = runTest {
        val id = ExploreIds.encode("/video.stream1/10/0/demo")
        val client = clientWithHandler { url ->
            if (url.startsWith("https://www.xvideos.es")) {
                502 to ""
            } else {
                200 to """
                    <script>
                      html5player.setVideoHLS('https://cdn.example/master.m3u8');
                    </script>
                """.trimIndent()
            }
        }

        val result = ExploreProvider(client).getStreamSources(id)
        assertTrue(result.isSuccess)
        val source = result.getOrThrow().single()
        assertEquals(
            "https://www.xvideos.com/video.stream1/10/0/demo",
            source.headers["Referer"],
        )
        assertEquals(ExploreProvider.USER_AGENT, source.headers["User-Agent"])
    }

    @Test
    fun `errores no exponen dominios ni detalles internos`() = runTest {
        val client = clientWithHandler { url ->
            throw IOException("Failed to connect to $url")
        }

        val homeError = ExploreProvider(client).getHomeCatalog().exceptionOrNull()?.message.orEmpty()
        val searchError = ExploreProvider(client).search("test", page = 1).exceptionOrNull()?.message.orEmpty()

        assertTrue(homeError.isNotBlank())
        assertTrue(searchError.isNotBlank())
        assertFalse(homeError.contains("xvideos", ignoreCase = true))
        assertFalse(homeError.contains("xnxx", ignoreCase = true))
        assertFalse(homeError.contains("eporner", ignoreCase = true))
        assertFalse(searchError.contains("xvideos", ignoreCase = true))
        assertFalse(searchError.contains("xnxx", ignoreCase = true))
        assertFalse(searchError.contains("eporner", ignoreCase = true))
    }

    private fun clientWithHandler(handler: (String) -> Pair<Int, String>): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val (code, body) = handler(request.url.toString())
            val mediaType = if (body.trimStart().startsWith("{")) {
                "application/json; charset=utf-8"
            } else {
                "text/html; charset=utf-8"
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "Error")
                .body(body.toResponseBody(mediaType.toMediaType()))
                .build()
        }
        return OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .build()
    }

    private fun listingHtml(href: String, title: String): String = """
        <div class="thumb-block">
          <a href="$href"><img data-src="https://img-cdn.example/thumb.jpg" /></a>
          <p class="title"><a href="$href" title="$title">$title</a></p>
        </div>
    """.trimIndent()

    private fun xnxxListingHtml(href: String, title: String): String = """
        <div class="thumb-block video">
          <div class="thumb"><a href="$href"><img data-src="https://img-cdn.example/xn.jpg" /></a></div>
          <div class="thumb-under"><a class="title" href="$href" title="$title">$title</a></div>
        </div>
    """.trimIndent()

    private fun epornerJson(id: String, title: String): String = """
        {
          "videos": [
            {
              "id": "$id",
              "title": "$title",
              "rate": "4.6",
              "url": "https://www.eporner.com/video-$id/demo/",
              "length_min": "11:20",
              "default_thumb": {"src": "https://static.eporner.com/thumb.jpg"}
            }
          ]
        }
    """.trimIndent()
}
