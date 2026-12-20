package com.akashiverse.core.player

import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HavenTrackSelectorTest {


    @Test
    fun `videoQualityLabel maps standard resolutions cleanly`() {
        assertEquals("4K (2160p)", HavenTrackSelector.videoQualityLabel(2160))
        assertEquals("2K (1440p)", HavenTrackSelector.videoQualityLabel(1440))
        assertEquals("1080p", HavenTrackSelector.videoQualityLabel(1080))
        assertEquals("720p", HavenTrackSelector.videoQualityLabel(720))
        assertEquals("480p", HavenTrackSelector.videoQualityLabel(480))
        assertEquals("360p", HavenTrackSelector.videoQualityLabel(360))
    }

    @Test
    fun `extract on empty tracks returns empty snapshot`() {
        val snapshot = HavenTrackSelector.extract(Tracks.EMPTY, TrackSelectionParameters.DEFAULT)
        assertTrue(snapshot.videoQualities.isEmpty())
        assertTrue(snapshot.audioTracks.isEmpty())
        assertTrue(snapshot.subtitleTracks.isEmpty())
        assertEquals(0, snapshot.maxVideoHeightPx)
    }
}
