package dev.pukan.metroprague.ui.screens.home

import dev.pukan.metroprague.domain.model.Departure
import dev.pukan.metroprague.domain.model.DepartureBoard
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.domain.model.LinePosition
import dev.pukan.metroprague.domain.model.Station
import dev.pukan.metroprague.domain.repository.DepartureRepository
import dev.pukan.metroprague.domain.repository.FavoritesRepository
import dev.pukan.metroprague.domain.repository.MetroDataRepository
import dev.pukan.metroprague.domain.repository.MetroDataStatus
import dev.pukan.metroprague.domain.repository.StationRepository
import dev.pukan.metroprague.ui.model.DepartureDisplay
import dev.pukan.metroprague.ui.model.FollowingDepartureDisplay
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val now = Instant.parse("2026-08-05T10:00:00Z")
    private val fixedClock = Clock.fixed(now, ZoneId.of("Europe/Prague"))
    private val stations = listOf(
        Station("nemocnice-motol", "Nemocnice Motol", listOf(LinePosition(Line.A, 0))),
        Station("muzeum", "Muzeum", listOf(LinePosition(Line.A, 9))),
        Station("depo-hostivar", "Depo Hostivař", listOf(LinePosition(Line.A, 16))),
        Station("zlicin", "Zličín", listOf(LinePosition(Line.B, 0))),
        Station("florenc", "Florenc", listOf(LinePosition(Line.B, 14))),
        Station("cerny-most", "Černý Most", listOf(LinePosition(Line.B, 23))),
    )
    private val muzeumFavorite = FavoriteKey("muzeum", Line.A, "depo-hostivar")
    private val florencFavorite = FavoriteKey("florenc", Line.B, "zlicin")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `no favorites finishes loading with empty list`() = runTest {
        val viewModel = viewModel(FakeFavoritesRepository())
        collectUiState(viewModel)

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(emptyList<FavoriteCardUiState>(), viewModel.uiState.value.favorites)
    }

    @Test
    fun `two favorites resolve names and preserve stored order`() = runTest {
        val favorites = FakeFavoritesRepository(listOf(florencFavorite, muzeumFavorite))
        val viewModel = viewModel(
            favoritesRepository = favorites,
            boards = mapOf(
                "florenc" to board("florenc", Line.B, "Zličín"),
                "muzeum" to board("muzeum", Line.A, "Depo Hostivař"),
            ),
        )
        collectUiState(viewModel)

        assertEquals(listOf("Florenc", "Muzeum"), viewModel.uiState.value.favorites.map { it.stationName })
        assertEquals(listOf("Zličín", "Depo Hostivař"), viewModel.uiState.value.favorites.map { it.terminusName })
        assertEquals(
            listOf(DepartureDisplay.Countdown(3, 0), DepartureDisplay.Countdown(3, 0)),
            viewModel.uiState.value.favorites.map { it.nextDeparture },
        )
    }

    @Test
    fun `removing favorite removes its card and undo restores original position`() = runTest {
        val favorites = FakeFavoritesRepository(listOf(florencFavorite, muzeumFavorite))
        val viewModel = viewModel(
            favoritesRepository = favorites,
            boards = mapOf(
                "florenc" to board("florenc", Line.B, "Zličín"),
                "muzeum" to board("muzeum", Line.A, "Depo Hostivař"),
            ),
        )
        collectUiState(viewModel)

        viewModel.onRemoveFavorite(florencFavorite)
        assertEquals(listOf(muzeumFavorite), viewModel.uiState.value.favorites.map { it.key })

        viewModel.onUndoRemoveFavorite(florencFavorite)
        assertEquals(
            listOf(florencFavorite, muzeumFavorite),
            viewModel.uiState.value.favorites.map { it.key },
        )
    }

    @Test
    fun `second matching departure populates followingDeparture without seconds`() = runTest {
        val favorites = FakeFavoritesRepository(listOf(muzeumFavorite))
        val twoTrainBoard = DepartureBoard(
            stationId = "muzeum",
            departures = listOf(
                Departure(
                    tripId = "first",
                    line = Line.A,
                    headsign = "Depo Hostivař",
                    scheduled = now.plusSeconds(141),
                    predicted = now.plusSeconds(141),
                    delaySeconds = 0,
                    isAtStop = false,
                    isCanceled = false,
                ),
                Departure(
                    tripId = "second",
                    line = Line.A,
                    headsign = "Depo Hostivař",
                    scheduled = now.plusSeconds(5 * 60 + 48),
                    predicted = now.plusSeconds(5 * 60 + 48),
                    delaySeconds = 0,
                    isAtStop = false,
                    isCanceled = false,
                ),
            ),
        )
        val viewModel = viewModel(
            favoritesRepository = favorites,
            boards = mapOf("muzeum" to twoTrainBoard),
        )
        collectUiState(viewModel)

        val card = viewModel.uiState.value.favorites.single()
        assertEquals(DepartureDisplay.Countdown(2, 21), card.nextDeparture)
        assertEquals(FollowingDepartureDisplay.InMinutes(5), card.followingDeparture)
    }

    @Test
    fun `unknown station favorite is dropped while valid sibling survives`() = runTest {
        val unknown = FavoriteKey("unknown", Line.A, "depo-hostivar")
        val viewModel = viewModel(
            favoritesRepository = FakeFavoritesRepository(listOf(unknown, muzeumFavorite)),
            boards = mapOf("muzeum" to board("muzeum", Line.A, "Depo Hostivař")),
        )
        collectUiState(viewModel)

        assertEquals(listOf(muzeumFavorite), viewModel.uiState.value.favorites.map { it.key })
    }

    @Test
    fun `board without departures displays no service`() = runTest {
        val viewModel = viewModel(
            favoritesRepository = FakeFavoritesRepository(listOf(muzeumFavorite)),
            boards = mapOf("muzeum" to DepartureBoard("muzeum", emptyList())),
        )
        collectUiState(viewModel)

        assertEquals(
            DepartureDisplay.NoService,
            viewModel.uiState.value.favorites.single().nextDeparture,
        )
    }

    @Test
    fun `undo preserves persisted order even when unresolved favorite precedes removed item`() = runTest {
        val unknown = FavoriteKey("unknown", Line.A, "depo-hostivar")
        val favorites = FakeFavoritesRepository(listOf(unknown, florencFavorite, muzeumFavorite))
        val viewModel = viewModel(
            favoritesRepository = favorites,
            boards = mapOf(
                "florenc" to board("florenc", Line.B, "Zličín"),
                "muzeum" to board("muzeum", Line.A, "Depo Hostivař"),
            ),
        )
        collectUiState(viewModel)

        viewModel.onRemoveFavorite(muzeumFavorite)
        assertEquals(listOf(florencFavorite), viewModel.uiState.value.favorites.map { it.key })

        viewModel.onUndoRemoveFavorite(muzeumFavorite)
        assertEquals(
            listOf(unknown, florencFavorite, muzeumFavorite),
            favorites.favorites.value,
        )
        assertEquals(
            listOf(florencFavorite, muzeumFavorite),
            viewModel.uiState.value.favorites.map { it.key },
        )
    }

    @Test
    fun `second onScreenEntered while refresh is running keeps indicator active`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var refreshCalls = 0
        val viewModel = viewModel(
            favoritesRepository = FakeFavoritesRepository(listOf(muzeumFavorite)),
            boards = mapOf("muzeum" to board("muzeum", Line.A, "Depo Hostivař")),
            metroDataRepository = object : MetroDataRepository {
                override val status: Flow<MetroDataStatus> = flowOf(MetroDataStatus())
                override suspend fun reload() = Unit
                override suspend fun refreshStations(stationIds: Set<String>) {
                    refreshCalls++
                    gate.await()
                }
            },
        )
        collectUiState(viewModel)

        viewModel.onScreenEntered()
        assertTrue(viewModel.uiState.value.isRefreshing)

        viewModel.onScreenEntered()
        assertEquals(1, refreshCalls)
        assertTrue(viewModel.uiState.value.isRefreshing)

        gate.complete(Unit)
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `onScreenEntered refreshes only favorite station ids and skips when empty`() = runTest {
        val refreshed = mutableListOf<Set<String>>()
        val emptyViewModel = viewModel(
            favoritesRepository = FakeFavoritesRepository(),
            metroDataRepository = fakeMetroDataRepository { refreshed += it },
        )
        emptyViewModel.onScreenEntered()
        assertEquals(emptyList<Set<String>>(), refreshed)

        val populatedViewModel = viewModel(
            favoritesRepository = FakeFavoritesRepository(listOf(florencFavorite, muzeumFavorite)),
            boards = mapOf(
                "florenc" to board("florenc", Line.B, "Zličín"),
                "muzeum" to board("muzeum", Line.A, "Depo Hostivař"),
            ),
            metroDataRepository = fakeMetroDataRepository { refreshed += it },
        )
        populatedViewModel.onScreenEntered()
        assertEquals(listOf(setOf("florenc", "muzeum")), refreshed)
    }

    private fun kotlinx.coroutines.test.TestScope.collectUiState(viewModel: HomeViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
    }

    private fun viewModel(
        favoritesRepository: FavoritesRepository,
        boards: Map<String, DepartureBoard> = emptyMap(),
        metroDataRepository: MetroDataRepository = fakeMetroDataRepository {},
    ) = HomeViewModel(
        favoritesRepository = favoritesRepository,
        stationRepository = object : StationRepository {
            override fun getStations(): Flow<List<Station>> = flowOf(stations)
        },
        departureRepository = object : DepartureRepository {
            override fun getDepartureBoard(stationId: String): Flow<DepartureBoard> = flowOf(
                boards.getValue(stationId),
            )
        },
        metroDataRepository = metroDataRepository,
        clock = fixedClock,
    )

    private fun fakeMetroDataRepository(
        onRefreshStations: (Set<String>) -> Unit,
    ) = object : MetroDataRepository {
        override val status: Flow<MetroDataStatus> = flowOf(MetroDataStatus())
        override suspend fun reload() = Unit
        override suspend fun refreshStations(stationIds: Set<String>) {
            onRefreshStations(stationIds)
        }
    }

    private fun board(stationId: String, line: Line, headsign: String) = DepartureBoard(
        stationId = stationId,
        departures = listOf(
            Departure(
                tripId = "$stationId-$headsign",
                line = line,
                headsign = headsign,
                scheduled = now.plusSeconds(180),
                predicted = now.plusSeconds(180),
                delaySeconds = 0,
                isAtStop = false,
                isCanceled = false,
            ),
        ),
    )

    private class FakeFavoritesRepository(
        initialFavorites: List<FavoriteKey> = emptyList(),
    ) : FavoritesRepository {
        override val favorites = MutableStateFlow(initialFavorites)

        override suspend fun add(key: FavoriteKey) {
            if (key !in favorites.value) {
                favorites.value += key
            }
        }

        override suspend fun insertAt(key: FavoriteKey, index: Int) {
            if (key !in favorites.value) {
                favorites.value = favorites.value.toMutableList().apply {
                    add(index.coerceIn(0, size), key)
                }
            }
        }

        override suspend fun remove(key: FavoriteKey) {
            removeWithIndex(key)
        }

        override suspend fun removeWithIndex(key: FavoriteKey): Int? {
            val index = favorites.value.indexOf(key)
            if (index >= 0) {
                favorites.value = favorites.value.filterNot { it == key }
                return index
            }
            return null
        }

        override suspend fun toggle(key: FavoriteKey) {
            favorites.value = if (key in favorites.value) {
                favorites.value.filterNot { it == key }
            } else {
                favorites.value + key
            }
        }
    }
}
