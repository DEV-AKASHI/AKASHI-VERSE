package com.akashiverse.core.model

/** Señal o canal disponible para un evento deportivo específico. */
data class SportsSignalOption(
    val id: String,
    val label: String,
    val embedUrl: String? = null,
    val directStreamUrl: String? = null,
)

/** Evento deportivo de la agenda diaria con sus señales asociadas. */
data class SportsAgendaEvent(
    val id: String,
    val title: String,
    val league: String? = null,
    val date: String? = null,
    val time: String,
    val startTimeIso: String? = null,
    val flagUrl: String? = null,
    val options: List<SportsSignalOption> = emptyList(),
)
