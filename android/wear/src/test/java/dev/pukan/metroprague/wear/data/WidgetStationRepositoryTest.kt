package dev.pukan.metroprague.wear.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.pukan.metroprague.data.favorites.DataStoreFavoritesRepository
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.domain.model.LinePosition
import dev.pukan.metroprague.domain.model.Station
import dev.pukan.metroprague.domain.repository.StationRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WidgetStationRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val muzeum = FavoriteKey("muzeum", Line.A, "depo-hostivar")
    private val motol = FavoriteKey("nemocnice-motol", Line.A, "depo-hostivar")
    private val stations = listOf(
        Station("nemocnice-motol", "Nemocnice Motol", listOf(LinePosition(Line.A, 0))),
        Station("muzeum", "Muzeum", listOf(LinePosition(Line.A, 9))),
        Station("depo-hostivar", "Depo Hostivař", listOf(LinePosition(Line.A, 16))),
    )

    @Test
    fun `follows the choice and falls back to the first favorite`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            folder.root.resolve("test.preferences_pb")
        }
        val favorites = DataStoreFavoritesRepository(dataStore)
        val repository = WidgetStationRepository(
            dataStore,
            favorites,
            object : StationRepository {
                override fun getStations() = flowOf(stations)
            },
        )
        assertNull(repository.choice.first().selected)

        favorites.replaceAll(listOf(motol, muzeum))
        assertEquals(motol, repository.choice.first().selected?.key)

        repository.select(muzeum)
        assertEquals(muzeum, repository.choice.first().selected?.key)

        // Removed on the phone.
        favorites.replaceAll(listOf(motol))
        assertEquals(motol, repository.choice.first().selected?.key)
    }
}
