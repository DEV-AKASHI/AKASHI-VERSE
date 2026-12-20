package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.player.PlayerState
import org.junit.Assert.*
import org.junit.Test

class PlayerPreparationTest {
    @Test fun failureIsVisibleEvenWhenAnEarlierRequestStillSaysLoading() {
        assertNull(PlayerUiState(isLoading = true, error = "Unavailable").preparationMessage)
        assertNull(PlayerUiState(player = PlayerState(error = "Network failed")).preparationMessage)
    }
    @Test fun recoveryAndFirstConnectionHaveDifferentMessages() {
        val connecting = PlayerUiState(isLoading = false, player = PlayerState(isBuffering = true))
        val recovering = connecting.copy(player = connecting.player.copy(hasRenderedFirstFrame = true))
        assertNotEquals(connecting.preparationMessage, recovering.preparationMessage)
        assertNull(connecting.copy(player = PlayerState(hasRenderedFirstFrame = true)).preparationMessage)
    }
}
