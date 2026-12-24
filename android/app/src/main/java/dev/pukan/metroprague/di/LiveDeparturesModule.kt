package dev.pukan.metroprague.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Every app build is live. Instrumentation tests replace this module to stay off the network. */
@Module
@InstallIn(SingletonComponent::class)
internal object LiveDeparturesModule {
    @Provides
    fun provideLiveDeparturesConfig(): LiveDeparturesConfig = LiveDeparturesConfig(useLiveDepartures = true)
}

internal data class LiveDeparturesConfig(val useLiveDepartures: Boolean)
