package dev.pukan.metroprague.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.pukan.metroprague.BuildConfig
import dev.pukan.metroprague.domain.model.AppVersion

@Module
@InstallIn(SingletonComponent::class)
object AppVersionModule {

    @Provides
    fun provideAppVersion(): AppVersion =
        AppVersion(name = BuildConfig.VERSION_NAME, code = BuildConfig.VERSION_CODE)
}
