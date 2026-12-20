package com.akashiverse.providers.peliapi

import com.akashiverse.core.network.NetworkJson
import org.junit.Assert.assertEquals
import org.junit.Test

class PeliapiDtoSerializationTest {

    @Test
    fun `deserializes poseidon string genres overview runtime and flexible related years without JSON errors`() {
        val raw = """
            {
              "success": true,
              "source": "poseidon",
              "data": {
                "id": "poseidon-1003596",
                "slug": "pelicula/1003596/avengers-doomsday",
                "title": "Avengers: Doomsday",
                "overview": "Sinopsis desde Poseidon",
                "runtime": 148,
                "rating": 7.8,
                "year": 2026,
                "type": "movie",
                "genres": ["Acción", {"name": "Ciencia Ficción", "slug": "ciencia-ficcion"}],
                "cast": ["Actor Uno", {"name": "Actor Dos"}],
                "directors": [{"title": "Director Uno"}],
                "related": [
                  {"id": "rel-1", "slug": "rel-1", "title": "Secuela", "year": "2027", "type": "movie"}
                ]
              }
            }
        """.trimIndent()

        val envelope = NetworkJson.default.decodeFromString<ApiEnvelope<InfoDto>>(raw)
        val detail = PeliapiMapper.detail(envelope.data!!, envelope.source)!!

        assertEquals("Avengers: Doomsday", detail.title)
        assertEquals("Sinopsis desde Poseidon", detail.overview)
        assertEquals(148, detail.durationMinutes)
        assertEquals(2026, detail.year)
        assertEquals(listOf("Acción", "Ciencia Ficción"), detail.genres)
        assertEquals(listOf("Actor Uno", "Actor Dos"), detail.cast)
        assertEquals(listOf("Director Uno"), detail.directors)
        assertEquals(2027, detail.relatedTitles.first().year)
    }
}
