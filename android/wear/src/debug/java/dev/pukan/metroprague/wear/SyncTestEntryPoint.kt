package dev.pukan.metroprague.wear

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.pukan.metroprague.domain.repository.FavoritesRepository
import dev.pukan.metroprague.wear.data.FavoritesSync

/** Lets instrumentation tests, which run with the real application, reach the favorites. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SyncTestEntryPoint {
    fun favoritesSync(): FavoritesSync
    fun favoritesRepository(): FavoritesRepository
}
