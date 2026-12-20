package com.akashiverse.core.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.MimeTypes
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Media3 TrackGroup needs Android TextUtils; exercise the real implementation on Android. */
@RunWith(AndroidJUnit4::class)
class HavenTrackSelectorInstrumentedTest {
    @Test
    fun allSupportedSubtitlesInOneGroupAreSelectableAndOffStaysOff() {
        val group = TrackGroup("subs",
            Format.Builder().setSampleMimeType(MimeTypes.TEXT_VTT).setLanguage("es").setLabel("Español").build(),
            Format.Builder().setSampleMimeType(MimeTypes.TEXT_VTT).setLanguage("en").setLabel("English").build(),
        )
        val tracks = Tracks(listOf(Tracks.Group(group, false,
            intArrayOf(C.FORMAT_HANDLED, C.FORMAT_HANDLED), booleanArrayOf(false, false))))
        val off = HavenTrackSelector.applySubtitleTrack(TrackSelectionParameters.DEFAULT, tracks, "off")
        val snapshot = HavenTrackSelector.extract(tracks, off)
        assertEquals(listOf("off", "0:0", "0:1"), snapshot.subtitleTracks.map { it.id })
        assertTrue(snapshot.subtitleTracks.first().selected)
        assertTrue(snapshot.subtitleTracks.drop(1).none { it.selected })
        val english = HavenTrackSelector.applySubtitleTrack(off, tracks, "0:1")
        assertTrue(C.TRACK_TYPE_TEXT !in english.disabledTrackTypes)
        assertEquals(listOf(1), english.overrides[group]?.trackIndices)
    }

}
