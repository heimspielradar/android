package app.heimspielradar.android.feature.radar.filter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.TeamSuggestion

@Composable
fun RadarSearchBar(
    locationLabel: String,
    radiusKm: Double,
    activeFilterCount: Int,
    placeSuggestions: List<GeoPoint>,
    teamSuggestions: List<TeamSuggestion>,
    isLocating: Boolean,
    isSearching: Boolean,
    onSearchPlaces: (String) -> Unit,
    onSearchTeams: (String) -> Unit,
    onSelectLocation: (GeoPoint) -> Unit,
    onSelectTeamQuery: (String) -> Unit,
    onClearSuggestions: () -> Unit,
    onLocateMe: () -> Unit,
    onOpenFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var queryText by rememberSaveable { mutableStateOf("") }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!isExpanded) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                tonalElevation = 3.dp,
                shadowElevation = 2.dp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = true }
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Suchen",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = locationLabel.ifBlank { "Ort oder Team suchen" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Umkreis ${radiusKm.toInt()} km · Ort oder Team suchen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = onLocateMe,
                        enabled = !isLocating,
                    ) {
                        if (isLocating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "Mein Standort",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    IconButton(onClick = onOpenFilters) {
                        BadgedBox(
                            badge = {
                                if (activeFilterCount > 0) {
                                    Badge {
                                        Text(text = activeFilterCount.toString())
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Filter öffnen",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = queryText,
                onValueChange = { next ->
                    queryText = next
                    onSearchPlaces(next)
                    onSearchTeams(next)
                },
                placeholder = { Text("Stadt, PLZ oder Team suchen…") },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (queryText.isNotEmpty()) {
                                    queryText = ""
                                    onClearSuggestions()
                                } else {
                                    isExpanded = false
                                    onClearSuggestions()
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Suche schließen",
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        val trimmed = queryText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSelectTeamQuery(trimmed)
                        }
                        queryText = ""
                        isExpanded = false
                        onClearSuggestions()
                    },
                ),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            val hasSuggestions = placeSuggestions.isNotEmpty() || teamSuggestions.isNotEmpty()
            if (hasSuggestions) {
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .heightIn(max = 320.dp),
                ) {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        if (placeSuggestions.isNotEmpty()) {
                            item(key = "header_places") {
                                SuggestionSectionHeader(title = "Orte")
                            }
                            items(
                                items = placeSuggestions,
                                key = { "place_${it.label}_${it.latitude}_${it.longitude}" },
                            ) { place ->
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            text = place.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingContent = {
                                        Icon(
                                            imageVector = Icons.Default.Place,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    modifier = Modifier.clickable {
                                        onSelectLocation(place)
                                        queryText = ""
                                        isExpanded = false
                                        onClearSuggestions()
                                    },
                                )
                            }
                        }

                        if (placeSuggestions.isNotEmpty() && teamSuggestions.isNotEmpty()) {
                            item(key = "divider_places_teams") {
                                HorizontalDivider()
                            }
                        }

                        if (teamSuggestions.isNotEmpty()) {
                            item(key = "header_teams") {
                                SuggestionSectionHeader(title = "Teams")
                            }
                            items(
                                items = teamSuggestions,
                                key = { "team_${it.id}" },
                            ) { team ->
                                val subtitle = listOfNotNull(
                                    team.akName?.takeIf { it.isNotBlank() },
                                    team.geschlecht?.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")

                                ListItem(
                                    headlineContent = {
                                        Text(
                                            text = team.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    supportingContent = subtitle.takeIf { it.isNotEmpty() }?.let {
                                        { Text(text = it) }
                                    },
                                    leadingContent = {
                                        Icon(
                                            imageVector = Icons.Default.Groups,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                        )
                                    },
                                    modifier = Modifier.clickable {
                                        onSelectTeamQuery(team.name)
                                        queryText = ""
                                        isExpanded = false
                                        onClearSuggestions()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionSectionHeader(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Start,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
