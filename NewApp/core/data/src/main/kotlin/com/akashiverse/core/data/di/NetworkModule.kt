package com.akashiverse.core.data.di

import com.akashiverse.core.network.NetworkJson
import com.akashiverse.core.network.OkHttpFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpFactory.create()

    @Provides
    @Singleton
    fun provideJson(): Json = NetworkJson.default
}
