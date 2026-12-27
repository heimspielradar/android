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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.TeamSuggestion

@Suppress("UNUSED_PARAMETER")
@Composable
fun RadarSearchBar(
    locationLabel: String,
    radiusKm: Double,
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
    modifier: Modifier = Modifier,
    matchCount: Int? = null,
    isLoading: Boolean = false,
    activeFilterCount: Int = 0,
    onOpenFilters: (() -> Unit)? = null,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var queryText by rememberSaveable { mutableStateOf("") }

    val pillColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
    val pillShape = RoundedCornerShape(28.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        if (!isExpanded) {
            val subtitle = buildList {
                locationLabel.trim().takeIf { it.isNotEmpty() }?.let(::add)
                add("${radiusKm.toInt()} km")
                when {
                    isLoading -> add("Lädt…")
                    matchCount != null -> add(
                        if (matchCount == 1) "1 Spiel" else "$matchCount Spiele",
                    )
                }
            }.joinToString(" · ")

            Surface(
                shape = pillShape,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
                color = pillColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = true }
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Suchen",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ort oder Team suchen",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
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
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = "Mein Standort",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = pillShape,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
                color = pillColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = queryText,
                    onValueChange = { next ->
                        queryText = next
                        onSearchPlaces(next)
                        onSearchTeams(next)
                    },
                    placeholder = {
                        Text(
                            text = "Stadt, PLZ oder Team suchen…",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    imageVector = Icons.Rounded.Close,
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
                    shape = pillShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        unfocusedBorderColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val hasSuggestions = placeSuggestions.isNotEmpty() || teamSuggestions.isNotEmpty()
            if (hasSuggestions) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.98f),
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
                                            imageVector = Icons.Rounded.Place,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    colors = ListItemDefaults.colors(
                                        containerColor = Color.Transparent,
                                    ),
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
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                )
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
                                        {
                                            Text(
                                                text = it,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    },
                                    leadingContent = {
                                        Icon(
                                            imageVector = Icons.Rounded.Groups,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                        )
                                    },
                                    colors = ListItemDefaults.colors(
                                        containerColor = Color.Transparent,
                                    ),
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
