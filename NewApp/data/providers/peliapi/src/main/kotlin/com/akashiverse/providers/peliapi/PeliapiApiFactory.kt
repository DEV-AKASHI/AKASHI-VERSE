package com.akashiverse.providers.peliapi

import com.akashiverse.core.network.NetworkJson
import com.akashiverse.core.network.OkHttpFactory
import com.akashiverse.core.network.RetrofitFactory
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/** Construye el cliente peliapi con la configuración HTTP compartida y cabecera opcional de Real-Debrid (solo HTTPS). */
object PeliapiApiFactory {
    fun create(
        baseUrl: String,
        client: OkHttpClient = OkHttpFactory.create(),
        json: Json = NetworkJson.default,
        realDebridTokenProvider: () -> String = { "" },
    ): PeliapiApi {
        val effectiveClient = client.newBuilder()
            .addInterceptor { chain ->
                val original = chain.request()
                val token = realDebridTokenProvider().trim()
                if (token.isNotEmpty() && original.url.isHttps) {
                    chain.proceed(
                        original.newBuilder()
                            .header("X-Real-Debrid-Token", token)
                            .build(),
                    )
                } else {
                    chain.proceed(original)
                }
            }
            .build()
        return RetrofitFactory.create(baseUrl, effectiveClient, json).create(PeliapiApi::class.java)
    }
}
