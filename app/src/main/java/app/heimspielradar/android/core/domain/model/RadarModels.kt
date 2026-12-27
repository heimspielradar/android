package app.heimspielradar.android.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class League(
    val id: Int,
    val dbbId: Int = 0,
    val name: String,
    val seasonId: Int? = null,
    val seasonName: String? = null,
    val verbandName: String? = null,
    val skName: String? = null,
    val akName: String? = null,
    val geschlecht: String? = null,
)

@Serializable
data class Team(
    val id: Int,
    val dbbId: Int = 0,
    val name: String,
    val shortName: String? = null,
    val clubId: Int? = null,
    val primaryVenueId: Int? = null,
    val isWithdrawn: Boolean = false,
)

@Serializable
data class TeamSuggestion(
    val id: Int,
    val name: String,
    val shortName: String? = null,
    val clubId: Int? = null,
    val akName: String? = null,
    val geschlecht: String? = null,
    val matchCount: Int? = null,
)

@Serializable
data class Venue(
    val id: Int,
    val name: String,
    val street: String = "",
    val postalCode: String = "",
    val city: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
data class TopMatchFactor(
    val name: String,
    val points: Int,
    val description: String,
)

@Serializable
sealed interface TopMatchMeta {
    @Serializable
    data class Algorithm(
        val score: Int,
        val factors: List<TopMatchFactor> = emptyList(),
        val distanceKm: Double? = null,
        val homeRank: Int? = null,
        val guestRank: Int? = null,
        val totalTeams: Int? = null,
    ) : TopMatchMeta

    @Serializable
    data object Admin : TopMatchMeta
}

@Serializable
data class Match(
    val id: Int,
    val leagueId: Int,
    val league: League? = null,
    val matchDay: Int = 0,
    val matchNo: Int? = null,
    val kickoffDate: String? = null, // YYYY-MM-DD (Europe/Berlin)
    val kickoffTime: String? = null, // HH:mm (Europe/Berlin)
    val homeTeam: Team,
    val guestTeam: Team,
    val venue: Venue? = null,
    val result: String? = null,
    val confirmed: Boolean = false,
    val isFeatured: Boolean = false,
    val featuredUntil: String? = null,
    val featuredReason: String? = null,
    val featuredMeta: TopMatchMeta? = null,
    val distanceKm: Double? = null,
    val isWithdrawn: Boolean = false,
    val isCancelled: Boolean = false,
)

@Serializable
data class FollowedTeam(
    val teamId: Int,
    val name: String,
    val shortName: String? = null,
    val clubId: Int? = null,
    val createdAtEpochMs: Long = 0L,
)

@Serializable
data class MatchReminder(
    val matchId: Int,
    val offsetMinutes: Int, // 60 (1h), 120 (2h), 1440 (1d)
    val triggerAtEpochMs: Long,
    val title: String,
    val venueName: String? = null,
    val kickoffLabel: String = "",
)

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val label: String = "",
)

enum class DatePreset {
    TODAY,
    TOMORROW,
    WEEKEND,
    NEXT_WEEKEND,
    ALL,
    CUSTOM,
}

enum class MapThemeMode {
    FOLLOW_SYSTEM,
    ALWAYS_LIGHT,
}

data class NearbyMatchesQuery(
    val date: String? = null,
    val dateFrom: String? = null,
    val dateTo: String? = null,
    val teamQuery: String? = null,
    val teamIds: List<Int> = emptyList(),
    val lat: Double? = null,
    val lng: Double? = null,
    val radiusKm: Double? = null,
    val leagueIds: List<Int> = emptyList(),
    val genders: List<String> = emptyList(),
    val ageClasses: List<String> = emptyList(),
    val skillLevels: List<String> = emptyList(),
    val onlyUpcoming: Boolean = true,
)

data class HealthStatus(
    val status: String,
    val lastSyncedAt: String? = null,
    val version: String? = null,
)
