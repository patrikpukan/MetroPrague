package dev.pukan.metroprague.ui.screens.departures

import androidx.lifecycle.SavedStateHandle
import dev.pukan.metroprague.domain.model.Departure
import dev.pukan.metroprague.domain.model.DepartureBoard
import dev.pukan.metroprague.domain.model.FavoriteKey
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.domain.model.LinePosition
import dev.pukan.metroprague.domain.model.Station
import dev.pukan.metroprague.domain.repository.DepartureRepository
import dev.pukan.metroprague.domain.repository.FavoritesRepository
import dev.pukan.metroprague.domain.repository.StationRepository
import dev.pukan.metroprague.ui.model.DepartureDisplay
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StationDeparturesViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val now = Instant.parse("2026-08-05T10:00:00Z")
    private val fixedClock = Clock.fixed(now, ZoneId.of("Europe/Prague"))

    private val stations = listOf(
        Station("nemocnice-motol", "Nemocnice Motol", listOf(LinePosition(Line.A, 0))),
        Station("muzeum", "Muzeum", listOf(LinePosition(Line.A, 9), LinePosition(Line.C, 9))),
        Station("depo-hostivar", "Depo Hostivař", listOf(LinePosition(Line.A, 16))),
        Station("letnany", "Letňany", listOf(LinePosition(Line.C, 0))),
        Station("haje", "Háje", listOf(LinePosition(Line.C, 19))),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `exposes at most five upcoming departures for chosen station and direction`() = runTest {
        val departures = (1..7).map { index ->
            Departure(
                tripId = "trip-a-$index",
                line = Line.A,
                headsign = "Depo Hostivař",
                scheduled = now.plusSeconds(index * 120L),
                predicted = now.plusSeconds(index * 120L),
                delaySeconds = 0,
                isAtStop = false,
                isCanceled = false,
                directionTerminusStationId = "depo-hostivar",
            )
        } + Departure(
            tripId = "trip-c-1",
            line = Line.C,
            headsign = "Háje",
            scheduled = now.plusSeconds(60L),
            predicted = now.plusSeconds(60L),
            delaySeconds = 0,
            isAtStop = false,
            isCanceled = false,
            directionTerminusStationId = "haje",
        )

        val viewModel = viewModel(
            stationId = "muzeum",
            line = Line.A.name,
            terminusStationId = "depo-hostivar",
            board = DepartureBoard(stationId = "muzeum", departures = departures),
        )
        collectUiState(viewModel)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Muzeum", state.stationName)
        assertEquals("A", state.lineLetter)
        assertEquals("Depo Hostivař", state.terminusName)
        assertNull(state.emptyState)
        assertEquals(5, state.departures.size)
        assertEquals(
            listOf("trip-a-1", "trip-a-2", "trip-a-3", "trip-a-4", "trip-a-5"),
            state.departures.map { it.tripId },
        )
        assertEquals(
            listOf(
                DepartureDisplay.Countdown(2, 0),
                DepartureDisplay.Countdown(4, 0),
                DepartureDisplay.Countdown(6, 0),
                DepartureDisplay.Countdown(8, 0),
                DepartureDisplay.Countdown(10, 0),
            ),
            state.departures.map { it.departure },
        )
    }

    @Test
    fun `empty board for direction exposes no service empty state`() = runTest {
        val viewModel = viewModel(
            stationId = "muzeum",
            line = Line.A.name,
            terminusStationId = "depo-hostivar",
            board = DepartureBoard(stationId = "muzeum", departures = emptyList()),
        )
        collectUiState(viewModel)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Muzeum", state.stationName)
        assertEquals(emptyList<StationDepartureItemUiState>(), state.departures)
        assertEquals(DepartureDisplay.NoService, state.emptyState)
    }

    @Test
    fun `stale board exposes stale empty state`() = runTest {
        val viewModel = viewModel(
            stationId = "muzeum",
            line = Line.A.name,
            terminusStationId = "depo-hostivar",
            board = DepartureBoard(
                stationId = "muzeum",
                departures = emptyList(),
                isStale = true,
            ),
        )
        collectUiState(viewModel)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(emptyList<StationDepartureItemUiState>(), state.departures)
        assertEquals(DepartureDisplay.Stale, state.emptyState)
    }

    @Test
    fun `unknown station exposes no service empty state`() = runTest {
        val viewModel = viewModel(
            stationId = "unknown",
            line = Line.A.name,
            terminusStationId = "depo-hostivar",
            board = DepartureBoard(stationId = "unknown", departures = emptyList()),
        )
        collectUiState(viewModel)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.canToggleFavorite)
        assertEquals(emptyList<StationDepartureItemUiState>(), state.departures)
        assertEquals(DepartureDisplay.NoService, state.emptyState)
    }

    @Test
    fun `onToggleFavorite toggles favorite state for current station and direction`() = runTest {
        val favorites = FakeFavoritesRepository()
        val viewModel = viewModel(
            stationId = "muzeum",
            line = Line.A.name,
            terminusStationId = "depo-hostivar",
            board = DepartureBoard(stationId = "muzeum", departures = emptyList()),
            favoritesRepository = favorites,
        )
        collectUiState(viewModel)

        assertTrue(viewModel.uiState.value.canToggleFavorite)
        assertFalse(viewModel.uiState.value.isFavorite)

        viewModel.onToggleFavorite()
        assertTrue(viewModel.uiState.value.isFavorite)
        assertEquals(
            listOf(FavoriteKey("muzeum", Line.A, "depo-hostivar")),
            favorites.favorites.value,
        )

        viewModel.onToggleFavorite()
        assertFalse(viewModel.uiState.value.isFavorite)
        assertEquals(emptyList<FavoriteKey>(), favorites.favorites.value)
    }

    private fun kotlinx.coroutines.test.TestScope.collectUiState(
        viewModel: StationDeparturesViewModel,
    ) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
    }

    private fun viewModel(
        stationId: String,
        line: String,
        terminusStationId: String,
        board: DepartureBoard,
        favoritesRepository: FavoritesRepository = FakeFavoritesRepository(),
    ) = StationDeparturesViewModel(
        savedStateHandle = SavedStateHandle(
            mapOf(
                "stationId" to stationId,
                "line" to line,
                "terminusStationId" to terminusStationId,
            ),
        ),
        stationRepository = object : StationRepository {
            override fun getStations(): Flow<List<Station>> = flowOf(stations)
        },
        departureRepository = object : DepartureRepository {
            override fun getDepartureBoard(stationId: String): Flow<DepartureBoard> = flowOf(board)
        },
        favoritesRepository = favoritesRepository,
        clock = fixedClock,
    )

    private class FakeFavoritesRepository(
        initialFavorites: List<FavoriteKey> = emptyList(),
    ) : FavoritesRepository {
        override val favorites = MutableStateFlow(initialFavorites)

        override suspend fun add(key: FavoriteKey) {
            if (key !in favorites.value) favorites.value += key
        }

        override suspend fun remove(key: FavoriteKey) {
            favorites.value = favorites.value.filterNot { it == key }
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
