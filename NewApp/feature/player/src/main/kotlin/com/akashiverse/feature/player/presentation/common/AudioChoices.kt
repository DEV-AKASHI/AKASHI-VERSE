package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.audioLanguageCode
import com.akashiverse.core.player.MediaTrackOption

internal const val SOURCE_AUDIO_PREFIX = "source:"

/** Native tracks are confirmed by Media3. Alternate servers remain explicitly provider-declared. */
internal fun alternateAudioSources(
    sources: List<StreamSource>, selectedIndex: Int, tracks: List<MediaTrackOption>,
): List<IndexedValue<StreamSource>> {
    val available = tracks.mapNotNull { audioLanguageCode(it.languageTag) }.toSet()
    return sources.withIndex().filter { (index, source) ->
        val code = audioLanguageCode(source.language)
        index != selectedIndex && code != null && code !in available &&
            source.url != sources.getOrNull(selectedIndex)?.url
    }.distinctBy { audioLanguageCode(it.value.language) }
}
