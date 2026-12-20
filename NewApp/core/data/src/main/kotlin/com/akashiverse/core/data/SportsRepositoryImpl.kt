package com.akashiverse.core.data

import com.akashiverse.core.data.di.ProviderBootstrap
import com.akashiverse.core.domain.repository.SportsRepository
import com.akashiverse.core.model.SportsAgendaEvent
import com.akashiverse.core.model.SportsSignalOption
import com.akashiverse.core.model.StreamFormat
import com.akashiverse.core.model.StreamSource
import com.akashiverse.providers.peliapi.PeliapiApiFactory
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SportsRepositoryImpl @Inject constructor(
    private val providerBootstrap: ProviderBootstrap,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) : SportsRepository {

    override suspend fun getAgenda(): Result<List<SportsAgendaEvent>> = runCatching {
        providerBootstrap.awaitReady()
        val baseUrl = providerBootstrap.effectiveBaseUrl.first().orEmpty().trim()
        require(baseUrl.isNotBlank()) { "Haven API no configurada" }
        val api = PeliapiApiFactory.create(baseUrl, okHttpClient, json)
        val response = api.sportsEvents()
        if (!response.success || response.data == null) {
            error("No se pudo cargar la agenda deportiva")
        }
        response.data.orEmpty().mapNotNull { dto ->
            val title = dto.title.trim()
            if (title.isEmpty()) return@mapNotNull null
            SportsAgendaEvent(
                id = dto.id.ifBlank { "ev-${title.hashCode()}" },
                title = title,
                league = dto.league?.trim()?.takeIf { it.isNotEmpty() },
                date = dto.date?.trim()?.takeIf { it.isNotEmpty() },
                time = dto.time?.trim()?.takeIf { it.isNotEmpty() } ?: "HOY",
                startTimeIso = dto.startTimeIso?.trim()?.takeIf { it.isNotEmpty() },
                flagUrl = dto.logo?.trim()?.takeIf { it.isNotEmpty() },
                options = dto.options.mapIndexedNotNull { idx, opt ->
                    val label = opt.label.trim().ifBlank { "Señal ${idx + 1}" }
                    val embed = opt.embedUrl?.trim()?.takeIf { it.isNotEmpty() }
                    val direct = opt.streamUrl?.trim()?.takeIf { it.isNotEmpty() }
                    if (embed == null && direct == null) return@mapIndexedNotNull null
                    SportsSignalOption(
                        id = opt.id.ifBlank { "sig-${idx + 1}" },
                        label = label,
                        embedUrl = embed,
                        directStreamUrl = direct,
                    )
                },
            )
        }
    }

    override suspend fun resolveSignal(embedUrl: String): Result<StreamSource> = runCatching {
        providerBootstrap.awaitReady()
        val baseUrl = providerBootstrap.effectiveBaseUrl.first().orEmpty().trim()
        require(baseUrl.isNotBlank()) { "Haven API no configurada" }
        val api = PeliapiApiFactory.create(baseUrl, okHttpClient, json)
        val response = api.resolveSportsStream(embedUrl)
        val data = response.data
        if (!response.success || data == null || data.streamUrl.isBlank()) {
            error("Señal no disponible en este momento")
        }
        val fmt = when (data.format?.uppercase()) {
            "DASH" -> StreamFormat.DASH
            "MP4" -> StreamFormat.MP4
            else -> StreamFormat.HLS
        }
        StreamSource(
            url = data.streamUrl,
            format = fmt,
            headers = data.headers,
        )
    }
}
