package com.akashiverse.core.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtworkQualityTest {
    @Test
    fun `pelisplus pide el poster original y conserva la miniatura como respaldo`() {
        val thumb = "https://www.pelisplushd.la/poster/fiel-al-amor-thumb.jpg"
        val original = "https://www.pelisplushd.la/poster/fiel-al-amor.jpg"
        assertEquals(original, upgradePosterUrlToHd(thumb, false))
        assertEquals(listOf(original, thumb), artworkRequestUrls(thumb, false))
        assertEquals(listOf(original, thumb), artworkRequestUrls(original, false))
    }

    @Test
    fun `cualquier variante tmdb usa resolucion optima HD sin perder parametros`() {
        for (size in listOf("w185", "w500", "w780", "w1280", "original")) {
            assertEquals(
                "https://image.tmdb.org/t/p/w1280/demo.jpg?x=a%2Fb",
                upgradePosterUrlToHd("https://image.tmdb.org/t/p/$size/demo.jpg?x=a%2Fb", true),
            )
            assertEquals(
                "https://image.tmdb.org/t/p/w500/demo.jpg?x=a%2Fb",
                upgradePosterUrlToHd("https://image.tmdb.org/t/p/$size/demo.jpg?x=a%2Fb", false),
            )
        }
    }

    @Test
    fun `tvmaze y mzstatic usan variantes optimas para memoria en TV y movil`() {
        assertEquals(
            "https://static.tvmaze.com/uploads/images/medium_portrait/1/2.jpg",
            upgradePosterUrlToHd("https://static.tvmaze.com/uploads/images/original_untouched/1/2.jpg", false),
        )
        assertEquals(
            "https://is1.mzstatic.com/art/600x600bb.jpg",
            upgradePosterUrlToHd("https://is1.mzstatic.com/art/100x100bb.jpg", false),
        )
        assertEquals(
            "https://is1.mzstatic.com/art/1200x1200bb.jpg",
            upgradePosterUrlToHd("https://is1.mzstatic.com/art/4000x4000bb.jpg", true),
        )
    }

    @Test
    fun `no altera urls de proveedores desconocidos ni dominios parecidos`() {
        for (url in listOf(
            "https://cdn.example/art.jpg?token=a%2Fb&size=100",
            "https://image.tmdb.org.evil.example/t/p/w185/art.jpg",
            "https://cdn.example/art.jpg?redirect=image.tmdb.org/t/p/w500/art.jpg",
        )) {
            assertEquals(url, upgradePosterUrlToHd(url, true))
        }
        assertNull(upgradePosterUrlToHd("  ", false))
    }

    @Test
    fun `fallback tiene mayor calidad primero y termina sin ciclos`() {
        val raw = "https://image.tmdb.org/t/p/w300/demo.jpg"
        assertEquals(
            listOf("https://image.tmdb.org/t/p/w500/demo.jpg", raw),
            artworkRequestUrls(raw, false),
        )
        assertEquals(emptyList<String>(), artworkRequestUrls(null, true))
        val original = "https://image.tmdb.org/t/p/original/demo.jpg"
        assertEquals(
            listOf("https://image.tmdb.org/t/p/w1280/demo.jpg", original),
            artworkRequestUrls(original, true),
        )
    }
}
