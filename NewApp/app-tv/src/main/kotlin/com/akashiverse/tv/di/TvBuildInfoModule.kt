package com.akashiverse.tv.di

import com.akashiverse.core.model.HavenAppBuildInfo
import com.akashiverse.core.model.HavenAppVariant
import com.akashiverse.tv.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TvBuildInfoModule {
    @Provides
    @Singleton
    fun provideHavenAppBuildInfo(): HavenAppBuildInfo = HavenAppBuildInfo(
        variant = HavenAppVariant.TV,
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        isDebug = BuildConfig.DEBUG,
        applicationId = BuildConfig.APPLICATION_ID,
        githubRepository = BuildConfig.GITHUB_UPDATES_REPO,
    )
}
