package app.heimspielradar.android.feature.matchdetail

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.MatchReminder
import app.heimspielradar.android.core.domain.model.Team
import app.heimspielradar.android.core.domain.model.TopMatchMeta
import app.heimspielradar.android.core.domain.model.Venue
import app.heimspielradar.android.feature.reminders.NotificationHelper
import app.heimspielradar.android.feature.reminders.ReminderScheduler
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
    matchId: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MatchDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var pendingReminderOffset by remember { mutableStateOf<Int?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val offset = pendingReminderOffset
        pendingReminderOffset = null
        if (granted && offset != null) {
            viewModel.setReminder(offset)
        } else if (!granted) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    "Ohne Benachrichtigungsberechtigung können keine Erinnerungen angezeigt werden.",
                )
            }
        }
    }

    LaunchedEffect(matchId) {
        viewModel.loadMatch(matchId)
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearFeedbackMessage()
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Spieldetails") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Zurück",
                        )
                    }
                },
                actions = {
                    val match = uiState.match
                    IconButton(
                        onClick = { if (match != null) shareMatch(context, match) },
                        enabled = match != null,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Spiel teilen",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            uiState.errorMessage != null && uiState.match == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = uiState.errorMessage ?: "Spiel konnte nicht geladen werden.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = viewModel::retry) {
                        Text("Erneut versuchen")
                    }
                }
            }

            uiState.match != null -> {
                val match = uiState.match!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "header") {
                        MatchHeaderCard(match = match)
                    }

                    if (match.isFeatured) {
                        item(key = "top_match") {
                            TopMatchExplanationCard(match = match)
                        }
                    }

                    item(key = "follow_teams") {
                        FollowTeamsSection(
                            homeTeam = match.homeTeam,
                            guestTeam = match.guestTeam,
                            isHomeFollowed = uiState.isHomeTeamFollowed,
                            isGuestFollowed = uiState.isGuestTeamFollowed,
                            onToggleFollow = viewModel::toggleFollowTeam,
                        )
                    }

                    item(key = "reminder") {
                        ReminderSection(
                            match = match,
                            activeReminder = uiState.activeReminder,
                            onSelectOffset = { offset ->
                                if (uiState.activeReminder?.offsetMinutes == offset) {
                                    viewModel.clearReminder()
                                } else if (
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !NotificationHelper.hasNotificationPermission(context)
                                ) {
                                    pendingReminderOffset = offset
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    )
                                } else {
                                    viewModel.setReminder(offset)
                                }
                            },
                        )
                    }

                    item(key = "venue") {
                        VenueNavigationCard(
                            venue = match.venue,
                            distanceKm = match.distanceKm,
                            onStartNavigation = { venue -> openNavigation(context, venue) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchHeaderCard(match: Match) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                match.league?.let { league ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = league.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                if (match.isCancelled) {
                    StatusBadge(text = "Abgesagt")
                } else if (match.isWithdrawn) {
                    StatusBadge(text = "Zurückgezogen")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = formatKickoffDateTime(match.kickoffDate, match.kickoffTime),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = match.homeTeam.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "vs.",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = match.guestTeam.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (!match.result.isNullOrBlank()) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (match.confirmed) "Endergebnis" else "Ergebnis (vorläufig)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = match.result,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TopMatchExplanationCard(match: Match) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Top-Match",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                val meta = match.featuredMeta
                if (meta is TopMatchMeta.Algorithm) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "${meta.score} Punkte",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (!match.featuredReason.isNullOrBlank()) {
                Text(
                    text = match.featuredReason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            when (val meta = match.featuredMeta) {
                is TopMatchMeta.Algorithm -> {
                    if (meta.factors.isNotEmpty()) {
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            meta.factors.forEach { factor ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = factor.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        if (factor.description.isNotBlank()) {
                                            Text(
                                                text = factor.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "+${factor.points}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                is TopMatchMeta.Admin -> {
                    Text(
                        text = "Redaktionelle Empfehlung",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun FollowTeamsSection(
    homeTeam: Team,
    guestTeam: Team,
    isHomeFollowed: Boolean,
    isGuestFollowed: Boolean,
    onToggleFollow: (Team) -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Teams folgen",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            TeamFollowRow(
                label = "Heimteam",
                team = homeTeam,
                isFollowed = isHomeFollowed,
                onClick = { onToggleFollow(homeTeam) },
            )
            TeamFollowRow(
                label = "Gastteam",
                team = guestTeam,
                isFollowed = isGuestFollowed,
                onClick = { onToggleFollow(guestTeam) },
            )
        }
    }
}

@Composable
private fun TeamFollowRow(
    label: String,
    team: Team,
    isFollowed: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = team.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        if (isFollowed) {
            FilledTonalButton(onClick = onClick) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Folge ich")
            }
        } else {
            OutlinedButton(onClick = onClick) {
                Icon(
                    imageVector = Icons.Outlined.StarOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Folgen")
            }
        }
    }
}

@Composable
private fun ReminderSection(
    match: Match,
    activeReminder: MatchReminder?,
    onSelectOffset: (Int) -> Unit,
) {
    val canSchedule = !match.isCancelled &&
        !match.isWithdrawn &&
        !match.kickoffDate.isNullOrBlank() &&
        !match.kickoffTime.isNullOrBlank()

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (activeReminder != null) {
                        Icons.Default.NotificationsActive
                    } else {
                        Icons.Default.NotificationsNone
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Tip-off-Erinnerung",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = when {
                    !canSchedule -> "Für dieses Spiel kann keine Erinnerung gesetzt werden."
                    activeReminder != null ->
                        "Aktiv: ${ReminderScheduler.offsetLabel(activeReminder.offsetMinutes)} vor Tip-off (erneut tippen zum Deaktivieren)"
                    else -> "Erhalte eine lokale Benachrichtigung vor Spielbeginn:"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReminderScheduler.OFFSET_OPTIONS.forEach { offset ->
                    val selected = activeReminder?.offsetMinutes == offset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectOffset(offset) },
                        enabled = canSchedule,
                        label = { Text(ReminderScheduler.offsetLabel(offset)) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun VenueNavigationCard(
    venue: Venue?,
    distanceKm: Double?,
    onStartNavigation: (Venue) -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Halle & Anfahrt",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (venue == null) {
                Text(
                    text = "Keine Spielhalle hinterlegt.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = venue.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )

                val addressLine = formatVenueAddress(venue)
                if (addressLine.isNotBlank()) {
                    Text(
                        text = addressLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (distanceKm != null) {
                    Text(
                        text = String.format(Locale.GERMAN, "%.1f km entfernt", distanceKm),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Button(
                    onClick = { onStartNavigation(venue) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.Directions,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Route starten")
                }
            }
        }
    }
}

private fun shareMatch(context: Context, match: Match) {
    val home = match.homeTeam.name
    val guest = match.guestTeam.name
    val date = match.kickoffDate.orEmpty()
    val time = match.kickoffTime.orEmpty()
    val venue = match.venue?.name ?: "Halle unbekannt"
    val shareText = "🏀 $home vs $guest\n$date $time\n$venue\n${BuildConfig.WEB_BASE_URL}/matches/${match.id}"

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Spiel teilen"))
}

private fun openNavigation(context: Context, venue: Venue) {
    val lat = venue.latitude
    val lng = venue.longitude
    val addressQuery = listOf(venue.name, venue.street, venue.postalCode, venue.city)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    val geoUri = if (lat != null && lng != null) {
        Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(venue.name)})")
    } else {
        Uri.parse("geo:0,0?q=${Uri.encode(addressQuery)}")
    }

    val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)
    try {
        context.startActivity(geoIntent)
    } catch (_: ActivityNotFoundException) {
        val mapsQuery = if (lat != null && lng != null) {
            "$lat,$lng"
        } else {
            Uri.encode(addressQuery)
        }
        val fallbackUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$mapsQuery")
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, fallbackUri))
        }
    }
}

private fun formatVenueAddress(venue: Venue): String {
    val cityPart = listOf(venue.postalCode, venue.city)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    return listOf(venue.street, cityPart)
        .filter { it.isNotBlank() }
        .joinToString(", ")
}

private fun formatKickoffDateTime(kickoffDate: String?, kickoffTime: String?): String {
    val dateFormatted = kickoffDate?.takeIf { it.isNotBlank() }?.let { raw ->
        runCatching {
            val formatter = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.GERMAN)
            LocalDate.parse(raw.trim()).format(formatter)
        }.getOrDefault(raw)
    }
    val timeFormatted = kickoffTime?.takeIf { it.isNotBlank() }?.let { "$it Uhr" }
    return listOfNotNull(dateFormatted, timeFormatted)
        .joinToString(" · ")
        .ifBlank { "Termin offen" }
}
