package com.akashiverse.core.network

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Retrofit con kotlinx.serialization y timeouts aptos para resolución de streams. */
object RetrofitFactory {
    fun create(
        baseUrl: String,
        client: OkHttpClient = OkHttpFactory.create(),
        json: Json = NetworkJson.default,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(normalizeBaseUrl(baseUrl))
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private fun normalizeBaseUrl(baseUrl: String): String =
        if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/"
}
