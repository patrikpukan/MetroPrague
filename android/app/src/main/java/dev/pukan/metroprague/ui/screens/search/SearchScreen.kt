package dev.pukan.metroprague.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pukan.metroprague.domain.model.Direction
import dev.pukan.metroprague.domain.model.Line
import dev.pukan.metroprague.domain.model.Station

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(
    searchQuery: String,
    selectedLine: Line?,
    stations: List<Station>,
    sheetState: DirectionSheetUiState?,
    onSearchQueryChange: (String) -> Unit,
    onLineFilterChange: (Line?) -> Unit,
    onStationSelected: (Station) -> Unit,
    onSheetDismissed: () -> Unit,
    onToggleFavorite: (Direction) -> Unit,
    onDirectionSelected: (Direction) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            // No bottom padding: the list runs to the navigation bar (see its content padding).
            .padding(start = 16.dp, top = 16.dp, end = 16.dp)
            .testTag("SearchScreen"),
    ) {
        StationSearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
        )

        LineFilterButtonGroup(
            selectedLine = selectedLine,
            onLineFilterChange = onLineFilterChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        )

        // Expressive segmented list: one rounded group whose outer corners are large and inner
        // corners small; the station whose direction sheet is open is highlighted and fully rounded.
        val openStationId = sheetState?.stationId?.takeIf { it.isNotEmpty() }
        val listState = rememberLazyListState()
        // The filtered list arrives after the query/line change, so the jump to the first result is
        // tied to the new list itself: resetting earlier would let the lazy list keep the old first
        // station anchored when the wider results arrive. Saved so returning to this screen keeps
        // the scroll position.
        var appliedFilterKey by rememberSaveable { mutableStateOf(filterKey(searchQuery, selectedLine)) }
        val currentFilterKey = filterKey(searchQuery, selectedLine)
        LaunchedEffect(stations) {
            if (currentFilterKey != appliedFilterKey) {
                appliedFilterKey = currentFilterKey
                listState.requestScrollToItem(0)
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("StationList"),
            // The gaps live inside the list, so rows scroll right up to the filter buttons and down
            // to the navigation bar instead of being cut off at a blank margin.
            contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            itemsIndexed(stations, key = { _, station -> station.id }) { index, station ->
                StationItem(
                    station = station,
                    index = index,
                    count = stations.size,
                    selected = station.id == openStationId,
                    onClick = { onStationSelected(station) },
                )
            }
        }
    }

    DirectionPickerSheet(
        sheetState = sheetState,
        onSheetDismissed = onSheetDismissed,
        onToggleFavorite = onToggleFavorite,
        onDirectionSelected = onDirectionSelected,
    )
}

private fun filterKey(searchQuery: String, selectedLine: Line?): String =
    "$searchQuery|${selectedLine?.name.orEmpty()}"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StationItem(
    station: Station,
    index: Int,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.segmentedColors(
            // A step darker than the screen so the 4 dp inner and 16 dp outer corners stay visible.
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("StationItem_${station.id}"),
        leadingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                station.lines
                    .sortedBy { it.line.ordinal }
                    .forEach { linePosition ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(linePosition.line.colorHex)),
                            )
                            Text(
                                text = linePosition.line.name,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
            }
        },
    ) {
        Text(
            text = station.name,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
fun SearchScreenRoute(
    onNavigateToStationDepartures: (stationId: String, direction: Direction) -> Unit = { _, _ -> },
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedLine by viewModel.selectedLine.collectAsStateWithLifecycle()
    val stations by viewModel.filteredStations.collectAsStateWithLifecycle()
    val sheetState by viewModel.sheetState.collectAsStateWithLifecycle()

    SearchScreen(
        searchQuery = searchQuery,
        selectedLine = selectedLine,
        stations = stations,
        sheetState = sheetState,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onLineFilterChange = viewModel::onLineFilterChange,
        onStationSelected = viewModel::onStationSelected,
        onSheetDismissed = viewModel::onSheetDismissed,
        onToggleFavorite = viewModel::onToggleFavorite,
        onDirectionSelected = { direction ->
            val currentStationId = sheetState?.stationId?.takeIf { it.isNotEmpty() }
                ?: return@SearchScreen
            viewModel.onSheetDismissed()
            onNavigateToStationDepartures(currentStationId, direction)
        },
    )
}
