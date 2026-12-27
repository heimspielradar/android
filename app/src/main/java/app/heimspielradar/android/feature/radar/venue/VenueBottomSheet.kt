package app.heimspielradar.android.feature.radar.venue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.Team
import app.heimspielradar.android.core.domain.model.Venue
import app.heimspielradar.android.core.domain.query.MatchQueryEngine
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VenueBottomSheet(
    venue: Venue,
    matches: List<Match>,
    distanceKm: Double?,
    followedTeamIds: Set<Int>,
    onDismiss: () -> Unit,
    onMatchClick: (Int) -> Unit,
    onToggleFollowTeam: (Team, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    val sortedMatches = remember(matches) {
        matches.sortedWith(MatchQueryEngine::compareMatchesChronologically)
    }

    val cityLine = remember(venue.postalCode, venue.city) {
        listOf(venue.postalCode, venue.city)
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

    val formattedDistance = remember(distanceKm) {
        distanceKm?.let { String.format(Locale.GERMANY, "%.1f km", it) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // Venue Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = venue.name.ifBlank { "Spielhalle" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (venue.street.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = venue.street,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (cityLine.isNotBlank()) {
                            Text(
                                text = cityLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (formattedDistance != null) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = formattedDistance,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = { openMapsNavigation(context, venue) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Directions,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Route starten")
                    }

                    if (sortedMatches.size >= 2) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Whatshot,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = "${sortedMatches.size} Spiele",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider()

            Text(
                text = if (sortedMatches.size == 1) {
                    "1 Spiel in dieser Halle"
                } else {
                    "${sortedMatches.size} Spiele in dieser Halle"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(
                    items = sortedMatches,
                    key = { it.id },
                ) { match ->
                    VenueMatchRow(
                        match = match,
                        followedTeamIds = followedTeamIds,
                        onMatchClick = { onMatchClick(match.id) },
                        onToggleFollowTeam = onToggleFollowTeam,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun VenueMatchRow(
    match: Match,
    followedTeamIds: Set<Int>,
    onMatchClick: () -> Unit,
    onToggleFollowTeam: (Team, Boolean) -> Unit,
) {
    val isHomeFollowed = match.homeTeam.id in followedTeamIds
    val isGuestFollowed = match.guestTeam.id in followedTeamIds
    val isAnyFollowed = isHomeFollowed || isGuestFollowed
    val favoriteTargetTeam = if (!isHomeFollowed && isGuestFollowed) {
        match.guestTeam
    } else {
        match.homeTeam
    }

    val kickoffLabel = remember(match.kickoffDate, match.kickoffTime) {
        formatGermanKickoff(match.kickoffDate, match.kickoffTime)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onMatchClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = kickoffLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )

                if (match.isFeatured) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = "Topspiel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${match.homeTeam.name} vs. ${match.guestTeam.name}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val leagueName = match.league?.name
            if (!leagueName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = leagueName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        IconButton(
            onClick = { onToggleFollowTeam(favoriteTargetTeam, !isAnyFollowed) },
        ) {
            Icon(
                imageVector = if (isAnyFollowed) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                contentDescription = if (isAnyFollowed) {
                    "${favoriteTargetTeam.name} nicht mehr folgen"
                } else {
                    "${favoriteTargetTeam.name} folgen"
                },
                tint = if (isAnyFollowed) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

private val GERMAN_SHORT_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, dd.MM.", Locale.GERMANY)

private fun formatGermanKickoff(kickoffDate: String?, kickoffTime: String?): String {
    val formattedDate = kickoffDate?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
        runCatching {
            LocalDate.parse(raw).format(GERMAN_SHORT_DATE_FORMATTER)
        }.getOrDefault(raw)
    }

    val formattedTime = kickoffTime?.trim()
        ?.takeIf { it.isNotEmpty() && it != "00:00" }
        ?.let { "$it Uhr" }

    return when {
        formattedDate != null && formattedTime != null -> "$formattedDate · $formattedTime"
        formattedDate != null -> formattedDate
        formattedTime != null -> formattedTime
        else -> "Termin offen"
    }
}
