package com.akashiverse.core.network

import kotlinx.serialization.json.Json

/** Configuración JSON tolerante con respuestas de APIs externas. */
object NetworkJson {
    val default: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }
}
