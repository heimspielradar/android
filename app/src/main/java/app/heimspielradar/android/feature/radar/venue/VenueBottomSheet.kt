package app.heimspielradar.android.feature.radar.venue

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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

    val formattedAddress = remember(venue.street, venue.postalCode, venue.city) {
        val cityLine = listOf(venue.postalCode, venue.city)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        listOf(venue.street, cityLine)
            .filter { it.isNotBlank() }
            .joinToString(", ")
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
                Text(
                    text = venue.name.ifBlank { "Spielhalle" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (formattedAddress.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formattedAddress,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (formattedDistance != null || sortedMatches.size >= 2) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (formattedDistance != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = formattedDistance,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }

                        if (sortedMatches.size >= 2) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Whatshot,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    Text(
                                        text = "Heimspieltag · ${sortedMatches.size} Spiele",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { openMapsNavigation(context, venue) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Directions,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Route starten",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )

            Text(
                text = if (sortedMatches.size == 1) {
                    "1 Spiel in dieser Halle"
                } else {
                    "${sortedMatches.size} Spiele in dieser Halle"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = sortedMatches,
                    key = { it.id },
                ) { match ->
                    VenueMatchCard(
                        match = match,
                        followedTeamIds = followedTeamIds,
                        onMatchClick = { onMatchClick(match.id) },
                        onToggleFollowTeam = onToggleFollowTeam,
                    )
                }
            }
        }
    }
}

@Composable
private fun VenueMatchCard(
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

    val kickoffDateLabel = remember(match.kickoffDate) {
        formatGermanShortDate(match.kickoffDate)
    }
    val kickoffTimeLabel = remember(match.kickoffTime) {
        formatGermanKickoffTime(match.kickoffTime)
    }

    val matchupText = remember(match.homeTeam.name, match.guestTeam.name) {
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                append(match.homeTeam.name)
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Normal)) {
                append(" vs. ")
            }
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                append(match.guestTeam.name)
            }
        }
    }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onMatchClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Compact left time/date column
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.width(68.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = kickoffTimeLabel ?: "Offen",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    if (kickoffDateLabel != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = kickoffDateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Center matchup + badges
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = matchupText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                val leagueName = match.league?.name?.takeIf { it.isNotBlank() }
                if (leagueName != null || match.isFeatured) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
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

                        if (leagueName != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.weight(1f, fill = false),
                            ) {
                                Text(
                                    text = leagueName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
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
}

private val GERMAN_SHORT_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, dd.MM.", Locale.GERMANY)

private fun formatGermanShortDate(kickoffDate: String?): String? =
    kickoffDate?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
        runCatching {
            LocalDate.parse(raw).format(GERMAN_SHORT_DATE_FORMATTER)
        }.getOrDefault(raw)
    }

private fun formatGermanKickoffTime(kickoffTime: String?): String? =
    kickoffTime?.trim()?.takeIf { it.isNotEmpty() && it != "00:00" }
