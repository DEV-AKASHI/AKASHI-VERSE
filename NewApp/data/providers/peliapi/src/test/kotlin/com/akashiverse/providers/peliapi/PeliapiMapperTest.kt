package com.akashiverse.providers.peliapi

import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.network.NetworkJson
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PeliapiMapperTest {
    @Test
    fun `dos partes de una temporada conservan todos los episodios y sus identificadores locales`() {
        val detail = PeliapiMapper.detail(InfoDto(slug = "slime", title = "Slime", type = "anime",
            seasons = listOf(
                SeasonDto(number = 2, part = 2, slug = "slime-2-part-2", provider = "jkanime", episodes = listOf(EpisodeDto(number = 1), EpisodeDto(number = 2))),
                SeasonDto(number = 2, slug = "slime-2", provider = "jkanime", episodes = listOf(EpisodeDto(number = 1), EpisodeDto(number = 2))),
                SeasonDto(number = 3, slug = "slime-3", provider = "jkanime", episodes = listOf(EpisodeDto(number = 1))),
            ),
        ))!!
        assertEquals(listOf(2, 3), detail.seasons.map { it.number })
        assertEquals(listOf(1, 2, 3, 4), detail.seasons[0].episodes.map { it.number })
        val parsed = detail.seasons[0].episodes.map { PeliapiIds.parse(it.id)!! }
        assertEquals(listOf("slime-2", "slime-2", "slime-2-part-2", "slime-2-part-2"), parsed.map { it.slug })
        assertEquals(listOf(1, 2, 1, 2), parsed.map { it.episode })
    }

    @Test
    fun `el año se recupera de fechas y títulos explícitos sin confundir números del título`() {
        val dto = NetworkJson.default.decodeFromString<MediaItemDto>("""{"slug":"demo","title":"Demo","year":"2018-10-02"}""")
        assertEquals(2018, PeliapiMapper.mediaItem(dto)?.year)
        assertEquals(2021, PeliapiMapper.mediaItem(MediaItemDto(slug = "demo", title = "Demo (2021)"))?.year)
        assertNull(PeliapiMapper.mediaItem(MediaItemDto(slug = "demo", title = "Blade Runner 2049"))?.year)
    }
    @Test
    fun `las temporadas de anime mantienen el identificador original de cada temporada`() {
        val detail = PeliapiMapper.detail(InfoDto(slug = "slime-2", title = "Slime 2nd Season", type = "anime",
            seasons = listOf(
                SeasonDto(number = 1, slug = "slime", provider = "jkanime", episodes = listOf(EpisodeDto(number = 1))),
                SeasonDto(number = 2, slug = "slime-2", provider = "jkanime", episodes = listOf(EpisodeDto(number = 1))),
            ),
        ))!!
        assertEquals("slime", PeliapiIds.parse(detail.seasons[0].episodes.single().id)?.slug)
        assertEquals("slime-2", PeliapiIds.parse(detail.seasons[1].episodes.single().id)?.slug)
    }
    @Test
    fun `conserva los headers necesarios para que el CDN entregue video al reproductor nativo`() {
        val source = PeliapiMapper.streams(PreflightDto(servers = listOf(PreflightServerDto(
            directUrl = "https://cdn.example/video.m3u8",
            headers = mapOf("Referer" to "https://player.example/"),
        )))).single()
        assertEquals("https://player.example/", source.headers["Referer"])
    }

    @Test
    fun `agrupa temporadas repetidas y respeta la temporada explicita del episodio`() {
        val detail = PeliapiMapper.detail(InfoDto(
            slug = "demo", title = "Demo", type = "series",
            seasons = listOf(
                SeasonDto(number = 2, episodes = listOf(EpisodeDto(number = 2), EpisodeDto(number = 1))),
                SeasonDto(number = 1, episodes = listOf(EpisodeDto(number = 1), EpisodeDto(number = 3, season = 2))),
                SeasonDto(number = 2, episodes = listOf(EpisodeDto(number = 1))),
            ),
        ))!!
        assertEquals(listOf(1, 2), detail.seasons.map { it.number })
        assertEquals(listOf(1), detail.seasons[0].episodes.map { it.number })
        assertEquals(listOf(1, 2, 3), detail.seasons[1].episodes.map { it.number })
        assertEquals(listOf(2, 2, 2), detail.seasons[1].episodes.map { it.season })
    }

    @Test
    fun `codifica y decodifica id simple y con proveedor`() {
        val plain = PeliapiIds.media(MediaType.MOVIE, "el-padrino")
        assertEquals("movie:el-padrino", plain)
        assertEquals(
            PeliapiIds.Parsed(MediaType.MOVIE, "el-padrino", provider = null),
            PeliapiIds.parse(plain),
        )

        val withProvider = PeliapiIds.media(MediaType.SERIES, "/serie/breaking-bad", "poseidon")
        assertEquals("series@poseidon:serie/breaking-bad", withProvider)
        assertEquals(
            PeliapiIds.Parsed(MediaType.SERIES, "serie/breaking-bad", provider = "poseidon"),
            PeliapiIds.parse(withProvider),
        )
    }

    @Test
    fun `codifica y decodifica episodio con proveedor`() {
        val id = PeliapiIds.episode(MediaType.SERIES, "breaking-bad", 2, 7, "seriesflix")
        assertEquals("series@seriesflix:breaking-bad:s2:e7", id)
        assertEquals(
            PeliapiIds.Parsed(
                type = MediaType.SERIES,
                slug = "breaking-bad",
                provider = "seriesflix",
                season = 2,
                episode = 7,
            ),
            PeliapiIds.parse(id),
        )
    }

    @Test
    fun `descarta urls no reproducibles en directStream`() {
        assertNull(PeliapiMapper.directStream("https://embed.example/player.html"))
        assertNull(PeliapiMapper.directStream("javascript:void(0)"))

        val hls = PeliapiMapper.directStream("https://cdn.example/master.m3u8?token=abc", "1080p")
        assertEquals(StreamFormat.HLS, hls?.format)
        assertEquals("1080p", hls?.quality)
    }

    @Test
    fun `anime no hereda la etiqueta latino del servidor y acepta numeros mixtos en json`() {
        val parsed = NetworkJson.default.decodeFromString<ApiEnvelope<InfoDto>>(
            """{"success":true,"data":{"slug":"anime","title":"Anime","type":"anime","rating":8.4,"year":2026,"durationMinutes":"24","seasons":[{"season":"1","episodes":[{"episode":"2"}]}]}}""",
        )
        val detail = PeliapiMapper.detail(parsed.data!!)
        val source = PeliapiMapper.streams(
            PreflightDto(
                servers = listOf(
                    PreflightServerDto(
                        language = "EspaÃ±ol Latino",
                        quality = "1080p",
                        directUrl = "https://cdn.example/video.mp4",
                    ),
                ),
            ),
            MediaType.ANIME,
        ).single()

        assertEquals(2026, detail?.year)
        assertEquals(2, detail?.seasons?.single()?.episodes?.single()?.number)
        assertNull(source.language)
        assertEquals("1080p", source.quality)
    }

    @Test
    fun `mapea detalle conservando proveedor para episodios`() {
        val detail = PeliapiMapper.detail(
            InfoDto(
                slug = "solo-leveling",
                title = "Solo Leveling",
                type = "anime",
                provider = "animeyt",
                year = "2024",
                seasons = listOf(
                    SeasonDto(
                        number = 1,
                        episodes = listOf(EpisodeDto(number = 1, title = "Episodio 1")),
                    ),
                ),
            ),
        )

        assertEquals("anime@animeyt:solo-leveling", detail?.id)
        assertEquals(
            "anime@animeyt:solo-leveling:s1:e1",
            detail?.seasons?.single()?.episodes?.single()?.id,
        )
        assertEquals(2024, detail?.year)
    }

    @Test
    fun `mapea backdrop y trailer directo de la ficha`() {
        val detail = PeliapiMapper.detail(
            InfoDto(
                slug = "demo",
                title = "Demo",
                type = "movie",
                backdrop = "https://cdn.example/backdrop.jpg",
                trailer = "https://cdn.example/trailer.mp4",
            ),
        )

        assertEquals("https://cdn.example/backdrop.jpg", detail?.backdropUrl)
        assertEquals("https://cdn.example/trailer.mp4", detail?.trailerUrl)
    }

    @Test
    fun `limpia prefijos y sufijos SEO de titulos`() {
        assertEquals(
            "Dance in the Vampire Bund",
            PeliapiMapper.cleanTitle("VER Dance in the Vampire Bund Online Gratis HD"),
        )
        assertEquals(
            "12 12 12",
            PeliapiMapper.cleanTitle("VER 12 12 12 Online Gratis"),
        )
        assertEquals(
            "Solo Leveling",
            PeliapiMapper.cleanTitle("Solo Leveling Sub Español"),
        )
    }

    @Test
    fun `mapea episodios con clave episode de jkanime y tolera sufijo hash en parse`() {
        val detail = PeliapiMapper.detail(
            InfoDto(
                slug = "fool-night",
                title = "Fool Night",
                type = "anime",
                provider = "jkanime",
                seasons = listOf(
                    SeasonDto(
                        season = 1,
                        episodes = listOf(
                            EpisodeDto(episode = 1, title = "Fool Night"),
                            EpisodeDto(episode = 2, title = "Fool Night"),
                            EpisodeDto(episode = 5, title = "Fool Night"),
                        ),
                    ),
                ),
            ),
        )

        val episodes = detail?.seasons?.single()?.episodes.orEmpty()
        assertEquals(listOf(1, 2, 5), episodes.map { it.number })
        assertEquals("anime@jkanime:fool-night:s1:e5", episodes.last().id)

        assertEquals(
            PeliapiIds.Parsed(
                type = MediaType.ANIME,
                slug = "fool-night",
                provider = "jkanime",
                season = 1,
                episode = 5,
            ),
            PeliapiIds.parse("anime@jkanime:fool-night:s1:e5#4"),
        )
    }

    @Test
    fun `repara mojibake latin1 y cp1252 incluyendo cirilico sin dañar espanol valido`() {
        assertEquals(
            "El camino del pequeño guerrero",
            PeliapiMapper.cleanTitle("El camino del pequeÃ±o guerrero"),
        )
        assertEquals(
            "Всі відтінки спокуси",
            PeliapiMapper.cleanTitle("Ð’Ñ\u0081Ñ– Ð²Ñ–Ð´Ñ‚Ñ–Ð½ÐºÐ¸ Ñ\u0081Ð¿Ð¾ÐºÑƒÑ\u0081Ð¸"),
        )
        assertEquals("Ñandú en casa", PeliapiMapper.cleanTitle("Ñandú en casa"))
    }
}
