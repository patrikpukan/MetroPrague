package dev.pukan.metroprague.ui.screens.search

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.runComposeUiTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.pukan.metroprague.domain.model.Direction
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.domain.model.LinePosition
import dev.pukan.metroprague.domain.model.Station
import dev.pukan.metroprague.ui.model.DepartureDisplay
import dev.pukan.metroprague.ui.theme.MetroPragueTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SearchScreenTest {

    private val station = Station(
        id = "muzeum",
        name = "Muzeum",
        lines = listOf(LinePosition(Line.A, 9), LinePosition(Line.C, 9)),
    )

    @Test
    fun sheetState_showsSheetAndOneNodePerDirection() = runComposeUiTest {
        val directions = listOf(
            directionRow(Line.A, "nemocnice-motol", "Nemocnice Motol"),
            directionRow(Line.C, "haje", "Háje"),
        )
        setContent {
            MetroPragueTheme {
                SearchScreen(
                    searchQuery = "",
                    selectedLine = null,
                    stations = listOf(station),
                    sheetState = DirectionSheetUiState("Muzeum", directions),
                    onSearchQueryChange = {},
                    onLineFilterChange = {},
                    onStationSelected = {},
                    onSheetDismissed = {},
                    onToggleFavorite = {},
                )
            }
        }

        onNodeWithTag("DirectionPickerSheet").assertIsDisplayed()
        onAllNodesWithTag("DirectionRow_A_nemocnice-motol").assertCountEquals(1)
        onAllNodesWithTag("DirectionRow_C_haje").assertCountEquals(1)
    }

    @Test
    fun stationItemClick_invokesStationSelected() = runComposeUiTest {
        var selectedStation: Station? = null
        setContent {
            MetroPragueTheme {
                SearchScreen(
                    searchQuery = "",
                    selectedLine = null,
                    stations = listOf(station),
                    sheetState = null,
                    onSearchQueryChange = {},
                    onLineFilterChange = {},
                    onStationSelected = { selectedStation = it },
                    onSheetDismissed = {},
                    onToggleFavorite = {},
                )
            }
        }

        onNodeWithTag("StationItem_muzeum").performClick()

        assertEquals(station, selectedStation)
    }

    @Test
    fun directionRowClick_invokesDirectionSelected() = runComposeUiTest {
        val expectedDirection = Direction(Line.A, "nemocnice-motol", "Nemocnice Motol")
        var selectedDirection: Direction? = null
        setContent {
            MetroPragueTheme {
                SearchScreen(
                    searchQuery = "",
                    selectedLine = null,
                    stations = listOf(station),
                    sheetState = DirectionSheetUiState(
                        stationName = "Muzeum",
                        directions = listOf(
                            directionRow(Line.A, "nemocnice-motol", "Nemocnice Motol"),
                        ),
                        stationId = "muzeum",
                    ),
                    onSearchQueryChange = {},
                    onLineFilterChange = {},
                    onStationSelected = {},
                    onSheetDismissed = {},
                    onToggleFavorite = {},
                    onDirectionSelected = { selectedDirection = it },
                )
            }
        }

        onNodeWithTag("DirectionRow_A_nemocnice-motol").performClick()

        assertEquals(expectedDirection, selectedDirection)
    }

    @Test
    fun changingLineFilter_scrollsListBackToFirstStation() = runComposeUiTest {
        val allStations = (1..40).map { i ->
            Station(id = "s$i", name = "Station $i", lines = listOf(LinePosition(Line.B, i)))
        }
        var selectedLine by mutableStateOf<Line?>(Line.B)
        var stations by mutableStateOf(allStations.drop(30))
        setContent {
            MetroPragueTheme {
                SearchScreen(
                    searchQuery = "",
                    selectedLine = selectedLine,
                    stations = stations,
                    sheetState = null,
                    onSearchQueryChange = {},
                    onLineFilterChange = {},
                    onStationSelected = {},
                    onSheetDismissed = {},
                    onToggleFavorite = {},
                )
            }
        }

        // Narrow results: their first station (s31) is the list's scroll anchor.
        onNodeWithTag("StationItem_s31").assertIsDisplayed()

        // The filter clears first and the wider results arrive afterwards, as from the ViewModel;
        // s31 now sits far down the list and must not stay anchored on screen.
        selectedLine = null
        waitForIdle()
        stations = allStations
        waitForIdle()

        onNodeWithTag("StationItem_s1").assertIsDisplayed()
        onNodeWithTag("StationItem_s31").assertDoesNotExist()
    }

    private fun directionRow(
        line: Line,
        terminusStationId: String,
        terminusName: String,
    ) = DirectionRowUiState(
        direction = Direction(line, terminusStationId, terminusName),
        lineLetter = line.name,
        lineColorHex = line.colorHex,
        nextDeparture = DepartureDisplay.NoService,
        isFavorite = false,
    )
}
