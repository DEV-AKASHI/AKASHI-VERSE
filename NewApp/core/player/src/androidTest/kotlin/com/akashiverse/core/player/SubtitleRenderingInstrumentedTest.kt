package com.akashiverse.core.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.extractor.text.CueEncoder
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akashiverse.core.model.SubtitlePosition
import com.akashiverse.core.model.PlaybackPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicLong

/** Uses real Cue parcel encoding and SampleStream contracts, without a URL or player source. */
@RunWith(AndroidJUnit4::class)
@androidx.annotation.OptIn(UnstableApi::class)
class SubtitleRenderingInstrumentedTest {
    @Test
    fun realTextRendererMovesBothBoundariesAndRestoresEarlierCuesWhilePaused() {
        val format = Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_MEDIA3_CUES)
            .setCueReplacementBehavior(Format.CUE_REPLACEMENT_BEHAVIOR_REPLACE).build()
        val payload = CueEncoder().encode(listOf(Cue.Builder().setText("Caption").build()), 2_000_000L)
        var consumed = false
        val stream = object : SampleStream {
            override fun isReady() = true
            override fun maybeThrowError() = Unit
            override fun skipData(positionUs: Long) = 0
            override fun readData(holder: FormatHolder, buffer: DecoderInputBuffer, flags: Int): Int {
                if (consumed) return C.RESULT_NOTHING_READ
                buffer.timeUs = 5_000_000L
                buffer.setFlags(C.BUFFER_FLAG_KEY_FRAME)
                if (flags and SampleStream.FLAG_OMIT_SAMPLE_DATA == 0) {
                    buffer.ensureSpaceForWrite(payload.size)
                    buffer.data!!.put(payload)
                }
                if (flags and SampleStream.FLAG_PEEK == 0) consumed = true
                return C.RESULT_BUFFER_READ
            }
        }
        var shown = emptyList<Cue>()
        val output = object : TextOutput {
            override fun onCues(cueGroup: CueGroup) { shown = cueGroup.cues }
        }
        val offset = AtomicLong(2_000L)
        val renderer = SubtitleOffsetRenderersFactory.SubtitleOffsetRenderer(TextRenderer(output, null), offset)
        // Real ExoPlayer uses a positive renderer epoch; sample timestamps remain period-relative.
        val epoch = 1_000_000_000_000L
        renderer.enable(RendererConfiguration.DEFAULT, arrayOf(format), stream, epoch,
            false, true, epoch, epoch, MediaSource.MediaPeriodId(Any()))
        renderer.start()
        renderer.render(epoch + 6_999_999L, 0L)
        assertTrue(shown.isEmpty())
        renderer.render(epoch + 7_000_000L, 0L)
        assertEquals("Caption", shown.single().text.toString())
        renderer.render(epoch + 9_000_000L, 0L)
        assertTrue(shown.isEmpty())
        renderer.stop() // Offset edits must work while paused, using media time rather than a timer.
        offset.set(4_000L)
        renderer.handleMessage(Renderer.MSG_CUSTOM_BASE, null)
        assertEquals("Caption", shown.single().text.toString())
        offset.set(-2_000L)
        renderer.handleMessage(Renderer.MSG_CUSTOM_BASE, null)
        assertTrue(shown.isEmpty())
        renderer.resetPosition(epoch, true)
        renderer.disable()
        assertTrue(shown.isEmpty())
        renderer.reset()
        renderer.release()
    }

    @Test
    fun orderedAudioPreferencesStopAtOriginalAndKeepDefaultUnspecified() {
        val ordered = HavenTrackSelector.applyAudioPriority(TrackSelectionParameters.DEFAULT, PlaybackPreferences(
            effectiveAudioLanguages = listOf("fr", "es-419", "original", "ja")))
        assertEquals(listOf("fr", "es-419"), ordered.preferredAudioLanguages)
        val original = HavenTrackSelector.applyAudioPriority(ordered, PlaybackPreferences(
            effectiveAudioLanguages = listOf("original")))
        assertTrue(original.preferredAudioLanguages.isEmpty())
    }

    @Test
    fun strictNetworkCapRejectsHigherOnlyProgressiveButAllowsRealLowerVariants() {
        fun tracks(vararg heights: Int): Tracks {
            val group = TrackGroup("video", *heights.map { height ->
                Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).setWidth(height * 16 / 9).setHeight(height).build()
            }.toTypedArray())
            return Tracks(listOf(Tracks.Group(group, false, IntArray(heights.size) { C.FORMAT_HANDLED }, BooleanArray(heights.size))))
        }
        assertTrue(HavenTrackSelector.hasOnlyVideoAboveLimit(tracks(1080), 480))
        assertFalse(HavenTrackSelector.hasOnlyVideoAboveLimit(tracks(1080, 480, 360), 480))
        assertFalse(HavenTrackSelector.hasOnlyVideoAboveLimit(tracks(480), 480))
        assertFalse(HavenTrackSelector.hasOnlyVideoAboveLimit(tracks(Format.NO_VALUE), 480))
        assertFalse(HavenTrackSelector.hasOnlyVideoAboveLimit(Tracks.EMPTY, 480))
    }

    @Test
    fun explicitAndUnpositionedCuesRespectUserPlacementWhileNullKeepsLegacyLayout() {
        val cues = listOf(Cue.Builder().setText("Default").build(),
            Cue.Builder().setText("Positioned").setLine(0.4f, Cue.LINE_TYPE_FRACTION).build())
        assertSame(cues, positionSubtitleCues(cues, null))
        for (position in SubtitlePosition.entries) {
            positionSubtitleCues(cues, position).forEach { cue ->
                assertEquals(1f - position.bottomPadding, cue.line, 0.001f)
                assertEquals(Cue.LINE_TYPE_FRACTION, cue.lineType)
                assertEquals(if (position == SubtitlePosition.TOP) Cue.ANCHOR_TYPE_START else Cue.ANCHOR_TYPE_END, cue.lineAnchor)
            }
        }
    }

    @Test
    fun movingClockBackReplaysConsumedSamplesIncludingLongOverlapsWithoutReadingUpstream() {
        val format = Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_MEDIA3_CUES)
            .setCueReplacementBehavior(Format.CUE_REPLACEMENT_BEHAVIOR_MERGE).build()
        val encoder = CueEncoder()
        val payloads = listOf(
            0L to encoder.encode(listOf(Cue.Builder().setText("Long overlapping cue").build()), 90_000_000L),
            30_000_000L to encoder.encode(listOf(Cue.Builder().setText("Short cue").build()), 1_000_000L),
        )
        var upstreamReads = 0
        var index = 0
        val upstream = object : SampleStream {
            override fun isReady() = true
            override fun maybeThrowError() = Unit
            override fun skipData(positionUs: Long) = 0
            override fun readData(holder: FormatHolder, buffer: DecoderInputBuffer, flags: Int): Int {
                upstreamReads++
                if (index == payloads.size) {
                    buffer.setFlags(C.BUFFER_FLAG_END_OF_STREAM)
                } else {
                    val (time, bytes) = payloads[index++]
                    buffer.timeUs = time
                    buffer.setFlags(C.BUFFER_FLAG_KEY_FRAME)
                    buffer.ensureSpaceForWrite(bytes.size)
                    buffer.data!!.put(bytes)
                }
                return C.RESULT_BUFFER_READ
            }
        }
        val history = SubtitleSampleHistory(upstream, format)
        val holder = FormatHolder()
        val buffer = DecoderInputBuffer(DecoderInputBuffer.BUFFER_REPLACEMENT_MODE_NORMAL)
        repeat(2) { buffer.clear(); history.readData(holder, buffer, 0) }
        history.discardBefore(20_000_000L)
        history.replay()
        assertEquals(C.RESULT_FORMAT_READ, history.readData(holder, buffer, 0))
        buffer.clear()
        val peek = SampleStream.FLAG_PEEK or SampleStream.FLAG_OMIT_SAMPLE_DATA
        assertEquals(C.RESULT_BUFFER_READ, history.readData(holder, buffer, peek))
        assertEquals(0L, buffer.timeUs)
        assertTrue(history.isReplaying)
        buffer.clear()
        history.readData(holder, buffer, 0)
        assertEquals(0L, buffer.timeUs)
        buffer.clear()
        history.readData(holder, buffer, 0)
        assertEquals(30_000_000L, buffer.timeUs)
        assertFalse(history.isReplaying)
        assertEquals(2, upstreamReads)
        history.clear() // Real seek/stop must never replay samples from the previous position.
        history.replay()
        assertFalse(history.isReplaying)
    }
}
