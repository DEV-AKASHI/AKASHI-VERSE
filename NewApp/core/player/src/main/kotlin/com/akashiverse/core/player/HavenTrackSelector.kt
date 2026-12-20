package com.akashiverse.core.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.akashiverse.core.model.VideoQualityPreference
import com.akashiverse.core.model.PlaybackPreferences
import com.akashiverse.core.model.nativeAudioPriority
import java.util.Locale

/**
 * Mapea y aplica pistas reales de Media3 (resoluciones de video, idiomas de audio y subtítulos).
 *
 * Solo expone opciones cuando existen variantes reales en el stream actual; nunca inventa
 * calidades ni idiomas inexistentes. También reporta cuántos idiomas de audio distintos hay
 * y la altura máxima publicada, para que la UI pueda avisar de «varios idiomas» o «4K».
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal object HavenTrackSelector {
    const val TRACK_AUTO = "auto"
    const val TRACK_OFF = "off"

    fun applyAudioPriority(params: TrackSelectionParameters, preferences: PlaybackPreferences): TrackSelectionParameters =
        params.buildUpon().clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setPreferredAudioLanguages(*preferences.nativeAudioPriority().toTypedArray()).build()

    fun hasOnlyVideoAboveLimit(tracks: Tracks, maxHeightPx: Int): Boolean {
        val heights = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.flatMap { group ->
            (0 until group.length).filter { group.isTrackSupported(it) }.map { group.getTrackFormat(it).height }
        }
        // Unknown dimensions cannot prove that a stream exceeds the network policy.
        return heights.isNotEmpty() && heights.all { it > maxHeightPx }
    }

    fun applyQualityPreference(params: TrackSelectionParameters, quality: VideoQualityPreference): TrackSelectionParameters {
        val builder = params.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .clearVideoSizeConstraints()
            .clearViewportSizeConstraints()
            .setForceHighestSupportedBitrate(true)
        quality.maxHeightPx?.let { builder.setMaxVideoSize(Int.MAX_VALUE, it) }
        return builder.build()
    }

    data class Snapshot(
        val videoQualities: List<MediaTrackOption> = emptyList(),
        val audioTracks: List<MediaTrackOption> = emptyList(),
        val subtitleTracks: List<MediaTrackOption> = emptyList(),
        val audioLanguageCount: Int = 0,
        val maxVideoHeightPx: Int = 0,
    )

    private data class VideoVariant(
        val id: String,
        val height: Int,
        val bitrate: Int,
        val selected: Boolean,
    )

    private data class AudioVariant(
        val id: String,
        val languageTag: String?,
        val label: String,
        val selected: Boolean,
        val bitrate: Int,
        val channelCount: Int,
    )

    fun extract(tracks: Tracks, params: TrackSelectionParameters): Snapshot {
        val videoVariants = collectVideoVariants(tracks)
        val audioVariants = collectAudioVariants(tracks)
        return Snapshot(
            videoQualities = videoOptions(videoVariants, params),
            audioTracks = audioOptions(audioVariants),
            subtitleTracks = extractSubtitleTracks(tracks, params),
            audioLanguageCount = audioVariants.distinctLanguageCount(),
            maxVideoHeightPx = videoVariants.maxOfOrNull { it.height } ?: 0,
        )
    }

    fun applyVideoQuality(
        params: TrackSelectionParameters,
        tracks: Tracks,
        optionId: String,
    ): TrackSelectionParameters {
        val builder = params.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (optionId != TRACK_AUTO) {
            findTrackRef(tracks, C.TRACK_TYPE_VIDEO, optionId)?.let { (group, index) ->
                builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
            }
        }
        return builder.build()
    }

    fun applyAudioTrack(
        params: TrackSelectionParameters,
        tracks: Tracks,
        optionId: String,
    ): TrackSelectionParameters {
        val builder = params.buildUpon().clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        findTrackRef(tracks, C.TRACK_TYPE_AUDIO, optionId)?.let { (group, index) ->
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
        }
        return builder.build()
    }

    fun applySubtitleTrack(
        params: TrackSelectionParameters,
        tracks: Tracks,
        optionId: String,
    ): TrackSelectionParameters {
        val builder = params.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (optionId == TRACK_OFF) {
            return builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
        }
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        findTrackRef(tracks, C.TRACK_TYPE_TEXT, optionId)?.let { (group, index) ->
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
        }
        return builder.build()
    }

    private fun collectVideoVariants(tracks: Tracks): List<VideoVariant> = buildList {
        tracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type != C.TRACK_TYPE_VIDEO) return@forEachIndexed
            for (trackIndex in 0 until group.length) {
                if (!group.isTrackSupported(trackIndex)) continue
                val format = group.getTrackFormat(trackIndex)
                if (format.height <= 0) continue
                add(
                    VideoVariant(
                        id = "$groupIndex:$trackIndex",
                        height = format.height,
                        bitrate = format.bitrate,
                        selected = group.isTrackSelected(trackIndex),
                    ),
                )
            }
        }
    }

    /**
     * Una opción por altura. Si varias variantes comparten altura (distintos bitrates o
     * códecs), se queda la seleccionada o la de mayor bitrate para no duplicar el selector.
     */
    private fun videoOptions(
        variants: List<VideoVariant>,
        params: TrackSelectionParameters,
    ): List<MediaTrackOption> {
        val byHeight = variants
            .groupBy { it.height }
            .mapNotNull { (_, group) ->
                group.firstOrNull { it.selected } ?: group.maxByOrNull { it.bitrate }
            }
            .sortedByDescending { it.height }

        if (byHeight.isEmpty()) return emptyList()

        val hasOverride = params.overrides.values.any { it.type == C.TRACK_TYPE_VIDEO }
        val maxHeight = byHeight.first().height
        val activeAutoHeight = variants.firstOrNull { it.selected }?.height
        val autoLabel = when {
            !hasOverride && activeAutoHeight != null && activeAutoHeight > 0 && activeAutoHeight != maxHeight ->
                "Máxima disponible (${videoQualityLabel(maxHeight)})"
            else -> "Máxima disponible (${videoQualityLabel(maxHeight)})"
        }
        val options = byHeight.map { variant ->
            MediaTrackOption(
                id = variant.id,
                label = videoQualityLabel(variant.height),
                selected = hasOverride && variant.selected,
                heightPx = variant.height,
            )
        }
        return listOf(
            MediaTrackOption(id = TRACK_AUTO, label = autoLabel, selected = !hasOverride),
        ) + options
    }

    private fun collectAudioVariants(tracks: Tracks): List<AudioVariant> = buildList {
        tracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type != C.TRACK_TYPE_AUDIO) return@forEachIndexed
            for (trackIndex in 0 until group.length) {
                if (!group.isTrackSupported(trackIndex)) continue
                val format = group.getTrackFormat(trackIndex)
                add(
                    AudioVariant(
                        id = "$groupIndex:$trackIndex",
                        languageTag = normalizedLanguage(format),
                        label = audioLabel(format),
                        selected = group.isTrackSelected(trackIndex),
                        bitrate = format.bitrate,
                        channelCount = format.channelCount,
                    ),
                )
            }
        }
    }

    /**
     * Un idioma = una opción. Los manifiestos HLS suelen publicar un grupo por idioma, pero
     * también hay streams con varias pistas del mismo idioma (comentarios, estéreo/5.1): se
     * conserva la seleccionada o la de más canales para no llenar el panel de duplicados.
     */
    private fun audioOptions(variants: List<AudioVariant>): List<MediaTrackOption> {
        val deduped = variants
            .groupBy { it.languageTag ?: "track:${it.id}" }
            .mapNotNull { (_, group) ->
                group.firstOrNull { it.selected }
                    ?: group.maxWithOrNull(
                        compareBy<AudioVariant> { it.channelCount }.thenBy { it.bitrate },
                    )
            }
        return deduped.map { variant ->
            MediaTrackOption(
                id = variant.id,
                label = variant.label,
                selected = variant.selected,
                languageTag = variant.languageTag,
            )
        }
    }

    private fun List<AudioVariant>.distinctLanguageCount(): Int =
        map { it.languageTag ?: "track:${it.id}" }.distinct().size

    private fun extractSubtitleTracks(
        tracks: Tracks,
        params: TrackSelectionParameters,
    ): List<MediaTrackOption> {
        val textDisabled = C.TRACK_TYPE_TEXT in params.disabledTrackTypes
        val options = buildList {
            tracks.groups.forEachIndexed { groupIndex, group ->
                if (group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
                for (trackIndex in 0 until group.length) {
                    if (!group.isTrackSupported(trackIndex)) continue
                    val format = group.getTrackFormat(trackIndex)
                    add(
                        MediaTrackOption(
                            id = "$groupIndex:$trackIndex",
                            label = subtitleLabel(format, fallback = "Subtítulos ${size + 1}"),
                            selected = !textDisabled && group.isTrackSelected(trackIndex),
                            languageTag = normalizedLanguage(format),
                        ),
                    )
                }
            }
        }
        if (options.isEmpty()) return emptyList()
        val offSelected = textDisabled || options.none { it.selected }
        return listOf(
            MediaTrackOption(id = TRACK_OFF, label = "Desactivados", selected = offSelected),
        ) + options
    }

    private fun firstSupportedIndex(group: Tracks.Group): Int? {
        for (i in 0 until group.length) {
            if (group.isTrackSupported(i)) return i
        }
        return null
    }

    private fun findTrackRef(
        tracks: Tracks,
        expectedType: Int,
        optionId: String,
    ): Pair<Tracks.Group, Int>? {
        val parts = optionId.split(':')
        if (parts.size != 2) return null
        val groupIndex = parts[0].toIntOrNull() ?: return null
        val trackIndex = parts[1].toIntOrNull() ?: return null
        val group = tracks.groups.getOrNull(groupIndex) ?: return null
        if (group.type != expectedType || trackIndex !in 0 until group.length || !group.isTrackSupported(trackIndex)) return null
        return group to trackIndex
    }

    internal fun videoQualityLabel(heightPx: Int): String = when {
        heightPx >= PlayerState.UHD_HEIGHT_PX -> "4K (2160p)"
        heightPx >= 1440 -> "2K (1440p)"
        heightPx >= 1080 -> "1080p"
        heightPx >= 720 -> "720p"
        heightPx >= 480 -> "480p"
        else -> "${heightPx}p"
    }

    private fun audioLabel(format: Format): String {
        val languageTag = normalizedLanguage(format)
        val languageLabel = languageTag?.let(::displayLanguage)
        val custom = format.label
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.isGenericAudioLabel() }
        val base = when {
            custom != null && languageLabel != null && !custom.contains(languageLabel, ignoreCase = true) ->
                "$languageLabel · $custom"
            custom != null -> custom
            languageLabel != null -> languageLabel
            else -> "Audio"
        }
        return if (format.channelCount >= SURROUND_CHANNEL_COUNT && !base.contains("5.1")) {
            "$base · 5.1"
        } else {
            base
        }
    }

    private fun subtitleLabel(format: Format, fallback: String): String {
        val custom = format.label?.trim()?.takeIf { it.isNotEmpty() }
        if (custom != null) return custom
        val languageTag = normalizedLanguage(format) ?: return fallback
        return displayLanguage(languageTag)
    }

    private fun normalizedLanguage(format: Format): String? =
        format.language
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() && it != C.LANGUAGE_UNDETERMINED }

    private fun displayLanguage(languageTag: String): String {
        val locale = Locale.forLanguageTag(languageTag)
        val display = locale
            .getDisplayLanguage(Locale.forLanguageTag("es"))
            .takeIf { it.isNotBlank() }
            ?: languageTag
        val region = locale.getDisplayCountry(Locale.forLanguageTag("es")).takeIf { it.isNotBlank() }
        val label = if (region != null) "$display ($region)" else display
        return label.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }
    }

    private fun String.isGenericAudioLabel(): Boolean {
        val normalized = lowercase(Locale.ROOT).trim()
        if (normalized in GENERIC_AUDIO_LABELS) return true
        val numbered = normalized.removePrefix("audio ").removePrefix("audio_")
        return numbered != normalized && numbered.trim().toIntOrNull() != null
    }

    private const val SURROUND_CHANNEL_COUNT = 6
    private val GENERIC_AUDIO_LABELS = setOf(
        "audio",
        "audio track",
        "audio_track",
        "track",
        "default",
        "main",
        "sound",
        "sonido",
    )
}
