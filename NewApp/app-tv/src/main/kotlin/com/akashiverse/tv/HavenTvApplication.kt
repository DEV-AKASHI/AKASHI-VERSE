package com.akashiverse.tv

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.akashiverse.core.data.di.ProviderBootstrap
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * Aplicación Android TV de HAVEN.
 *
 * Acota el caché de imágenes en RAM (12 % máx.) para evitar tormentas de GC en televisores
 * con 1.5–2 GB de memoria total (Xiaomi MiTV-MOOR6).
 */
@HiltAndroidApp
class HavenTvApplication : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var providerBootstrap: ProviderBootstrap

    override fun newImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(context, 0.12)
                .build()
        }
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient })) }
        .build()

    override fun onCreate() {
        super.onCreate()
        providerBootstrap.start()
    }
}
