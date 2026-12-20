package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.ProgramGuideState
import kotlinx.coroutines.flow.StateFlow

interface ProgramGuideRepository {
    val state: StateFlow<ProgramGuideState>
    suspend fun configure(url: String)
    suspend fun refresh(force: Boolean = false)
}
