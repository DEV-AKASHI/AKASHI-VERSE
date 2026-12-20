package com.akashiverse.core.data.di

import com.akashiverse.core.data.CatalogRepositoryImpl
import com.akashiverse.core.data.ExploreRepositoryImpl
import com.akashiverse.core.data.GitHubAppUpdateRepository
import com.akashiverse.core.data.IptvRepositoryImpl
import com.akashiverse.core.data.LibraryRepositoryImpl
import com.akashiverse.core.data.SettingsRepositoryImpl
import com.akashiverse.core.data.SportsRepositoryImpl
import com.akashiverse.core.domain.repository.AppUpdateRepository
import com.akashiverse.core.domain.repository.CatalogRepository
import com.akashiverse.core.domain.repository.ExploreRepository
import com.akashiverse.core.domain.repository.IptvRepository
import com.akashiverse.core.domain.repository.LibraryRepository
import com.akashiverse.core.domain.repository.SettingsRepository
import com.akashiverse.core.domain.repository.SportsRepository
import com.akashiverse.core.domain.usecase.DiscoverMediaUseCase
import com.akashiverse.core.domain.usecase.GetHomeCatalogUseCase
import com.akashiverse.core.domain.usecase.ResolveStreamUseCase
import com.akashiverse.core.domain.usecase.SaveWatchProgressUseCase
import com.akashiverse.core.domain.usecase.SearchMediaUseCase
import com.akashiverse.core.domain.usecase.ToggleFavoriteUseCase
import com.akashiverse.iptv.source.CachingPlaylistSourceRepository
import com.akashiverse.iptv.source.PlaylistLoader
import com.akashiverse.iptv.source.PlaylistSourceRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: com.akashiverse.core.data.AccountRepositoryImpl): com.akashiverse.core.domain.repository.AccountRepository
    @Binds
    @Singleton
    abstract fun bindCatalogRepository(impl: CatalogRepositoryImpl): CatalogRepository

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(impl: LibraryRepositoryImpl): LibraryRepository

    @Binds
    @Singleton
    abstract fun bindIptvRepository(impl: IptvRepositoryImpl): IptvRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindExploreRepository(impl: ExploreRepositoryImpl): ExploreRepository

    @Binds
    @Singleton
    abstract fun bindSportsRepository(impl: SportsRepositoryImpl): SportsRepository

    @Binds
    @Singleton
    abstract fun bindAppUpdateRepository(impl: GitHubAppUpdateRepository): AppUpdateRepository

    @Binds
    @Singleton
    abstract fun bindProgramGuide(impl: com.akashiverse.core.data.ProgramGuideRepositoryImpl): com.akashiverse.core.domain.repository.ProgramGuideRepository

    @Binds
    @Singleton
    abstract fun bindLibrarySync(impl: com.akashiverse.core.data.LibrarySyncRepositoryImpl): com.akashiverse.core.domain.repository.LibrarySyncRepository

    companion object {
        @Provides
        @Singleton
        fun providePlaylistSourceRepository(client: OkHttpClient): PlaylistSourceRepository =
            CachingPlaylistSourceRepository(loader = PlaylistLoader(client))

        @Provides
        @Singleton
        fun provideGetHomeCatalogUseCase(repository: CatalogRepository) =
            GetHomeCatalogUseCase(repository)

        @Provides
        @Singleton
        fun provideSearchMediaUseCase(repository: CatalogRepository) =
            SearchMediaUseCase(repository)

        @Provides
        @Singleton
        fun provideDiscoverMediaUseCase(repository: CatalogRepository) =
            DiscoverMediaUseCase(repository)

        @Provides
        @Singleton
        fun provideResolveStreamUseCase(repository: CatalogRepository) =
            ResolveStreamUseCase(repository)

        @Provides
        @Singleton
        fun provideToggleFavoriteUseCase(repository: LibraryRepository) =
            ToggleFavoriteUseCase(repository)

        @Provides
        @Singleton
        fun provideSaveWatchProgressUseCase(repository: LibraryRepository) =
            SaveWatchProgressUseCase(repository)
    }
}
