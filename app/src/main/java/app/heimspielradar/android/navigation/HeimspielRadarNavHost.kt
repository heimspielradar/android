package app.heimspielradar.android.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import app.heimspielradar.android.feature.favorites.FavoritesScreen
import app.heimspielradar.android.feature.matchdetail.MatchDetailScreen
import app.heimspielradar.android.feature.onboarding.OnboardingScreen
import app.heimspielradar.android.feature.radar.RadarViewModel
import app.heimspielradar.android.feature.radar.filter.FilterBottomSheet
import app.heimspielradar.android.feature.radar.list.MatchListScreen
import app.heimspielradar.android.feature.radar.map.RadarMapScreen
import app.heimspielradar.android.feature.settings.SettingsScreen
import kotlinx.serialization.Serializable

sealed interface Route {
    @Serializable
    data object MapTab : Route

    @Serializable
    data object ListTab : Route

    @Serializable
    data object FavoritesTab : Route

    @Serializable
    data object SettingsTab : Route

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
    TopLevelDestination(Route.SettingsTab, R.string.tab_settings, Icons.Default.Settings),
)

@Composable
fun HeimspielRadarShell(
    radarViewModel: RadarViewModel = hiltViewModel(),
) {
    val uiState by radarViewModel.uiState.collectAsStateWithLifecycle()

    when (uiState.onboardingCompleted) {
        null -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }
        false -> {
            OnboardingScreen(
                onUseGps = { radarViewModel.completeOnboarding(useGps = true) },
                onManualLocation = { radarViewModel.completeOnboarding(useGps = false) },
                isLocating = uiState.isLocating,
            )
            return
        }
        true -> Unit
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var showMapFilterSheet by rememberSaveable { mutableStateOf(false) }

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
                RadarMapScreen(
                    uiState = uiState,
                    onSearchArea = radarViewModel::searchArea,
                    onMyLocationClick = radarViewModel::locateMe,
                    onSelectLocation = radarViewModel::selectLocation,
                    onSearchPlaces = radarViewModel::searchPlaces,
                    onSearchTeams = radarViewModel::searchTeams,
                    onSelectTeamQuery = radarViewModel::setTeamQuery,
                    onClearSuggestions = radarViewModel::clearSearchSuggestions,
                    onSetDatePreset = radarViewModel::setDatePreset,
                    onOpenFilters = { showMapFilterSheet = true },
                    onMatchClick = { matchId ->
                        navController.navigate(Route.MatchDetail(matchId))
                    },
                    onToggleFollowTeam = radarViewModel::toggleFollowTeam,
                    onClearFocusedVenue = { radarViewModel.focusVenue(null) },
                )

                if (showMapFilterSheet) {
                    FilterBottomSheet(
                        uiState = uiState,
                        onSetRadius = radarViewModel::setRadius,
                        onSetDatePreset = radarViewModel::setDatePreset,
                        onSetOnlyUpcoming = radarViewModel::setOnlyUpcoming,
                        onSetOnlyFollowedTeams = radarViewModel::setOnlyFollowedTeams,
                        onToggleGender = radarViewModel::toggleGender,
                        onToggleAgeClass = radarViewModel::toggleAgeClass,
                        onToggleSkillLevel = radarViewModel::toggleSkillLevel,
                        onToggleLeague = radarViewModel::toggleLeague,
                        onResetFilters = radarViewModel::resetFilters,
                        onDismiss = { showMapFilterSheet = false },
                    )
                }
            }

            composable<Route.ListTab> {
                MatchListScreen(
                    uiState = uiState,
                    onMatchClick = { matchId ->
                        navController.navigate(Route.MatchDetail(matchId))
                    },
                    onShowOnMap = { match ->
                        match.venue?.id?.let { venueId ->
                            radarViewModel.focusVenue(venueId)
                            navController.navigate(Route.MapTab) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    onLocateMe = radarViewModel::locateMe,
                    onSelectLocation = radarViewModel::selectLocation,
                    onSearchPlaces = radarViewModel::searchPlaces,
                    onSearchTeams = radarViewModel::searchTeams,
                    onSelectTeamQuery = radarViewModel::setTeamQuery,
                    onClearSuggestions = radarViewModel::clearSearchSuggestions,
                    onSetRadius = radarViewModel::setRadius,
                    onSetDatePreset = radarViewModel::setDatePreset,
                    onSetOnlyUpcoming = radarViewModel::setOnlyUpcoming,
                    onSetOnlyFollowedTeams = radarViewModel::setOnlyFollowedTeams,
                    onToggleGender = radarViewModel::toggleGender,
                    onToggleAgeClass = radarViewModel::toggleAgeClass,
                    onToggleSkillLevel = radarViewModel::toggleSkillLevel,
                    onToggleLeague = radarViewModel::toggleLeague,
                    onResetFilters = radarViewModel::resetFilters,
                    onRefresh = radarViewModel::refresh,
                    onDismissError = radarViewModel::dismissError,
                )
            }

            composable<Route.FavoritesTab> {
                FavoritesScreen(
                    onMatchClick = { matchId ->
                        navController.navigate(Route.MatchDetail(matchId))
                    },
                    onShowFollowedInList = {
                        radarViewModel.setOnlyFollowedTeams(true)
                        navController.navigate(Route.ListTab) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }

            composable<Route.SettingsTab> {
                SettingsScreen()
            }

            composable<Route.MatchDetail>(
                deepLinks = listOf(
                    navDeepLink<Route.MatchDetail>(
                        basePath = "${BuildConfig.WEB_BASE_URL}/matches",
                    ),
                ),
            ) { backStackEntry ->
                val detail = backStackEntry.toRoute<Route.MatchDetail>()
                MatchDetailScreen(
                    matchId = detail.matchId,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
