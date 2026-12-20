package com.akashiverse.core.player

import androidx.media3.common.TrackSelectionParameters
import com.akashiverse.core.model.VideoQualityPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HavenQualityPreferenceTest {
    @Test
    fun uhdSelectsHighestSupportedTrackWithoutThePhoneViewportLimitingIt() {
        val result = HavenTrackSelector.applyQualityPreference(TrackSelectionParameters.DEFAULT, VideoQualityPreference.UHD_4K)
        assertEquals(2160, result.maxVideoHeight)
        assertTrue(result.forceHighestSupportedBitrate)
        assertFalse(result.isViewportSizeLimitedByPhysicalDisplaySize)
    }

    @Test
    fun maximumAutoSelectsTheBestSupportedTrackAndAUserChosenCeilingIsRespected() {
        val uhd = HavenTrackSelector.applyQualityPreference(TrackSelectionParameters.DEFAULT, VideoQualityPreference.UHD_4K)
        val auto = HavenTrackSelector.applyQualityPreference(uhd, VideoQualityPreference.AUTO)
        assertTrue(auto.forceHighestSupportedBitrate)
        assertFalse(auto.isViewportSizeLimitedByPhysicalDisplaySize)
        assertEquals(Int.MAX_VALUE, auto.maxVideoHeight)
        val hd = HavenTrackSelector.applyQualityPreference(uhd, VideoQualityPreference.P720)
        assertEquals(720, hd.maxVideoHeight)
        assertTrue(hd.forceHighestSupportedBitrate)
    }
}
