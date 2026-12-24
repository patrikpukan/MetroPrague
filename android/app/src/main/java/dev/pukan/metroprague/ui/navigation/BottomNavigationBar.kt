package dev.pukan.metroprague.ui.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState

@Composable
fun BottomNavigationBar(navController: NavController) {
    ShortNavigationBar {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        navigationItems.forEach { item ->
            val isSelected = currentDestination?.hierarchy?.any { 
                it.hasRoute(item.route::class)
            } == true
            
            val title = stringResource(item.title)
            ShortNavigationBarItem(
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(title) },
                selected = isSelected,
                onClick = { navController.navigateToTopLevel(item.route) }
            )
        }
    }
}

/**
 * Switches to a bottom-bar tab. Every navigation to a tab must use these options: a tab reached
 * with a plain `navigate` (no `popUpTo` start + `saveState`) leaves Navigation's saved-state map
 * without an entry for the start destination, so the next Home tap saves the current tab's stack
 * under Home and `restoreState` immediately restores it, leaving the user where they were.
 */
fun <T : Any> NavController.navigateToTopLevel(route: T) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
