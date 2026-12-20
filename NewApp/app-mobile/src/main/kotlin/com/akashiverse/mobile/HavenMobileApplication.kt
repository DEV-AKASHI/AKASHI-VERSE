package com.akashiverse.mobile

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.akashiverse.core.data.di.ProviderBootstrap
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * Aplicación móvil de HAVEN.
 *
 * Arranca `ProviderBootstrap` para que Haven API se registre con la URL configurada
 * sin bloquear el arranque, y configura Coil con el `OkHttpClient` compartido (User-Agent
 * y timeouts) para cargar pósters de forma fiable.
 */
@HiltAndroidApp
class HavenMobileApplication : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var providerBootstrap: ProviderBootstrap

    @Inject
    lateinit var okHttpClient: OkHttpClient

    override fun onCreate() {
        super.onCreate()
        providerBootstrap.start()
    }

    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.18)
                    .build()
            }
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .crossfade(false)
            .build()
}
