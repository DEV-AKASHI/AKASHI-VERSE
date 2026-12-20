package com.akashiverse.core.player

import com.akashiverse.core.model.ImageEnhancementMode
import com.akashiverse.core.model.StreamSource
import com.akashiverse.core.model.VideoQualityPreference

/** Opción real de pista (calidad de video, idioma de audio o subtítulo) expuesta por Media3. */
data class MediaTrackOption(
    val id: String,
    val label: String,
    val selected: Boolean,
    /** Etiqueta BCP-47 del audio/subs (`es`, `ja`…). `null` si el stream no la declara. */
    val languageTag: String? = null,
    /** Altura real de la variante de video; permite mapearla a una preferencia persistible. */
    val heightPx: Int? = null,
)

/** Estado inmutable del reproductor, pensado para Compose. */
data class PlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isStalled: Boolean = false,
    /** Media3 solo lo activa cuando realmente entregó un frame de video al renderizador. */
    val hasRenderedFirstFrame: Boolean = false,
    /** Media3 llegÃ³ al final del elemento actual. Sirve para iniciar el siguiente episodio sin depender de la posiciÃ³n. */
    val isEnded: Boolean = false,
    /** Cuenta errores consecutivos de la fuente actual para que Live TV pueda saltarla. */
    val playbackErrorCount: Int = 0,
    /** El usuario cambió resolución o idioma y Media3 está aplicando la nueva configuración. */
    val isReconfiguring: Boolean = false,
    /** Transactional audio/server change. Progress and episode completion are suspended. */
    val isSwitchingPlayback: Boolean = false,
    val playbackChangeMessage: String? = null,
    val playbackChangeSucceeded: Boolean? = null,
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerDurationMinutes: Int? = null,
    val sleepTimerExpired: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val error: String? = null,
    val currentSource: StreamSource? = null,
    val isLive: Boolean = false,
    val videoAspectRatio: Float = DEFAULT_ASPECT_RATIO,
    val playbackSpeed: Float = 1.0f,
    val subtitlesEnabled: Boolean = false,
    /** Positive delays captions, negative advances them; applied by the text renderer. */
    val subtitleOffsetMs: Int = 0,
    val maxQuality: VideoQualityPreference = VideoQualityPreference.AUTO,
    val imageEnhancement: ImageEnhancementMode = ImageEnhancementMode.OFF,
    val videoQualities: List<MediaTrackOption> = emptyList(),
    val audioTracks: List<MediaTrackOption> = emptyList(),
    val subtitleTracks: List<MediaTrackOption> = emptyList(),
    /** Idiomas de audio distintos detectados en el stream actual (0 o 1 = pista única). */
    val audioLanguageCount: Int = 0,
    /** Resolución más alta publicada por el stream actual. 2160 o más = 4K real. */
    val maxVideoHeightPx: Int = 0,
    /** Altura del video que está entregando frames, independiente de la preferencia. */
    val videoHeightPx: Int = 0,
    val tracksDetected: Boolean = false,
) {
    /** Hay más de un idioma disponible: vale la pena ofrecer el selector de audio. */
    val hasMultipleAudioLanguages: Boolean
        get() = audioLanguageCount > 1

    /** El stream publica al menos una variante 4K. */
    val hasFourKAvailable: Boolean
        get() = maxVideoHeightPx >= UHD_HEIGHT_PX

    companion object {
        const val DEFAULT_ASPECT_RATIO = 16f / 9f
        const val UHD_HEIGHT_PX = 2160
    }
}
