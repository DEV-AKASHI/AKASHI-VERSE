package com.akashiverse.core.domain.usecase

import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.model.WatchProgress

class SaveWatchProgressUseCase(private val repository: LibraryRepository) {
    suspend operator fun invoke(progress: WatchProgress) = repository.saveProgress(progress)
}
