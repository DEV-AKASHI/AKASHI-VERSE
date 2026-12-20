package com.akashiverse.core.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Cliente HTTP único para los módulos de datos. */
object OkHttpFactory {
    const val DEFAULT_USER_AGENT: String =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    fun create(userAgent: String = DEFAULT_USER_AGENT): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .apply { if (chain.request().header("User-Agent") == null) header("User-Agent", userAgent) }
                .build()
            chain.proceed(request)
        }
        .build()
}
