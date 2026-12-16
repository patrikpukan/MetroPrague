package dev.pukan.metroprague.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.pukan.metroprague.ui.navigation.BottomNavigationBar
import dev.pukan.metroprague.ui.navigation.HomeRoute
import dev.pukan.metroprague.ui.navigation.SearchRoute
import dev.pukan.metroprague.ui.navigation.SettingsRoute
import dev.pukan.metroprague.ui.navigation.StationDeparturesRoute
import dev.pukan.metroprague.ui.navigation.navigateToTopLevel
import dev.pukan.metroprague.ui.screens.departures.StationDeparturesScreenRoute
import dev.pukan.metroprague.ui.screens.home.HomeScreenRoute
import dev.pukan.metroprague.ui.screens.search.SearchScreenRoute
import dev.pukan.metroprague.ui.screens.settings.SettingsScreenRoute

@Composable
fun MainScreen() {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = { BottomNavigationBar(navController) },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val bottomAndHorizontalPadding = PaddingValues(
            start = innerPadding.calculateStartPadding(layoutDirection),
            end = innerPadding.calculateEndPadding(layoutDirection),
            bottom = innerPadding.calculateBottomPadding(),
        )
        val topPadding = innerPadding.calculateTopPadding()

        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier
                .padding(bottomAndHorizontalPadding)
                .consumeWindowInsets(bottomAndHorizontalPadding),
        ) {
            composable<HomeRoute> {
                HomeScreenRoute(
                    onNavigateToSearch = {
                        // "Find a station" starts a fresh search rather than reopening departures
                        // left on the Search tab's saved stack.
                        navController.clearBackStack<SearchRoute>()
                        navController.navigateToTopLevel(SearchRoute)
                    },
                )
            }
            composable<SearchRoute> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topPadding)
                        .consumeWindowInsets(PaddingValues(top = topPadding)),
                ) {
                    SearchScreenRoute(
                        onNavigateToStationDepartures = { stationId, direction ->
                            navController.navigate(
                                StationDeparturesRoute(
                                    stationId = stationId,
                                    line = direction.line,
                                    terminusStationId = direction.terminusStationId,
                                ),
                            )
                        },
                    )
                }
            }
            composable<StationDeparturesRoute> {
                StationDeparturesScreenRoute(
                    onNavigateBack = { navController.navigateUp() },
                )
            }
            composable<SettingsRoute> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topPadding)
                        .consumeWindowInsets(PaddingValues(top = topPadding)),
                ) {
                    SettingsScreenRoute()
                }
            }
        }
    }
}
