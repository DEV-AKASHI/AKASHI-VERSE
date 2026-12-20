package com.akashiverse.core.domain.repository

import com.akashiverse.core.model.SportsAgendaEvent
import com.akashiverse.core.model.StreamSource

/** Repositorio exclusivo de la agenda deportiva y resolución de señales por evento. */
interface SportsRepository {
    suspend fun getAgenda(): Result<List<SportsAgendaEvent>>
    suspend fun resolveSignal(embedUrl: String): Result<StreamSource>
}
