package com.akashiverse.core.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.extractor.text.CueDecoder

/** Playback-thread-only history of extracted Media3 cue samples, including overlapping long cues. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class SubtitleSampleHistory(
    val upstream: SampleStream,
    initialFormat: Format,
) : SampleStream {
    private data class Sample(val timeUs: Long, var endUs: Long, val keyFrame: Boolean,
        val bytes: ByteArray, val format: Format)

    private val decoder = CueDecoder()
    private val samples = mutableListOf<Sample>()
    private var retainedBytes = 0
    private var format = initialFormat
    private var replayIndex: Int? = null
    private var replayFormat: Format? = null
    var readRevision = 0L
        private set
    val isReplaying: Boolean get() = replayIndex != null

    fun replay() {
        replayIndex = 0.takeIf { samples.isNotEmpty() }
        replayFormat = null
    }

    fun clear() {
        samples.clear()
        retainedBytes = 0
        replayIndex = null
        replayFormat = null
    }

    fun discardBefore(positionUs: Long) {
        if (isReplaying) return
        for (index in samples.lastIndex downTo 0) {
            val sample = samples[index]
            if (sample.endUs != C.TIME_UNSET && sample.endUs < positionUs) removeSampleAt(index)
        }
    }

    private fun removeSampleAt(index: Int) {
        retainedBytes -= samples.removeAt(index).bytes.size
    }

    private fun makeRoomFor(byteCount: Int, referenceTimeUs: Long) {
        while (samples.isNotEmpty() && (samples.size >= MAX_SAMPLES || retainedBytes > MAX_BYTES - byteCount)) {
            // Prefer old samples that no longer cover the newest decoded position, keeping
            // long overlapping/unknown-end cues when possible. If all are active, evict oldest.
            val expired = samples.indexOfFirst { it.endUs != C.TIME_UNSET && it.endUs <= referenceTimeUs }
            removeSampleAt(if (expired >= 0) expired else 0)
        }
    }

    override fun isReady(): Boolean = isReplaying || upstream.isReady
    override fun maybeThrowError() = upstream.maybeThrowError()
    override fun getFlags(): Int = upstream.flags

    override fun readData(holder: FormatHolder, buffer: DecoderInputBuffer, readFlags: Int): Int {
        val index = replayIndex
        if (index != null) {
            val sample = samples[index]
            if (sample.format != replayFormat || readFlags and SampleStream.FLAG_REQUIRE_FORMAT != 0) {
                holder.format = sample.format
                replayFormat = sample.format
                readRevision++
                return C.RESULT_FORMAT_READ
            }
            buffer.timeUs = sample.timeUs
            buffer.setFlags(if (sample.keyFrame) C.BUFFER_FLAG_KEY_FRAME else 0)
            if (readFlags and SampleStream.FLAG_OMIT_SAMPLE_DATA == 0) {
                buffer.ensureSpaceForWrite(sample.bytes.size)
                buffer.data!!.put(sample.bytes)
            }
            if (readFlags and SampleStream.FLAG_PEEK == 0) {
                replayIndex = (index + 1).takeIf { it < samples.size }
                readRevision++
            }
            return C.RESULT_BUFFER_READ
        }
        val result = upstream.readData(holder, buffer, readFlags)
        if (result == C.RESULT_FORMAT_READ) format = holder.format ?: format
        if (result == C.RESULT_BUFFER_READ && !buffer.isEndOfStream &&
            readFlags and (SampleStream.FLAG_PEEK or SampleStream.FLAG_OMIT_SAMPLE_DATA) == 0 &&
            format.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) {
            val data = buffer.data!!.duplicate().apply { flip() }
            if (format.cueReplacementBehavior != Format.CUE_REPLACEMENT_BEHAVIOR_MERGE) {
                samples.lastOrNull()?.let { previous ->
                    previous.endUs = if (previous.endUs == C.TIME_UNSET) buffer.timeUs
                    else minOf(previous.endUs, buffer.timeUs)
                }
            }
            val byteCount = data.remaining()
            // The native renderer still consumes oversized cues; retaining a second copy is
            // optional. Such a cue cannot be restored from history after an offset reset.
            if (byteCount > MAX_BYTES) return result
            makeRoomFor(byteCount, buffer.timeUs)
            val bytes = ByteArray(byteCount).also { data.get(it) }
            val cues = decoder.decode(buffer.timeUs, bytes, 0, bytes.size)
            samples.add(Sample(buffer.timeUs, cues.endTimeUs, buffer.isKeyFrame, bytes, format))
            retainedBytes += byteCount
        }
        return result
    }

    override fun skipData(positionUs: Long): Int {
        clear()
        return upstream.skipData(positionUs)
    }

    private companion object {
        const val MAX_BYTES = 4 * 1024 * 1024
        const val MAX_SAMPLES = 512
    }
}
