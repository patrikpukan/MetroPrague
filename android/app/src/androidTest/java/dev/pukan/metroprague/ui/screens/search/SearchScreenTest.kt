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
    fun newFilterResults_scrollListBackToFirstStation() = runComposeUiTest {
        val allStations = stations(1..40)
        var results by mutableStateOf(StationResults(stationFilterKey("", null), allStations))
        setSearchContent { results }

        onNodeWithTag("StationList").performScrollToIndex(35)
        onNodeWithTag("StationItem_s1").assertDoesNotExist()

        // Results for a new filter in which the previously visible stations sit far down the list.
        results = StationResults(stationFilterKey("", Line.B), stations(30..40) + stations(1..29))
        waitForIdle()

        onNodeWithTag("StationItem_s30").assertIsDisplayed()
    }

    @Test
    fun catalogueUpdateWithSameFilter_keepsScrollPosition() = runComposeUiTest {
        val key = stationFilterKey("", null)
        var results by mutableStateOf(StationResults(key, stations(1..40)))
        setSearchContent { results }

        onNodeWithTag("StationList").performScrollToIndex(35)

        // A background reload re-emits the catalogue under the same filter.
        results = StationResults(key, stations(1..41))
        waitForIdle()

        onNodeWithTag("StationItem_s1").assertDoesNotExist()
        onNodeWithTag("StationItem_s36").assertIsDisplayed()
    }

    private fun stations(ids: IntRange) = ids.map { i ->
        Station(id = "s$i", name = "Station $i", lines = listOf(LinePosition(Line.B, i)))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.setSearchContent(results: () -> StationResults) {
        setContent {
            MetroPragueTheme {
                val current = results()
                SearchScreen(
                    searchQuery = "",
                    selectedLine = null,
                    stations = current.stations,
                    resultsFilterKey = current.filterKey,
                    sheetState = null,
                    onSearchQueryChange = {},
                    onLineFilterChange = {},
                    onStationSelected = {},
                    onSheetDismissed = {},
                    onToggleFavorite = {},
                )
            }
        }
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
