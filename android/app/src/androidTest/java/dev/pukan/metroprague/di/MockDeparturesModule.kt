package dev.pukan.metroprague.di

import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn

/** Keeps instrumentation tests deterministic by using the mock repositories. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [LiveDeparturesModule::class])
internal object MockDeparturesModule {
    @Provides
    fun provideLiveDeparturesConfig(): LiveDeparturesConfig = LiveDeparturesConfig(useLiveDepartures = false)
}
