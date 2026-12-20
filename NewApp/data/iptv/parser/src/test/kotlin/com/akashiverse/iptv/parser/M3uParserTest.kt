package com.akashiverse.iptv.parser

import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test
    fun `parsea una lista M3U valida con todos los atributos`() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="canal5" tvg-name="Canal 5" tvg-logo="https://img/logo.png" group-title="Noticias",Canal Cinco
            https://stream.example.com/canal5.m3u8
            #EXTINF:-1 tvg-id="cine" tvg-name="Cine" group-title="Cine",Canal Cine
            https://stream.example.com/cine.ts
        """.trimIndent()

        val channels = M3uParser.parse(m3u.lineSequence()).toList()

        assertEquals(2, channels.size)
        assertEquals("Canal Cinco", channels[0].name)
        assertEquals("canal5", channels[0].tvgId)
        assertEquals("https://img/logo.png", channels[0].logoUrl)
        assertEquals("Noticias", channels[0].group)
        assertEquals("https://stream.example.com/canal5.m3u8", channels[0].url)
        assertEquals("canal5", channels[0].id)
        assertEquals("Cine", channels[1].group)
    }

    @Test
    fun `tolera atributos faltantes y usa tvg-name como respaldo`() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-name="Sin Logo" group-title="Entretenimiento",
            https://stream.example.com/sin-logo.m3u8
            #EXTINF:-1,Solo Nombre
            https://stream.example.com/nombre.mp4
        """.trimIndent()

        val channels = M3uParser.parse(m3u.lineSequence()).toList()

        assertEquals(2, channels.size)
        assertEquals("Sin Logo", channels[0].name)
        assertNull(channels[0].logoUrl)
        assertNull(channels[0].tvgId)
        assertEquals("Entretenimiento", channels[0].group)
        assertEquals("Solo Nombre", channels[1].name)
        assertNotNull(channels[1].id)
    }

    @Test
    fun `ignora lineas corruptas EXTINF sin URL y comentarios`() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="roto",Canal Roto
            #EXTINF:-1,Basura
            este-no-es-un-stream
            #UNA-ETIQUETA-DESCONOCIDA
            #EXTINF:-1,Diferido
            https://stream.example.com/valido.m3u8
            #EXTINF:-1 tvg-name="Final",Canal Final
            https://stream.example.com/final.ts
        """.trimIndent()

        val channels = M3uParser.parse(m3u.lineSequence()).toList()

        assertEquals(2, channels.size)
        assertEquals("Diferido", channels[0].name)
        assertEquals("https://stream.example.com/valido.m3u8", channels[0].url)
        assertNull(channels[0].tvgId)
        assertEquals("Canal Final", channels[1].name)
    }

    @Test
    fun `tolera atributos despues del primer separador`() {
        val m3u = """
            #EXTM3U
            #EXTINF:0, tvg-logo="" group-title="",ABC News Digital
            https://stream.example.com/abc.m3u8
        """.trimIndent()

        val channels = M3uParser.parse(m3u.lineSequence()).toList()

        assertEquals(1, channels.size)
        assertEquals("ABC News Digital", channels[0].name)
        assertNull(channels[0].logoUrl)
        assertNull(channels[0].group)
    }

    @Test
    fun `no consume la secuencia completa hasta que se itera`() {
        var linesRead = 0
        val lines = sequence {
            linesRead++
            yield("#EXTM3U")
            linesRead++
            yield("#EXTINF:-1,Diferido")
            linesRead++
            yield("https://stream.example.com/diferido.m3u8")
        }

        val sequence = M3uParser.parse(lines)
        assertEquals(0, linesRead)

        val first = sequence.first()
        assertEquals("Diferido", first.name)
        assertTrue(first.url.contains("diferido"))
        assertTrue(linesRead > 0)
    }

    @Test
    fun `conserva headers de reproduccion del formato m3u`() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1,Canal protegido
            #EXTVLCOPT:http-referrer=https://provider.example/
            #EXTVLCOPT:http-user-agent=HavenTest/1.0
            https://stream.example/live.m3u8
        """.trimIndent()

        val channel = M3uParser.parse(m3u.lineSequence()).single()

        assertEquals("https://provider.example/", channel.headers["Referer"])
        assertEquals("HavenTest/1.0", channel.headers["User-Agent"])
    }
}
