package com.akashiverse.core.model

private val COMBINING_DIACRITICS_REGEX = Regex("[\\u0300-\\u036f]")
private val NON_ALNUM_UNICODE_REGEX = Regex("[^\\p{L}\\p{N}]")

/** Stable across providers, while keeping the optional private catalog separate. */
fun MediaItem.recommendationKey(): String {
    val normalized = java.text.Normalizer.normalize(title, java.text.Normalizer.Form.NFD)
        .replace(COMBINING_DIACRITICS_REGEX, "").lowercase(java.util.Locale.ROOT)
        .replace(NON_ALNUM_UNICODE_REGEX, "")
    val catalog = if (id.startsWith("explore:")) "explore" else "catalog"
    return "$catalog:${type.name}:$normalized:${year ?: 0}"
}
