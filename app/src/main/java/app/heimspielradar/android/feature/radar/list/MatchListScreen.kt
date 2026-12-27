package app.heimspielradar.android.feature.radar.list

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SportsBasketball
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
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
import app.heimspielradar.android.feature.radar.filter.FilterBottomSheet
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

    Column(modifier = modifier.fillMaxSize()) {
        // Search bar
        RadarSearchBar(
            locationLabel = uiState.location.label,
            radiusKm = uiState.radiusKm,
            activeFilterCount = uiState.activeFilterCount,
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
            onOpenFilters = { showFilterSheet = true },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )

        // Active filter chips row + Filter button
        ActiveFilterChipsRow(
            uiState = uiState,
            onOpenFilters = { showFilterSheet = true },
            onClearTeamQuery = { onSelectTeamQuery("") },
            onSetOnlyFollowedTeams = onSetOnlyFollowedTeams,
            onToggleGender = onToggleGender,
            onToggleAgeClass = onToggleAgeClass,
            onToggleSkillLevel = onToggleSkillLevel,
        )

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

        // Pull-to-refresh list / empty state
        PullToRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (uiState.filteredMatches.isEmpty() && !uiState.isLoading) {
                EmptyMatchesState(
                    onResetFilters = onResetFilters,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "match_count_header") {
                        val count = uiState.filteredMatches.size
                        val countText = if (count == 1) "1 Spiel gefunden" else "$count Spiele gefunden"
                        val subtitle = if (uiState.teamQuery.isNotBlank()) {
                            "Team: ${uiState.teamQuery}"
                        } else {
                            "${uiState.location.label} · ${uiState.radiusKm.toInt()} km"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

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
    onOpenFilters: () -> Unit,
    onClearTeamQuery: () -> Unit,
    onSetOnlyFollowedTeams: (Boolean) -> Unit,
    onToggleGender: (String) -> Unit,
    onToggleAgeClass: (String) -> Unit,
    onToggleSkillLevel: (String) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "chip_open_filter") {
            AssistChip(
                onClick = onOpenFilters,
                label = {
                    val count = uiState.activeFilterCount
                    Text(if (count > 0) "Filter ($count)" else "Filter")
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }

        item(key = "chip_date_preset") {
            FilterChip(
                selected = true,
                onClick = onOpenFilters,
                label = { Text(datePresetLabel(uiState.datePreset)) },
            )
        }

        if (uiState.teamQuery.isNotBlank()) {
            item(key = "chip_team_query") {
                InputChip(
                    selected = true,
                    onClick = onClearTeamQuery,
                    label = { Text("Team: ${uiState.teamQuery}") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Close,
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
                            imageVector = Icons.Default.Close,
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
                        imageVector = Icons.Default.Close,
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
                        imageVector = Icons.Default.Close,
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
                        imageVector = Icons.Default.Close,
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
        shape = RoundedCornerShape(10.dp),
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
                imageVector = if (isError) Icons.Default.ErrorOutline else Icons.Default.CloudOff,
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
private fun EmptyMatchesState(
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.SportsBasketball,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Keine Spiele im aktuellen Filter",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Erweitere den Umkreis, wähle einen anderen Zeitraum oder setze die Filter zurück.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onResetFilters) {
            Text(text = "Filter zurücksetzen")
        }
    }
}

private fun datePresetLabel(preset: DatePreset): String = when (preset) {
    DatePreset.TODAY -> "Heute"
    DatePreset.TOMORROW -> "Morgen"
    DatePreset.WEEKEND -> "Wochenende"
    DatePreset.NEXT_WEEKEND -> "Nächstes WE"
    DatePreset.ALL -> "Alle Termine"
    DatePreset.CUSTOM -> "Benutzerdefiniert"
}
