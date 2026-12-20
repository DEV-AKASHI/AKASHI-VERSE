package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.LibrarySyncState
import kotlinx.coroutines.flow.StateFlow

interface LibrarySyncRepository {
    val state: StateFlow<LibrarySyncState>
    suspend fun createPairing()
    suspend fun join(code: String)
    suspend fun synchronize()
    suspend fun unlink()
}
