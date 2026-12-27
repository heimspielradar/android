package app.heimspielradar.android.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.heimspielradar.android.core.domain.model.FollowedTeam
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.MatchReminder
import kotlinx.serialization.json.Json

internal val cacheJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Entity(tableName = "matches_cache")
data class CachedMatchEntity(
    @PrimaryKey val id: Int,
    val payloadJson: String,
    val kickoffDate: String?,
    val kickoffTime: String?,
    val isFeatured: Boolean,
)

@Entity(tableName = "cache_meta")
data class CacheMetaEntity(
    @PrimaryKey val key: String = MASTERPOOL_KEY,
    val centerLat: Double,
    val centerLng: Double,
    val radiusKm: Double,
    val dateFrom: String,
    val dateTo: String,
    val fetchedAtEpochMs: Long,
    val matchCount: Int,
) {
    companion object {
        const val MASTERPOOL_KEY: String = "masterpool"
    }
}

@Entity(tableName = "followed_teams")
data class FollowedTeamEntity(
    @PrimaryKey val teamId: Int,
    val name: String,
    val shortName: String?,
    val clubId: Int?,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "match_reminders")
data class MatchReminderEntity(
    @PrimaryKey val matchId: Int,
    val offsetMinutes: Int,
    val triggerAtEpochMs: Long,
    val title: String,
    val venueName: String?,
    val kickoffLabel: String,
)

fun Match.toEntity(json: Json = cacheJson): CachedMatchEntity = CachedMatchEntity(
    id = id,
    payloadJson = json.encodeToString(Match.serializer(), this),
    kickoffDate = kickoffDate,
    kickoffTime = kickoffTime,
    isFeatured = isFeatured,
)

fun CachedMatchEntity.toDomain(json: Json = cacheJson): Match =
    json.decodeFromString(Match.serializer(), payloadJson)

fun CachedMatchEntity.toDomainOrNull(json: Json = cacheJson): Match? =
    runCatching { toDomain(json) }.getOrNull()

fun FollowedTeam.toEntity(): FollowedTeamEntity = FollowedTeamEntity(
    teamId = teamId,
    name = name,
    shortName = shortName,
    clubId = clubId,
    createdAtEpochMs = createdAtEpochMs,
)

fun FollowedTeamEntity.toDomain(): FollowedTeam = FollowedTeam(
    teamId = teamId,
    name = name,
    shortName = shortName,
    clubId = clubId,
    createdAtEpochMs = createdAtEpochMs,
)

fun MatchReminder.toEntity(): MatchReminderEntity = MatchReminderEntity(
    matchId = matchId,
    offsetMinutes = offsetMinutes,
    triggerAtEpochMs = triggerAtEpochMs,
    title = title,
    venueName = venueName,
    kickoffLabel = kickoffLabel,
)

fun MatchReminderEntity.toDomain(): MatchReminder = MatchReminder(
    matchId = matchId,
    offsetMinutes = offsetMinutes,
    triggerAtEpochMs = triggerAtEpochMs,
    title = title,
    venueName = venueName,
    kickoffLabel = kickoffLabel,
)
