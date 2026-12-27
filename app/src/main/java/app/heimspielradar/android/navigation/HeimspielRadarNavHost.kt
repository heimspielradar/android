package app.heimspielradar.android.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import app.heimspielradar.android.BuildConfig
import app.heimspielradar.android.R
import kotlinx.serialization.Serializable

sealed interface Route {
    @Serializable
    data object MapTab : Route

    @Serializable
    data object ListTab : Route

    @Serializable
    data object FavoritesTab : Route

    @Serializable
    data class MatchDetail(val matchId: Int) : Route
}

private data class TopLevelDestination(
    val route: Route,
    val labelRes: Int,
    val icon: ImageVector,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(Route.MapTab, R.string.tab_map, Icons.Default.Map),
    TopLevelDestination(Route.ListTab, R.string.tab_list, Icons.AutoMirrored.Filled.FormatListBulleted),
    TopLevelDestination(Route.FavoritesTab, R.string.tab_favorites, Icons.Default.Star),
)

@Composable
fun HeimspielRadarShell() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val showBottomBar = topLevelDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.hasRoute(dest.route::class) } == true
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevelDestinations.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.hasRoute(destination.route::class)
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = stringResource(destination.labelRes),
                                )
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Route.MapTab,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<Route.MapTab> {
                PlaceholderScreen(title = "Karte", subtitle = "MapLibre + OpenFreeMap (M4)")
            }
            composable<Route.ListTab> {
                PlaceholderScreen(title = "Spiele in der Nähe", subtitle = "50 km / 28-Tage Masterpool (M3)")
            }
            composable<Route.FavoritesTab> {
                PlaceholderScreen(title = "Favoriten & Einstellungen", subtitle = "Gefolgte Teams & Cache (M5)")
            }
            composable<Route.MatchDetail>(
                deepLinks = listOf(
                    navDeepLink<Route.MatchDetail>(
                        basePath = "${BuildConfig.WEB_BASE_URL}/matches",
                    ),
                ),
            ) { backStackEntry ->
                val detail = backStackEntry.toRoute<Route.MatchDetail>()
                PlaceholderScreen(
                    title = "Spiel #${detail.matchId}",
                    subtitle = "Match-Detailansicht & Teilen (M5)",
                )
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
    }
}
