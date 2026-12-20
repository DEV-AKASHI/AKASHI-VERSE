package com.akashiverse.core.model

import java.util.Locale

/** An indication of subtitles is never evidence of the spoken language. */
fun audioLanguageCode(label: String?): String? {
    val value = label?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
    if (Regex("sub|original|auto|desconoc|identific|und").containsMatchIn(value)) return null
    return when {
        value in setOf("lat", "latino", "es-419", "es-mx") -> "es-419"
        value in setOf("castellano", "es-es", "español españa") -> "es-ES"
        value in setOf("es", "spa", "español", "espanol", "spanish") -> "es"
        value in setOf("en", "eng", "inglés", "ingles", "english") -> "en"
        value in setOf("ja", "jpn", "japonés", "japones", "japanese") -> "ja"
        value in setOf("pt", "por", "portugués", "portugues", "portuguese") -> "pt"
        value in setOf("fr", "fra", "fre", "francés", "frances", "french") -> "fr"
        value in setOf("de", "deu", "ger", "alemán", "aleman", "german") -> "de"
        value in setOf("ko", "kor", "coreano", "korean") -> "ko"
        value in setOf("it", "ita", "italiano", "italian") -> "it"
        Regex("[a-z]{2}(-[a-z]{2}|-\\d{3})?").matches(value) -> value
        else -> null
    }
}
