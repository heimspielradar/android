package app.heimspielradar.android.feature.matchdetail

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
                        textAlign = TextAlign.Center,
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
                    item(key = "hero") {
                        HeroMatchCard(
                            match = match,
                            isHomeFollowed = uiState.isHomeTeamFollowed,
                            isGuestFollowed = uiState.isGuestTeamFollowed,
                            onToggleFollow = viewModel::toggleFollowTeam,
                        )
                    }

                    if (match.isFeatured) {
                        item(key = "top_match") {
                            TopMatchCard(match = match)
                        }
                    }

                    item(key = "reminder") {
                        ReminderCard(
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
private fun HeroMatchCard(
    match: Match,
    isHomeFollowed: Boolean,
    isGuestFollowed: Boolean,
    onToggleFollow: (Team) -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                match.league?.name?.takeIf { it.isNotBlank() }?.let { leagueName ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = leagueName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = formatKickoffDateTime(match.kickoffDate, match.kickoffTime),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (match.isCancelled || match.isWithdrawn) {
                val statusLabel = if (match.isCancelled) {
                    "Dieses Spiel wurde abgesagt."
                } else {
                    "Dieses Spiel wurde zurückgezogen."
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TeamHeroBlock(
                    roleLabel = "Heim",
                    team = match.homeTeam,
                    isFollowed = isHomeFollowed,
                    onToggleFollow = { onToggleFollow(match.homeTeam) },
                )

                val result = match.result?.takeIf { it.isNotBlank() }
                if (result != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(
                                text = result,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                        }
                        Text(
                            text = if (match.confirmed) "Endergebnis" else "Vorläufiges Ergebnis",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = "vs.",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }
                }

                TeamHeroBlock(
                    roleLabel = "Gast",
                    team = match.guestTeam,
                    isFollowed = isGuestFollowed,
                    onToggleFollow = { onToggleFollow(match.guestTeam) },
                )
            }
        }
    }
}

@Composable
private fun TeamHeroBlock(
    roleLabel: String,
    team: Team,
    isFollowed: Boolean,
    onToggleFollow: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = roleLabel.uppercase(Locale.GERMAN),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = team.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FollowTeamPill(
            isFollowed = isFollowed,
            onClick = onToggleFollow,
        )
    }
}

@Composable
private fun FollowTeamPill(
    isFollowed: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (isFollowed) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = if (isFollowed) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (isFollowed) Icons.Default.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = if (isFollowed) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = if (isFollowed) "Folge ich" else "Team folgen",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isFollowed) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun TopMatchCard(match: Match) {
    val isDark = isSystemInDarkTheme()
    val containerColor = if (isDark) Color(0xFF2E2208) else Color(0xFFFFF8E1)
    val borderColor = if (isDark) Color(0xFF6E4F0D) else Color(0xFFFFD54F)
    val accentColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val badgeBgColor = if (isDark) Color(0xFF4A360B) else Color(0xFFFEF08A)
    val onContainerColor = if (isDark) Color(0xFFFEF3C7) else Color(0xFF451A03)
    val secondaryTextColor = if (isDark) Color(0xFFFDE68A).copy(alpha = 0.8f) else Color(0xFF78350F)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Top-Match",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = onContainerColor,
                    )
                }

                when (val meta = match.featuredMeta) {
                    is TopMatchMeta.Algorithm -> {
                        Surface(
                            color = badgeBgColor,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = "${meta.score} Pkt.",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    is TopMatchMeta.Admin -> {
                        Surface(
                            color = badgeBgColor,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = "Redaktionstipp",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    null -> Unit
                }
            }

            if (!match.featuredReason.isNullOrBlank()) {
                Text(
                    text = match.featuredReason,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = onContainerColor,
                )
            }

            val algorithmMeta = match.featuredMeta as? TopMatchMeta.Algorithm
            if (algorithmMeta != null && algorithmMeta.factors.isNotEmpty()) {
                HorizontalDivider(color = borderColor.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    algorithmMeta.factors.forEach { factor ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                color = badgeBgColor,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = "+${factor.points}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = factor.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = onContainerColor,
                                )
                                if (factor.description.isNotBlank()) {
                                    Text(
                                        text = factor.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secondaryTextColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderCard(
    match: Match,
    activeReminder: MatchReminder?,
    onSelectOffset: (Int) -> Unit,
) {
    val canSchedule = !match.isCancelled &&
        !match.isWithdrawn &&
        !match.kickoffDate.isNullOrBlank() &&
        !match.kickoffTime.isNullOrBlank()

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Tip-off-Erinnerung",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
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

            if (activeReminder != null && canSchedule) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Erinnerung aktiv: ${ReminderScheduler.offsetLabel(activeReminder.offsetMinutes)} vor Tip-off. Erneut tippen zum Entfernen.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            } else {
                Text(
                    text = if (canSchedule) {
                        "Wähle einen Zeitpunkt für eine lokale Benachrichtigung vor Spielbeginn."
                    } else {
                        "Für dieses Spiel kann keine Erinnerung gesetzt werden."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Halle & Anfahrt",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                if (distanceKm != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = String.format(Locale.GERMAN, "%.1f km", distanceKm),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (venue == null) {
                Text(
                    text = "Keine Spielhalle hinterlegt.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = venue.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    val addressLine = formatVenueAddress(venue)
                    if (addressLine.isNotBlank()) {
                        Text(
                            text = addressLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Button(
                    onClick = { onStartNavigation(venue) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Directions,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Route starten",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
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
