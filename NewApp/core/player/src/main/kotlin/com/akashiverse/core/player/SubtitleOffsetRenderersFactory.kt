package com.akashiverse.core.player

import android.content.Context
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import java.util.concurrent.atomic.AtomicLong

/** The only clock we adjust is the text renderer's. Audio/video and realtime remain untouched. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class SubtitleOffsetRenderersFactory(
    context: Context,
    private val offsetMs: AtomicLong,
) : DefaultRenderersFactory(context) {
    private val textRenderers = mutableListOf<SubtitleOffsetRenderer>()

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        val text = arrayListOf<Renderer>()
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, text)
        text.forEach { renderer ->
            val wrapper = SubtitleOffsetRenderer(renderer, offsetMs)
            textRenderers.add(wrapper)
            out.add(wrapper)
        }
    }

    /** PlayerMessage runs on the playback thread, including when paused or already at EOS. */
    fun refresh(player: ExoPlayer) {
        textRenderers.forEach { player.createMessage(it).setType(REFRESH_OFFSET).send() }
    }

    private companion object {
        const val REFRESH_OFFSET = Renderer.MSG_CUSTOM_BASE
    }

    internal class SubtitleOffsetRenderer(
        private val delegate: Renderer,
        private val offsetMs: AtomicLong,
    ) : ForwardingRenderer(delegate) {
        private var samples: SubtitleSampleHistory? = null
        private var appliedOffsetMs = 0
        private var lastPositionUs = 0L
        private var lastRealtimeUs = 0L
        private var streamOffsetUs = 0L
        private var timeline = Timeline.EMPTY
        private var periodId: MediaSource.MediaPeriodId? = null

        private fun adjusted(positionUs: Long) = SubtitleTiming.rendererPositionUs(positionUs, appliedOffsetMs)

        override fun enable(
            configuration: RendererConfiguration,
            formats: Array<out Format>,
            stream: SampleStream,
            positionUs: Long,
            joining: Boolean,
            mayRenderStartOfStream: Boolean,
            startPositionUs: Long,
            offsetUs: Long,
            mediaPeriodId: MediaSource.MediaPeriodId,
        ) {
            appliedOffsetMs = offsetMs.get().toInt()
            lastPositionUs = positionUs
            streamOffsetUs = offsetUs
            periodId = mediaPeriodId
            val history = SubtitleSampleHistory(stream, formats.first())
            samples = history
            delegate.enable(configuration, formats, history, adjusted(positionUs), joining,
                mayRenderStartOfStream, adjusted(startPositionUs), offsetUs, mediaPeriodId)
        }

        override fun replaceStream(
            formats: Array<out Format>, stream: SampleStream, startPositionUs: Long, offsetUs: Long,
            mediaPeriodId: MediaSource.MediaPeriodId,
        ) {
            streamOffsetUs = offsetUs
            periodId = mediaPeriodId
            val history = SubtitleSampleHistory(stream, formats.first())
            samples = history
            delegate.replaceStream(formats, history, adjusted(startPositionUs), offsetUs, mediaPeriodId)
        }

        // Media3 compares identity with the MediaPeriod's original SampleStream.
        override fun getStream(): SampleStream? = samples?.upstream

        override fun resetPosition(positionUs: Long, sampleStreamIsResetToKeyFrame: Boolean) {
            lastPositionUs = positionUs
            appliedOffsetMs = offsetMs.get().toInt()
            samples?.clear()
            delegate.resetPosition(adjusted(positionUs), sampleStreamIsResetToKeyFrame)
        }

        override fun supportsResetPositionWithoutKeyFrameReset(positionUs: Long): Boolean =
            delegate.supportsResetPositionWithoutKeyFrameReset(adjusted(positionUs))

        override fun getDurationToProgressUs(positionUs: Long, elapsedRealtimeUs: Long): Long =
            delegate.getDurationToProgressUs(adjusted(positionUs), elapsedRealtimeUs)

        override fun setTimeline(timeline: Timeline) {
            this.timeline = timeline
            delegate.setTimeline(timeline)
        }

        override fun setCurrentStreamFinal() {
            delegate.setCurrentStreamFinal()
            applyStreamEnd()
        }

        private fun applyStreamEnd() {
            // RendererHolder special-cases TextRenderer by instanceof, so forwarding wrappers
            // must propagate its end boundary themselves. A delay must never extend the movie.
            if (!delegate.isCurrentStreamFinal || delegate !is TextRenderer) return
            val id = periodId ?: return
            val index = timeline.getIndexOfPeriod(id.periodUid)
            if (index == C.INDEX_UNSET) return
            val period = timeline.getPeriod(index, Timeline.Period())
            val endUs = if (id.isAd) period.getAdDurationUs(id.adGroupIndex, id.adIndexInAdGroup) else period.durationUs
            if (endUs != C.TIME_UNSET) delegate.setFinalStreamEndPositionUs(adjusted(streamOffsetUs + endUs))
        }

        override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
            lastPositionUs = positionUs
            lastRealtimeUs = elapsedRealtimeUs
            refreshOffset()
            applyStreamEnd()
            samples?.discardBefore(positionUs - streamOffsetUs - HISTORY_US)
            delegate.render(adjusted(positionUs), elapsedRealtimeUs)
        }

        override fun handleMessage(messageType: Int, message: Any?) {
            if (messageType == REFRESH_OFFSET) refreshOffset()
            else delegate.handleMessage(messageType, message)
        }

        private fun refreshOffset() {
            val next = offsetMs.get().toInt()
            if (next == appliedOffsetMs) return
            appliedOffsetMs = next
            if (delegate.state == Renderer.STATE_DISABLED) return
            val history = samples ?: return
            // TextRenderer discards old cues. Replay encoded samples retained in memory to restore
            // both boundaries after moving its clock backwards; never seek/reopen the source.
            history.replay()
            delegate.resetPosition(adjusted(lastPositionUs), true)
            applyStreamEnd()
            do {
                val revision = history.readRevision
                delegate.render(adjusted(lastPositionUs), lastRealtimeUs)
            } while (history.readRevision != revision && history.isReplaying)
        }

        override fun disable() {
            delegate.disable()
            samples = null
            lastPositionUs = 0L
            lastRealtimeUs = 0L
        }

        override fun reset() {
            delegate.reset()
            samples = null
        }

        companion object {
            // Maximum travel between the two extrema (-10s -> +10s), plus read-ahead margin.
            private const val HISTORY_US = 21_000_000L
        }
    }
}
