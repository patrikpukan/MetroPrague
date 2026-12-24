package dev.pukan.metroprague.di

import android.app.LocaleManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.pukan.metroprague.data.preferences.AppLanguageRepository
import dev.pukan.metroprague.data.preferences.DataStoreUserPreferencesRepository
import dev.pukan.metroprague.data.preferences.LocaleManagerAppLanguageRepository
import dev.pukan.metroprague.data.preferences.UserPreferencesRepository
import javax.inject.Singleton

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_preferences",
)

@Module
@InstallIn(SingletonComponent::class)
abstract class PreferencesModule {

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(
        impl: DataStoreUserPreferencesRepository,
    ): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindAppLanguageRepository(
        impl: LocaleManagerAppLanguageRepository,
    ): AppLanguageRepository

    companion object {
        @Provides
        @Singleton
        @JvmStatic
        fun provideDataStore(
            @ApplicationContext context: Context,
        ): DataStore<Preferences> = context.userPreferencesDataStore

        @Provides
        fun provideLocaleManager(
            @ApplicationContext context: Context,
        ): LocaleManager = context.getSystemService(LocaleManager::class.java)
    }
}
