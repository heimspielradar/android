package app.heimspielradar.android.feature.radar.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.heimspielradar.android.core.domain.model.DatePreset
import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.feature.radar.RadarUiState
import app.heimspielradar.android.feature.radar.filter.DatePresetChipsRow
import app.heimspielradar.android.feature.radar.filter.FilterBottomSheet
import app.heimspielradar.android.feature.radar.filter.FloatingFilterPill
import app.heimspielradar.android.feature.radar.filter.RadarSearchBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchListScreen(
    uiState: RadarUiState,
    onMatchClick: (Int) -> Unit,
    onShowOnMap: (Match) -> Unit,
    onLocateMe: () -> Unit,
    onSelectLocation: (GeoPoint) -> Unit,
    onSearchPlaces: (String) -> Unit,
    onSearchTeams: (String) -> Unit,
    onSelectTeamQuery: (String) -> Unit,
    onClearSuggestions: () -> Unit,
    onSetRadius: (Double) -> Unit,
    onSetDatePreset: (DatePreset) -> Unit,
    onSetOnlyUpcoming: (Boolean) -> Unit,
    onSetOnlyFollowedTeams: (Boolean) -> Unit,
    onToggleGender: (String) -> Unit,
    onToggleAgeClass: (String) -> Unit,
    onToggleSkillLevel: (String) -> Unit,
    onToggleLeague: (Int) -> Unit,
    onResetFilters: () -> Unit,
    onRefresh: () -> Unit,
    onDismissError: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val hasActiveDimensionFilters = uiState.teamQuery.isNotBlank() ||
        uiState.onlyFollowedTeams ||
        uiState.selectedGenders.isNotEmpty() ||
        uiState.selectedAgeClasses.isNotEmpty() ||
        uiState.selectedSkillLevels.isNotEmpty() ||
        uiState.selectedLeagueIds.isNotEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Floating-style Search bar
            RadarSearchBar(
                locationLabel = uiState.location.label,
                radiusKm = uiState.radiusKm,
                placeSuggestions = uiState.placeSuggestions,
                teamSuggestions = uiState.teamSuggestions,
                isLocating = uiState.isLocating,
                isSearching = uiState.isSearchingPlaces || uiState.isSearchingTeams,
                onSearchPlaces = onSearchPlaces,
                onSearchTeams = onSearchTeams,
                onSelectLocation = onSelectLocation,
                onSelectTeamQuery = onSelectTeamQuery,
                onClearSuggestions = onClearSuggestions,
                onLocateMe = onLocateMe,
                matchCount = uiState.filteredMatches.size,
                isLoading = uiState.isLoading,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            )

            // Quick date preset chips directly below the search bar
            DatePresetChipsRow(
                selectedPreset = uiState.datePreset,
                onSelectPreset = onSetDatePreset,
            )

            // Active team/dimension filter chips (only when active)
            if (hasActiveDimensionFilters) {
                ActiveFilterChipsRow(
                    uiState = uiState,
                    onClearTeamQuery = { onSelectTeamQuery("") },
                    onSetOnlyFollowedTeams = onSetOnlyFollowedTeams,
                    onToggleGender = onToggleGender,
                    onToggleAgeClass = onToggleAgeClass,
                    onToggleSkillLevel = onToggleSkillLevel,
                    onToggleLeague = onToggleLeague,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Offline / Error banner
            val errorMessage = uiState.errorMessage
            if (errorMessage != null) {
                StatusBanner(
                    isError = true,
                    text = errorMessage,
                    actionLabel = "Erneut",
                    onAction = {
                        onDismissError()
                        onRefresh()
                    },
                )
            } else if (uiState.isFromCache && uiState.allPoolMatches.isNotEmpty()) {
                StatusBanner(
                    isError = false,
                    text = "Offline-Modus · Daten aus lokalem Cache",
                    actionLabel = null,
                    onAction = null,
                )
            }

            // Pull-to-refresh list / smart empty state
            PullToRefreshBox(
                isRefreshing = uiState.isLoading,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (uiState.filteredMatches.isEmpty() && !uiState.isLoading) {
                    SmartEmptyMatchesState(
                        datePreset = uiState.datePreset,
                        hasOtherFilters = hasActiveDimensionFilters || !uiState.onlyUpcoming || uiState.activeFilterCount > 0,
                        onSetDatePreset = onSetDatePreset,
                        onResetFilters = onResetFilters,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 24.dp, end = 24.dp, bottom = 84.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 84.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = uiState.filteredMatches,
                            key = { it.id },
                        ) { match ->
                            MatchCard(
                                match = match,
                                isHomeFollowed = match.homeTeam.id in uiState.followedTeamIds,
                                isGuestFollowed = match.guestTeam.id in uiState.followedTeamIds,
                                onClick = { onMatchClick(match.id) },
                                onShowOnMap = { onShowOnMap(match) },
                            )
                        }
                    }
                }
            }
        }

        // Bottom-center floating filter pill (spatial coherence with FilterBottomSheet)
        FloatingFilterPill(
            activeFilterCount = uiState.activeFilterCount,
            matchCount = uiState.filteredMatches.size,
            onClick = { showFilterSheet = true },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
        )
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            uiState = uiState,
            onSetRadius = onSetRadius,
            onSetDatePreset = onSetDatePreset,
            onSetOnlyUpcoming = onSetOnlyUpcoming,
            onSetOnlyFollowedTeams = onSetOnlyFollowedTeams,
            onToggleGender = onToggleGender,
            onToggleAgeClass = onToggleAgeClass,
            onToggleSkillLevel = onToggleSkillLevel,
            onToggleLeague = onToggleLeague,
            onResetFilters = onResetFilters,
            onDismiss = { showFilterSheet = false },
        )
    }
}

@Composable
private fun ActiveFilterChipsRow(
    uiState: RadarUiState,
    onClearTeamQuery: () -> Unit,
    onSetOnlyFollowedTeams: (Boolean) -> Unit,
    onToggleGender: (String) -> Unit,
    onToggleAgeClass: (String) -> Unit,
    onToggleSkillLevel: (String) -> Unit,
    onToggleLeague: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val leagueNamesById = uiState.availableLeagues.associate { it.id to it.name }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (uiState.teamQuery.isNotBlank()) {
            item(key = "chip_team_query") {
                InputChip(
                    selected = true,
                    onClick = onClearTeamQuery,
                    label = { Text("Team: ${uiState.teamQuery}") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Teamsuche entfernen",
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }

        if (uiState.onlyFollowedTeams) {
            item(key = "chip_only_followed") {
                InputChip(
                    selected = true,
                    onClick = { onSetOnlyFollowedTeams(false) },
                    label = { Text("Gefolgte Teams") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Filter entfernen",
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }

        items(
            items = uiState.selectedGenders.toList(),
            key = { "gender_$it" },
        ) { gender ->
            InputChip(
                selected = true,
                onClick = { onToggleGender(gender) },
                label = { Text(gender) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Filter entfernen",
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }

        items(
            items = uiState.selectedAgeClasses.toList(),
            key = { "age_$it" },
        ) { ageClass ->
            InputChip(
                selected = true,
                onClick = { onToggleAgeClass(ageClass) },
                label = { Text(ageClass) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Filter entfernen",
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }

        items(
            items = uiState.selectedSkillLevels.toList(),
            key = { "skill_$it" },
        ) { skillLevel ->
            InputChip(
                selected = true,
                onClick = { onToggleSkillLevel(skillLevel) },
                label = { Text(skillLevel) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Filter entfernen",
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }

        items(
            items = uiState.selectedLeagueIds.toList(),
            key = { "league_$it" },
        ) { leagueId ->
            InputChip(
                selected = true,
                onClick = { onToggleLeague(leagueId) },
                label = { Text(leagueNamesById[leagueId] ?: "Liga #$leagueId") },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Filter entfernen",
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun StatusBanner(
    isError: Boolean,
    text: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@Composable
private fun SmartEmptyMatchesState(
    datePreset: DatePreset,
    hasOtherFilters: Boolean,
    onSetDatePreset: (DatePreset) -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showDateShortcuts = datePreset == DatePreset.WEEKEND ||
        datePreset == DatePreset.TODAY ||
        datePreset == DatePreset.TOMORROW

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        ElevatedCard(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SportsBasketball,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Keine Spiele gefunden",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (showDateShortcuts) {
                        "Für diesen Zeitraum sind im aktuellen Umkreis keine Spiele angesetzt."
                    } else {
                        "Erweitere den Umkreis oder setze aktive Filter zurück."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (showDateShortcuts) {
                    FilledTonalButton(
                        onClick = { onSetDatePreset(DatePreset.NEXT_WEEKEND) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = "Nächstes WE anzeigen")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { onSetDatePreset(DatePreset.ALL) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = "Alle 28 Tage anzeigen")
                    }
                }

                if (hasOtherFilters) {
                    if (showDateShortcuts) {
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(onClick = onResetFilters) {
                            Text(text = "Filter zurücksetzen")
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onResetFilters,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(text = "Filter zurücksetzen")
                        }
                    }
                }
            }
        }
    }
}
