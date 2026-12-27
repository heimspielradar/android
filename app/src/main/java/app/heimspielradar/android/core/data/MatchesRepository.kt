package app.heimspielradar.android.core.data

import app.heimspielradar.android.core.database.CacheMetaEntity
import app.heimspielradar.android.core.database.FollowedTeamDao
import app.heimspielradar.android.core.database.MasterpoolPolicy
import app.heimspielradar.android.core.database.MasterpoolRequest
import app.heimspielradar.android.core.database.MatchCacheDao
import app.heimspielradar.android.core.database.MatchReminderDao
import app.heimspielradar.android.core.database.toDomain
import app.heimspielradar.android.core.database.toDomainOrNull
import app.heimspielradar.android.core.database.toEntity
import app.heimspielradar.android.core.domain.model.FollowedTeam
import app.heimspielradar.android.core.domain.model.League
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.MatchReminder
import app.heimspielradar.android.core.domain.model.Team
import app.heimspielradar.android.core.domain.model.TeamSuggestion
import app.heimspielradar.android.core.network.HeimspielRadarApi
import app.heimspielradar.android.core.network.toDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

data class SyncOutcome(
    val matches: List<Match>,
    val fromCache: Boolean,
    val errorMessage: String? = null,
)

@Singleton
class MatchesRepository @Inject constructor(
    private val api: HeimspielRadarApi,
    private val matchCacheDao: MatchCacheDao,
    private val followedTeamDao: FollowedTeamDao,
    private val matchReminderDao: MatchReminderDao,
) {
    private val berlinZone: ZoneId = ZoneId.of("Europe/Berlin")

    fun observeCachedMatches(): Flow<List<Match>> =
        matchCacheDao.observeAll().map { entities ->
            entities.mapNotNull { it.toDomainOrNull() }
        }

    fun observeCacheMeta(): Flow<CacheMetaEntity?> = matchCacheDao.observeMeta()

    fun observeFollowedTeams(): Flow<List<FollowedTeam>> =
        followedTeamDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeFollowedTeamIds(): Flow<Set<Int>> =
        followedTeamDao.observeIds().map { it.toSet() }

    fun observeReminders(): Flow<List<MatchReminder>> =
        matchReminderDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeReminderForMatch(matchId: Int): Flow<MatchReminder?> =
        matchReminderDao.observeByMatchId(matchId).map { it?.toDomain() }

    suspend fun syncMasterpool(
        lat: Double,
        lng: Double,
        requestedRadiusKm: Double,
        dateFrom: String? = null,
        dateTo: String? = null,
        forceRefresh: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): SyncOutcome {
        val currentMeta = matchCacheDao.getMeta()
        val request = MasterpoolRequest(
            lat = lat,
            lng = lng,
            radiusKm = requestedRadiusKm,
            dateFrom = dateFrom,
            dateTo = dateTo,
        )

        if (!forceRefresh && !MasterpoolPolicy.shouldRefetch(currentMeta, request, nowEpochMs)) {
            val cached = matchCacheDao.getAll().mapNotNull { it.toDomainOrNull() }
            return SyncOutcome(matches = cached, fromCache = true)
        }

        val todayBerlin = LocalDate.now(berlinZone)
        val (defaultFrom, defaultTo) = MasterpoolPolicy.masterpoolDateRange(todayBerlin)
        val fetchFrom = if (dateFrom != null && dateFrom < defaultFrom) dateFrom else defaultFrom
        val fetchTo = if (dateTo != null && dateTo > defaultTo) dateTo else defaultTo
        val fetchRadius = max(MasterpoolPolicy.MASTERPOOL_RADIUS_KM, requestedRadiusKm)

        return try {
            val remoteMatches = api.getMatches(
                lat = lat,
                lng = lng,
                radiusKm = fetchRadius,
                dateFrom = fetchFrom,
                dateTo = fetchTo,
            ).map { it.toDomain() }

            matchCacheDao.replaceAll(remoteMatches.map { it.toEntity() })
            matchCacheDao.upsertMeta(
                CacheMetaEntity(
                    centerLat = lat,
                    centerLng = lng,
                    radiusKm = fetchRadius,
                    dateFrom = fetchFrom,
                    dateTo = fetchTo,
                    fetchedAtEpochMs = nowEpochMs,
                    matchCount = remoteMatches.size,
                ),
            )
            SyncOutcome(matches = remoteMatches, fromCache = false)
        } catch (e: Exception) {
            val fallback = matchCacheDao.getAll().mapNotNull { it.toDomainOrNull() }
            SyncOutcome(
                matches = fallback,
                fromCache = true,
                errorMessage = e.localizedMessage ?: "Netzwerkfehler beim Laden der Spiele",
            )
        }
    }

    suspend fun searchMatchesByTeam(
        teamQuery: String? = null,
        teamIds: List<Int> = emptyList(),
        lat: Double? = null,
        lng: Double? = null,
    ): Result<List<Match>> = runCatching {
        api.getMatches(
            lat = lat,
            lng = lng,
            teamQuery = teamQuery?.takeIf { it.isNotBlank() },
            teamIds = teamIds.takeIf { it.isNotEmpty() }?.joinToString(","),
        ).map { it.toDomain() }
    }

    suspend fun getMatchById(matchId: Int): Result<Match> = runCatching {
        matchCacheDao.getById(matchId)?.toDomainOrNull()
            ?: api.getMatchById(matchId).toDomain()
    }

    suspend fun getTeamSuggestions(query: String): Result<List<TeamSuggestion>> = runCatching {
        if (query.trim().length < 2) emptyList()
        else api.getTeamSuggestions(query.trim()).map { it.toDomain() }
    }

    suspend fun getLeagues(lat: Double? = null, lng: Double? = null, radiusKm: Double? = null): Result<List<League>> =
        runCatching {
            api.getLeagues(lat = lat, lng = lng, radiusKm = radiusKm).map { it.toDomain() }
        }

    suspend fun toggleFollowTeam(team: Team, currentlyFollowed: Boolean) {
        if (currentlyFollowed) {
            followedTeamDao.deleteById(team.id)
        } else {
            followedTeamDao.upsert(
                FollowedTeam(
                    teamId = team.id,
                    name = team.name,
                    shortName = team.shortName,
                    clubId = team.clubId,
                    createdAtEpochMs = System.currentTimeMillis(),
                ).toEntity(),
            )
        }
    }

    suspend fun followTeamSuggestion(suggestion: TeamSuggestion) {
        followedTeamDao.upsert(
            FollowedTeam(
                teamId = suggestion.id,
                name = suggestion.name,
                shortName = suggestion.shortName,
                clubId = suggestion.clubId,
                createdAtEpochMs = System.currentTimeMillis(),
            ).toEntity(),
        )
    }

    suspend fun unfollowTeam(teamId: Int) {
        followedTeamDao.deleteById(teamId)
    }

    suspend fun saveReminder(reminder: MatchReminder) {
        matchReminderDao.upsert(reminder.toEntity())
    }

    suspend fun deleteReminder(matchId: Int) {
        matchReminderDao.deleteByMatchId(matchId)
    }

    suspend fun getAllReminders(): List<MatchReminder> =
        matchReminderDao.getAll().map { it.toDomain() }
}
