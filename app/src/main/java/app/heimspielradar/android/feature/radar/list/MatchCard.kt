package app.heimspielradar.android.feature.radar.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.heimspielradar.android.core.domain.model.Match
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val GERMAN_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EE, dd.MM.", Locale.GERMAN)

@Composable
fun MatchCard(
    match: Match,
    isHomeFollowed: Boolean,
    isGuestFollowed: Boolean,
    onClick: () -> Unit,
    onShowOnMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAnyFollowed = isHomeFollowed || isGuestFollowed
    val kickoffLabel = formatKickoffLabel(match.kickoffDate, match.kickoffTime)

    ElevatedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // Top row: Date/time + Badges + Favorite indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = kickoffLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.weight(1f))

                if (match.isCancelled) {
                    StatusBadge(
                        text = "Abgesagt",
                        isError = true,
                    )
                } else if (match.isWithdrawn) {
                    StatusBadge(
                        text = "Zurückgezogen",
                        isError = true,
                    )
                }

                if (match.isFeatured) {
                    TopMatchBadge(reason = match.featuredReason)
                }

                if (isAnyFollowed) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Gefolgtes Team",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Teams + optional result
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    TeamNameRow(
                        name = match.homeTeam.name,
                        isFollowed = isHomeFollowed,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    TeamNameRow(
                        name = match.guestTeam.name,
                        isFollowed = isGuestFollowed,
                    )
                }

                val result = match.result?.takeIf { it.isNotBlank() }
                if (result != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = result,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // League badge
            val leagueLabel = match.league?.name?.takeIf { it.isNotBlank() }
            if (leagueLabel != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = leagueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Bottom row: Venue + city + distance + Show on map button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))

                val venueText = buildVenueText(match)
                Text(
                    text = venueText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                val distance = match.distanceKm
                if (distance != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = String.format(Locale.GERMAN, "%.1f km", distance),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                IconButton(
                    onClick = onShowOnMap,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "Auf Karte zeigen",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun TopMatchBadge(
    reason: String? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = Icons.Default.LocalFireDepartment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = reason?.takeIf { it.isNotBlank() && it.length <= 16 } ?: "Topspiel",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TeamNameRow(
    name: String,
    isFollowed: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (isFollowed) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun StatusBadge(
    text: String,
    isError: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isError) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

private fun formatKickoffLabel(date: String?, time: String?): String {
    val formattedDate = if (!date.isNullOrBlank()) {
        runCatching { LocalDate.parse(date).format(GERMAN_DATE_FORMATTER) }
            .getOrDefault(date)
    } else {
        "Termin offen"
    }

    val cleanTime = time?.trim().orEmpty()
    return if (cleanTime.isNotEmpty() && cleanTime != "00:00") {
        "$formattedDate · $cleanTime Uhr"
    } else {
        formattedDate
    }
}

private fun buildVenueText(match: Match): String {
    val venue = match.venue ?: return "Spielort offen"
    val parts = listOfNotNull(
        venue.name.takeIf { it.isNotBlank() },
        venue.city.takeIf { it.isNotBlank() },
    )
    return if (parts.isNotEmpty()) parts.joinToString(", ") else "Spielort offen"
}
