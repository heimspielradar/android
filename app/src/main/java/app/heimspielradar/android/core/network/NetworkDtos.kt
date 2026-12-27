package app.heimspielradar.android.core.network

import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.HealthStatus
import app.heimspielradar.android.core.domain.model.League
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.Team
import app.heimspielradar.android.core.domain.model.TeamSuggestion
import app.heimspielradar.android.core.domain.model.TopMatchFactor
import app.heimspielradar.android.core.domain.model.TopMatchMeta
import app.heimspielradar.android.core.domain.model.Venue
import kotlinx.serialization.Serializable

@Serializable
data class LeagueDto(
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
data class TeamDto(
    val id: Int,
    val dbbId: Int = 0,
    val name: String,
    val shortName: String? = null,
    val clubId: Int? = null,
    val primaryVenueId: Int? = null,
    val isWithdrawn: Boolean = false,
)

@Serializable
data class TeamSuggestionDto(
    val id: Int,
    val name: String,
    val shortName: String? = null,
    val clubId: Int? = null,
    val akName: String? = null,
    val geschlecht: String? = null,
    val matchCount: Int? = null,
)

@Serializable
data class VenueDto(
    val id: Int,
    val name: String,
    val street: String = "",
    val postalCode: String = "",
    val city: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val geocodedAt: String? = null,
    val kioskDescription: String? = null,
    val parkingNotes: String? = null,
)

@Serializable
data class TopMatchFactorDto(
    val name: String,
    val points: Int,
    val description: String,
)

@Serializable
data class TopMatchMetaDto(
    val type: String? = null,
    val score: Int? = null,
    val factors: List<TopMatchFactorDto> = emptyList(),
    val distanceKm: Double? = null,
    val homeRank: Int? = null,
    val guestRank: Int? = null,
    val totalTeams: Int? = null,
)

@Serializable
data class MatchDto(
    val id: Int,
    val leagueId: Int,
    val league: LeagueDto? = null,
    val matchDay: Int = 0,
    val matchNo: Int? = null,
    val kickoffDate: String? = null,
    val kickoffTime: String? = null,
    val homeTeam: TeamDto,
    val guestTeam: TeamDto,
    val venue: VenueDto? = null,
    val result: String? = null,
    val confirmed: Boolean = false,
    val isFeatured: Boolean = false,
    val featuredUntil: String? = null,
    val featuredReason: String? = null,
    val featuredMeta: TopMatchMetaDto? = null,
    val distanceKm: Double? = null,
    val isWithdrawn: Boolean = false,
    val isCancelled: Boolean = false,
)

@Serializable
data class HealthDto(
    val status: String = "unknown",
    val timestamp: String? = null,
    val lastSyncedAt: String? = null,
    val version: String? = null,
    val commitSha: String? = null,
    val uptimeSeconds: Long? = null,
    val builtAt: String? = null,
)

@Serializable
data class PhotonResponseDto(
    val type: String = "FeatureCollection",
    val features: List<PhotonFeatureDto> = emptyList(),
)

@Serializable
data class PhotonFeatureDto(
    val type: String = "Feature",
    val geometry: PhotonGeometryDto? = null,
    val properties: PhotonPropertiesDto? = null,
)

@Serializable
data class PhotonGeometryDto(
    val type: String = "Point",
    val coordinates: List<Double> = emptyList(),
)

@Serializable
data class PhotonPropertiesDto(
    val name: String? = null,
    val city: String? = null,
    val postcode: String? = null,
    val state: String? = null,
    val country: String? = null,
    val district: String? = null,
    val street: String? = null,
    val housenumber: String? = null,
)

fun LeagueDto.toDomain(): League = League(
    id = id,
    dbbId = dbbId,
    name = name,
    seasonId = seasonId,
    seasonName = seasonName,
    verbandName = verbandName,
    skName = skName,
    akName = akName,
    geschlecht = geschlecht,
)

fun TeamDto.toDomain(): Team = Team(
    id = id,
    dbbId = dbbId,
    name = name,
    shortName = shortName,
    clubId = clubId,
    primaryVenueId = primaryVenueId,
    isWithdrawn = isWithdrawn,
)

fun TeamSuggestionDto.toDomain(): TeamSuggestion = TeamSuggestion(
    id = id,
    name = name,
    shortName = shortName,
    clubId = clubId,
    akName = akName,
    geschlecht = geschlecht,
    matchCount = matchCount,
)

fun VenueDto.toDomain(): Venue = Venue(
    id = id,
    name = name,
    street = street,
    postalCode = postalCode,
    city = city,
    latitude = latitude,
    longitude = longitude,
)

fun TopMatchFactorDto.toDomain(): TopMatchFactor = TopMatchFactor(
    name = name,
    points = points,
    description = description,
)

fun TopMatchMetaDto.toDomain(): TopMatchMeta? = when (type) {
    "algorithm" -> TopMatchMeta.Algorithm(
        score = score ?: 0,
        factors = factors.map { it.toDomain() },
        distanceKm = distanceKm,
        homeRank = homeRank,
        guestRank = guestRank,
        totalTeams = totalTeams,
    )
    "admin" -> TopMatchMeta.Admin
    else -> null
}

fun MatchDto.toDomain(): Match = Match(
    id = id,
    leagueId = leagueId,
    league = league?.toDomain(),
    matchDay = matchDay,
    matchNo = matchNo,
    kickoffDate = kickoffDate,
    kickoffTime = kickoffTime,
    homeTeam = homeTeam.toDomain(),
    guestTeam = guestTeam.toDomain(),
    venue = venue?.toDomain(),
    result = result,
    confirmed = confirmed,
    isFeatured = isFeatured,
    featuredUntil = featuredUntil,
    featuredReason = featuredReason,
    featuredMeta = featuredMeta?.toDomain(),
    distanceKm = distanceKm,
    isWithdrawn = isWithdrawn,
    isCancelled = isCancelled,
)

fun HealthDto.toDomain(): HealthStatus = HealthStatus(
    status = status,
    lastSyncedAt = lastSyncedAt,
    version = version,
)

private val GERMAN_PLZ_REGEX = Regex("^\\d{5}$")

fun PhotonFeatureDto.toDomain(): GeoPoint? {
    val coords = geometry?.coordinates ?: return null
    if (coords.size < 2) return null

    val longitude = coords[0]
    val latitude = coords[1]
    if (!latitude.isFinite() || !longitude.isFinite()) return null

    val props = properties
    val rawName = props?.name?.trim().orEmpty()
    val rawCity = props?.city?.trim().orEmpty()
    val isPlzName = GERMAN_PLZ_REGEX.matches(rawName)
    val postcode = props?.postcode?.trim().takeUnless { it.isNullOrEmpty() }
        ?: if (isPlzName) rawName else ""

    val isDistinctSubLocality =
        rawName.isNotEmpty() &&
            !isPlzName &&
            rawCity.isNotEmpty() &&
            !rawName.equals(rawCity, ignoreCase = true)

    val label = when {
        isDistinctSubLocality && postcode.isNotEmpty() -> "$postcode $rawName ($rawCity)"
        isDistinctSubLocality -> "$rawName ($rawCity)"
        postcode.isNotEmpty() && rawCity.isNotEmpty() -> "$postcode $rawCity"
        rawCity.isNotEmpty() -> rawCity
        rawName.isNotEmpty() -> rawName
        else -> ""
    }

    return GeoPoint(
        latitude = latitude,
        longitude = longitude,
        label = label,
    )
}

fun PhotonResponseDto.toDomain(): List<GeoPoint> =
    features.mapNotNull { it.toDomain() }
