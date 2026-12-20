package com.akashiverse.core.data.di

import com.akashiverse.providers.peliapi.PeliapiApiFactory
import com.akashiverse.providers.peliapi.PeliapiProvider
import com.akashiverse.providers.registry.ProviderRegistry
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Registro de proveedores vacío al arrancar.
 *
 * `ProviderBootstrap` es quien inscribe `peliapi` cuando conoce la URL efectiva; así el registro
 * sobrevive a cambios de configuración sin reconstruir el grafo de Hilt.
 */
@Module
@InstallIn(SingletonComponent::class)
object ProvidersModule {
    @Provides
    @Singleton
    fun provideProviderRegistry(): ProviderRegistry = ProviderRegistry()
}
