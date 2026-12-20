package com.akashiverse.core.player

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Un único `ExoPlayer` para toda la app: VOD y zapping comparten instancia y buffer. */
@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {
    @Provides
    @Singleton
    fun providePlayerController(@ApplicationContext context: Context): HavenPlayerController =
        HavenPlayerController(context)
}
