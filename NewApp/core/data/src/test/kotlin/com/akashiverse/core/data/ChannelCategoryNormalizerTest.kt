package com.akashiverse.core.data

import kotlin.test.assertEquals
import org.junit.Test

class ChannelCategoryNormalizerTest {

    @Test
    fun `normaliza variantes de entretenimiento a General`() {
        assertEquals("General", ChannelCategoryNormalizer.normalize("Entretenimiento Latino"))
        assertEquals("General", ChannelCategoryNormalizer.normalize("Entretenimiento"))
        assertEquals("General", ChannelCategoryNormalizer.normalize("Generalistas"))
        assertEquals("General", ChannelCategoryNormalizer.normalize("Variedades"))
        assertEquals("General", ChannelCategoryNormalizer.normalize("México"))
    }

    @Test
    fun `normaliza deportes en ingles y espanol`() {
        assertEquals("Deportes", ChannelCategoryNormalizer.normalize("Sports"))
        assertEquals("Deportes", ChannelCategoryNormalizer.normalize("Deportes"))
        assertEquals("Deportes", ChannelCategoryNormalizer.normalize("Fútbol"))
        assertEquals("Deportes", ChannelCategoryNormalizer.normalize("", "Fox Sports 1"))
    }

    @Test
    fun `normaliza noticias en ingles y espanol`() {
        assertEquals("Noticias", ChannelCategoryNormalizer.normalize("News"))
        assertEquals("Noticias", ChannelCategoryNormalizer.normalize("Informativos"))
        assertEquals("Noticias", ChannelCategoryNormalizer.normalize("Noticias 24h"))
        assertEquals("Noticias", ChannelCategoryNormalizer.normalize("", "CNN en Español"))
    }

    @Test
    fun `normaliza peliculas y cine`() {
        assertEquals("Películas", ChannelCategoryNormalizer.normalize("Cine"))
        assertEquals("Películas", ChannelCategoryNormalizer.normalize("Movies"))
        assertEquals("Películas", ChannelCategoryNormalizer.normalize("Cinema"))
        assertEquals("Películas", ChannelCategoryNormalizer.normalize("Películas HD"))
    }

    @Test
    fun `normaliza series y novelas`() {
        assertEquals("Series", ChannelCategoryNormalizer.normalize("Series TV"))
        assertEquals("Series", ChannelCategoryNormalizer.normalize("Novelas"))
        assertEquals("Series", ChannelCategoryNormalizer.normalize("Drama"))
    }

    @Test
    fun `normaliza anime e infantil`() {
        assertEquals("Anime", ChannelCategoryNormalizer.normalize("Animación"))
        assertEquals("Anime", ChannelCategoryNormalizer.normalize("", "Pluto TV Anime"))
        assertEquals("Infantil", ChannelCategoryNormalizer.normalize("Kids"))
        assertEquals("Infantil", ChannelCategoryNormalizer.normalize("Dibujos animados", "Disney Junior"))
    }
}
