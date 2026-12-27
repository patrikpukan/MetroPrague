package dev.pukan.metroprague.wear.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.watchPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "watch_preferences",
)

@Module
@InstallIn(SingletonComponent::class)
object WearPreferencesModule {
    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.watchPreferencesDataStore
}
