package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.model.MediaItem
import com.akashiverse.core.model.MediaType
import com.akashiverse.core.model.recommendationKey
import java.text.Normalizer
import java.util.Locale

private val COMBINING_MARKS_REGEX = Regex("\\p{M}+")
private val SEASON_SUFFIX_REGEX = Regex("\\s+(?:[0-9]+(?:st|nd|rd|th)?\\s+season|season\\s*[0-9]+|temporada\\s*[0-9]+)(?:\\s+(?:part|parte)\\s*[0-9]+)?\\s*$")
private val NON_ALNUM_FAMILY_REGEX = Regex("[^\\p{L}\\p{N}]")

/** Presentation grouping only. Never use this heuristic to resolve playback identity. */
internal fun MediaItem.discoveryFamilyKey(): String {
    if (type == MediaType.MOVIE || type == MediaType.LIVE) return recommendationKey()
    val normalized = Normalizer.normalize(title, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS_REGEX, "").lowercase(Locale.ROOT)
    val family = normalized.replace(SEASON_SUFFIX_REGEX, "")
        .replace(NON_ALNUM_FAMILY_REGEX, "")
    return "${type.name}:$family"
}

/** Interleave types rather than filling the complete row with one preferred type. */
internal fun diverseDiscovery(items: List<MediaItem>, preferredTypes: Map<MediaType, Int>, limit: Int): List<MediaItem> {
    val groups = items.filterNot { it.id.startsWith("explore:") || it.type == MediaType.LIVE }
        .distinctBy { it.discoveryFamilyKey() }
        .groupBy { it.type }.entries.sortedByDescending { preferredTypes[it.key] ?: 0 }
        .map { it.value.iterator() }
    return buildList {
        while (size < limit && groups.any { it.hasNext() }) {
            groups.forEach { if (size < limit && it.hasNext()) add(it.next()) }
        }
    }
}
