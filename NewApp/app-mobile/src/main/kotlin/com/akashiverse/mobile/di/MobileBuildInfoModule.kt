package com.akashiverse.mobile.di

import com.akashiverse.core.model.HavenAppBuildInfo
import com.akashiverse.core.model.HavenAppVariant
import com.akashiverse.mobile.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MobileBuildInfoModule {
    @Provides
    @Singleton
    fun provideHavenAppBuildInfo(): HavenAppBuildInfo = HavenAppBuildInfo(
        variant = HavenAppVariant.MOBILE,
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        isDebug = BuildConfig.DEBUG,
        applicationId = BuildConfig.APPLICATION_ID,
        githubRepository = BuildConfig.GITHUB_UPDATES_REPO,
    )
}
