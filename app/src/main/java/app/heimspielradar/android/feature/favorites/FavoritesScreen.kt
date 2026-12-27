package app.heimspielradar.android.feature.favorites

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.heimspielradar.android.BuildConfig
import app.heimspielradar.android.core.database.CacheMetaEntity
import app.heimspielradar.android.core.domain.model.FollowedTeam
import app.heimspielradar.android.core.domain.model.MapThemeMode
import app.heimspielradar.android.core.domain.model.TeamSuggestion
import app.heimspielradar.android.core.preferences.UserPreferences
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val PRIVACY_URL: String = "https://heimspielradar.app/datenschutz"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onShowFollowedMatches: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Favoriten & Einstellungen") },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "followed_teams") {
                FollowedTeamsSection(
                    followedTeams = uiState.followedTeams,
                    followedTeamIds = uiState.followedTeamIds,
                    searchQuery = uiState.searchQuery,
                    searchResults = uiState.searchResults,
                    isSearching = uiState.isSearching,
                    searchError = uiState.searchError,
                    onSearchQueryChange = viewModel::searchTeams,
                    onFollowTeam = viewModel::followTeam,
                    onUnfollowTeam = viewModel::unfollowTeam,
                    onShowFollowedMatches = onShowFollowedMatches,
                )
            }

            item(key = "settings") {
                SettingsSection(
                    preferences = uiState.preferences,
                    onMapThemeModeChange = viewModel::setMapThemeMode,
                    onShowRadiusCircleChange = viewModel::setShowRadiusCircle,
                    onDefaultRadiusKmChange = viewModel::setDefaultRadiusKm,
                )
            }

            item(key = "cache_info") {
                CacheAndInfoSection(
                    cacheMeta = uiState.cacheMeta,
                    isRefreshingCache = uiState.isRefreshingCache,
                    onRefreshCache = viewModel::refreshCache,
                    onOpenPrivacy = { openUrl(context, PRIVACY_URL) },
                )
            }
        }
    }
}

@Composable
private fun FollowedTeamsSection(
    followedTeams: List<FollowedTeam>,
    followedTeamIds: Set<Int>,
    searchQuery: String,
    searchResults: List<TeamSuggestion>,
    isSearching: Boolean,
    searchError: String?,
    onSearchQueryChange: (String) -> Unit,
    onFollowTeam: (TeamSuggestion) -> Unit,
    onUnfollowTeam: (Int) -> Unit,
    onShowFollowedMatches: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Gefolgte Teams",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Team suchen und hinzufügen…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    when {
                        isSearching -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        searchQuery.isNotEmpty() -> IconButton(
                            onClick = { onSearchQueryChange("") },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Suche leeren",
                            )
                        }
                    }
                },
            )

            if (searchError != null) {
                Text(
                    text = searchError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (searchResults.isNotEmpty()) {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        searchResults.take(6).forEachIndexed { index, suggestion ->
                            val alreadyFollowed = suggestion.id in followedTeamIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !alreadyFollowed) {
                                        onFollowTeam(suggestion)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = suggestion.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val subtitle = listOfNotNull(
                                        suggestion.akName,
                                        suggestion.geschlecht,
                                    ).joinToString(" · ")
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (alreadyFollowed) {
                                        Icons.Default.Check
                                    } else {
                                        Icons.Default.Add
                                    },
                                    contentDescription = if (alreadyFollowed) {
                                        "Bereits gefolgt"
                                    } else {
                                        "Team folgen"
                                    },
                                    tint = if (alreadyFollowed) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                            }
                            if (index < searchResults.take(6).lastIndex) {
                                HorizontalDivider()
                            }
                        }
                    }
                }
            } else if (searchQuery.trim().length >= 2 && !isSearching && searchError == null) {
                Text(
                    text = "Keine passenden Teams gefunden.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (followedTeams.isEmpty()) {
                Text(
                    text = "Noch keine Teams gefolgt. Suche oben nach deinem Verein oder Team.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    followedTeams.forEachIndexed { index, team ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = team.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onUnfollowTeam(team.teamId) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "${team.name} entfernen",
                                )
                            }
                        }
                        if (index < followedTeams.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onShowFollowedMatches,
                enabled = followedTeams.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Spiele meiner Teams anzeigen")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSection(
    preferences: UserPreferences,
    onMapThemeModeChange: (MapThemeMode) -> Unit,
    onShowRadiusCircleChange: (Boolean) -> Unit,
    onDefaultRadiusKmChange: (Int) -> Unit,
) {
    var sliderRadius by remember(preferences.defaultRadiusKm) {
        mutableFloatStateOf(preferences.defaultRadiusKm.toFloat())
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Einstellungen",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Kartenstil",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                val themeOptions = listOf(
                    MapThemeMode.FOLLOW_SYSTEM to "System-Theme folgen",
                    MapThemeMode.ALWAYS_LIGHT to "Immer hell",
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    themeOptions.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = preferences.mapThemeMode == mode,
                            onClick = { onMapThemeModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = themeOptions.size,
                            ),
                        ) {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Suchradius-Kreis auf Karte",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Zeigt den aktuellen Suchradius visuell auf der Karte an",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = preferences.showRadiusCircle,
                    onCheckedChange = onShowRadiusCircleChange,
                )
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Standard-Radius",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${sliderRadius.roundToInt()} km",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = sliderRadius,
                    onValueChange = { sliderRadius = it },
                    onValueChangeFinished = {
                        onDefaultRadiusKmChange(sliderRadius.roundToInt())
                    },
                    valueRange = FavoritesViewModel.MIN_RADIUS_KM.toFloat()..
                        FavoritesViewModel.MAX_RADIUS_KM.toFloat(),
                    steps = 17,
                )
            }
        }
    }
}

@Composable
private fun CacheAndInfoSection(
    cacheMeta: CacheMetaEntity?,
    isRefreshingCache: Boolean,
    onRefreshCache: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Offline-Cache & Info",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            InfoRow(
                label = "Letzte Synchronisierung",
                value = cacheMeta?.fetchedAtEpochMs?.let(::formatSyncTimestamp)
                    ?: "Noch nicht synchronisiert",
            )
            InfoRow(
                label = "Gespeicherte Spiele",
                value = "${cacheMeta?.matchCount ?: 0}",
            )

            OutlinedButton(
                onClick = onRefreshCache,
                enabled = !isRefreshingCache,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isRefreshingCache) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isRefreshingCache) "Aktualisiere…" else "Cache aktualisieren")
            }

            HorizontalDivider()

            InfoRow(
                label = "App-Version",
                value = BuildConfig.VERSION_NAME,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPrivacy)
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Datenschutz",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Datenschutzerklärung öffnen",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun formatSyncTimestamp(epochMs: Long): String {
    val formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm 'Uhr'", Locale.GERMAN)
        .withZone(ZoneId.of("Europe/Berlin"))
    return formatter.format(Instant.ofEpochMilli(epochMs))
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
