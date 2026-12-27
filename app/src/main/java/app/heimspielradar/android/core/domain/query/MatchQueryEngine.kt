package app.heimspielradar.android.core.domain.query

import app.heimspielradar.android.core.domain.model.DatePreset
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.NearbyMatchesQuery
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

data class UpcomingCutoff(
    val cutoffDateStr: String,
    val cutoffTimeStr: String,
)

/**
 * Pure Kotlin 1:1 port of `libs/shared-types/src/lib/match-query.ts`.
 * Provides Europe/Berlin cutoff checks, Haversine distance calculation,
 * reserve-team disambiguation, chronological/featured sorting, date preset
 * resolution, and full in-memory [NearbyMatchesQuery] evaluation.
 */
object MatchQueryEngine {

    val BERLIN_ZONE: ZoneId = ZoneId.of("Europe/Berlin")

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val PAREN_TEAM_NUM_REGEX = Regex("""\((\d+)\)$""")
    private val SPACE_TEAM_NUM_REGEX = Regex("""\s(\d+)$""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    private const val EARTH_RADIUS_KM = 6371.0
    private const val MISSING_DISTANCE_SENTINEL = 9999.0

    private data class ParsedTeamNumber(
        val base: String,
        val num: Int? = null,
    )

    /**
     * Returns the Europe/Berlin cutoff date and time (2 hours prior to [now]).
     * DBB matches are scheduled in Europe/Berlin local time.
     */
    fun getUpcomingCutoffBerlin(now: Instant = Instant.now()): UpcomingCutoff {
        val cutoffZoned = now.minus(Duration.ofHours(2)).atZone(BERLIN_ZONE)
        return UpcomingCutoff(
            cutoffDateStr = cutoffZoned.format(DATE_FORMATTER),
            cutoffTimeStr = cutoffZoned.format(TIME_FORMATTER),
        )
    }

    /**
     * Checks whether a match is upcoming according to the 2-hour Europe/Berlin live cutoff window.
     * Completed matches (having non-empty results) and unscheduled matches without kickoffDate return false.
     * Matches with kickoffTime '00:00' or missing on the cutoff date are treated as unscheduled game day entries.
     */
    fun isMatchUpcoming(
        match: Match,
        cutoff: UpcomingCutoff = getUpcomingCutoffBerlin(),
    ): Boolean {
        val hasResult = !match.result.isNullOrBlank()
        val kickoffDate = match.kickoffDate

        if (hasResult || kickoffDate.isNullOrEmpty()) {
            return false
        }

        if (kickoffDate > cutoff.cutoffDateStr) {
            return true
        }

        if (kickoffDate < cutoff.cutoffDateStr) {
            return false
        }

        val time = match.kickoffTime?.trim().orEmpty()
        if (time.isEmpty() || time == "00:00") {
            return true
        }

        return time > cutoff.cutoffTimeStr
    }

    /**
     * Haversine formula to compute great-circle distance between two geographic coordinates in kilometers.
     * Rounded to 1 decimal place.
     */
    fun calculateDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)

        val sinDLat = sin(dLat / 2.0)
        val sinDLon = sin(dLon / 2.0)

        val a = (
            sinDLat * sinDLat +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sinDLon * sinDLon
            ).coerceIn(0.0, 1.0)

        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return floor(EARTH_RADIUS_KM * c * 10.0 + 0.5) / 10.0
    }

    /**
     * Extracts a trailing team number suffix like "Team 2" or "Team (2)" in linear time.
     */
    private fun parseTeamNumberSuffix(input: String): ParsedTeamNumber {
        val trimmed = input.trim()

        val parenMatch = PAREN_TEAM_NUM_REGEX.find(trimmed)
        if (parenMatch != null) {
            return ParsedTeamNumber(
                base = trimmed.substring(0, parenMatch.range.first).trim(),
                num = parenMatch.groupValues[1].toIntOrNull(),
            )
        }

        val spaceMatch = SPACE_TEAM_NUM_REGEX.find(trimmed)
        if (spaceMatch != null) {
            return ParsedTeamNumber(
                base = trimmed.substring(0, spaceMatch.range.first).trim(),
                num = spaceMatch.groupValues[1].toIntOrNull(),
            )
        }

        return ParsedTeamNumber(base = trimmed)
    }

    /**
     * Disambiguates team number queries (e.g. distinguishing first teams from reserve teams like Team 2).
     */
    fun isTeamNumberMatch(
        teamName: String,
        shortName: String?,
        queryNum: Int?,
        rawQuery: String,
    ): Boolean {
        val parsed = parseTeamNumberSuffix(teamName)
        val tBase = parsed.base.lowercase(Locale.ROOT)
        val tNum = parsed.num ?: 1
        val sLower = shortName?.trim()?.lowercase(Locale.ROOT).orEmpty()

        if (queryNum != null) {
            return tNum == queryNum
        }

        // queryNum is null: if candidate is a reserve team (>= 2), check if query targets its base
        if (tNum >= 2) {
            val rawLower = rawQuery.trim().lowercase(Locale.ROOT)
            if (rawLower.contains(tBase) || (sLower.isNotEmpty() && rawLower.contains(sLower))) {
                return false
            }
        }

        return true
    }

    /**
     * Compares two matches chronologically by kickoffDate ascending (null/empty last),
     * then kickoffTime ascending (null/empty/'00:00' last), then id ascending.
     */
    fun compareMatchesChronologically(a: Match, b: Match): Int {
        val dateA = a.kickoffDate?.trim().orEmpty()
        val dateB = b.kickoffDate?.trim().orEmpty()

        if (dateA != dateB) {
            if (dateA.isEmpty()) return 1
            if (dateB.isEmpty()) return -1
            return dateA.compareTo(dateB)
        }

        val rawTimeA = a.kickoffTime?.trim().orEmpty()
        val rawTimeB = b.kickoffTime?.trim().orEmpty()
        val timeA = if (rawTimeA == "00:00") "" else rawTimeA
        val timeB = if (rawTimeB == "00:00") "" else rawTimeB

        if (timeA != timeB) {
            if (timeA.isEmpty()) return 1
            if (timeB.isEmpty()) return -1
            return timeA.compareTo(timeB)
        }

        return a.id.compareTo(b.id)
    }

    /**
     * Sorts matches:
     * 1. Featured matches first.
     * 2. If [hasTeamQuery] is true: chronologically.
     * 3. Otherwise: distance ascending, then chronologically.
     */
    fun sortMatches(
        matches: List<Match>,
        hasTeamQuery: Boolean = false,
    ): List<Match> = matches.sortedWith { a, b ->
        val aFeatured = if (a.isFeatured) 1 else 0
        val bFeatured = if (b.isFeatured) 1 else 0

        if (aFeatured != bFeatured) {
            return@sortedWith bFeatured - aFeatured
        }

        if (hasTeamQuery) {
            return@sortedWith compareMatchesChronologically(a, b)
        }

        val distCmp = (a.distanceKm ?: MISSING_DISTANCE_SENTINEL)
            .compareTo(b.distanceKm ?: MISSING_DISTANCE_SENTINEL)

        if (distCmp != 0) {
            return@sortedWith distCmp
        }

        compareMatchesChronologically(a, b)
    }

    /**
     * Resolves a [DatePreset] into an inclusive `(dateFrom, dateTo)` ISO-8601 date pair
     * relative to [todayBerlin] in `Europe/Berlin`.
     */
    fun resolveDatePreset(
        preset: DatePreset,
        todayBerlin: LocalDate = LocalDate.now(BERLIN_ZONE),
    ): Pair<String?, String?> {
        return when (preset) {
            DatePreset.TODAY -> {
                val formatted = todayBerlin.format(DATE_FORMATTER)
                formatted to formatted
            }

            DatePreset.TOMORROW -> {
                val formatted = todayBerlin.plusDays(1).format(DATE_FORMATTER)
                formatted to formatted
            }

            DatePreset.WEEKEND -> {
                val saturday = todayBerlin.plusDays(daysToCurrentWeekendSaturday(todayBerlin))
                val sunday = saturday.plusDays(1)
                saturday.format(DATE_FORMATTER) to sunday.format(DATE_FORMATTER)
            }

            DatePreset.NEXT_WEEKEND -> {
                val saturday = todayBerlin.plusDays(daysToCurrentWeekendSaturday(todayBerlin) + 7L)
                val sunday = saturday.plusDays(1)
                saturday.format(DATE_FORMATTER) to sunday.format(DATE_FORMATTER)
            }

            DatePreset.ALL, DatePreset.CUSTOM -> null to null
        }
    }

    private fun daysToCurrentWeekendSaturday(today: LocalDate): Long = when (today.dayOfWeek) {
        DayOfWeek.SATURDAY -> 0L
        DayOfWeek.SUNDAY -> -1L
        DayOfWeek.MONDAY -> 5L
        DayOfWeek.TUESDAY -> 4L
        DayOfWeek.WEDNESDAY -> 3L
        DayOfWeek.THURSDAY -> 2L
        DayOfWeek.FRIDAY -> 1L
    }

    /**
     * Pure domain specification evaluator that evaluates a [NearbyMatchesQuery] against
     * an in-memory list of matches with full filter and sorting parity with `match-query.ts`.
     */
    fun evaluateMatchesQuery(
        matches: List<Match>,
        query: NearbyMatchesQuery,
        now: Instant = Instant.now(),
    ): List<Match> {
        val validTeamIds = query.teamIds.filter { it > 0 }.toSet()
        val hasTeamIds = validTeamIds.isNotEmpty()
        val trimmedTeamQuery = query.teamQuery?.trim().orEmpty()
        val hasTeamQuery = trimmedTeamQuery.isNotEmpty()
        val hasGlobalTeamFilter = hasTeamQuery || hasTeamIds

        val cutoff = if (query.onlyUpcoming) getUpcomingCutoffBerlin(now) else null

        val lat = query.lat
        val lng = query.lng
        val validLat = if (lat != null && !lat.isNaN()) lat else null
        val validLng = if (lng != null && !lng.isNaN()) lng else null

        val leagueIdSet = if (query.leagueIds.isNotEmpty()) query.leagueIds.toSet() else emptySet()
        val genderLowerSet = if (query.genders.isNotEmpty()) {
            query.genders.map { it.lowercase(Locale.ROOT) }.toSet()
        } else {
            emptySet()
        }
        val ageClassSet = if (query.ageClasses.isNotEmpty()) query.ageClasses.toSet() else emptySet()
        val skillLevelSet = if (query.skillLevels.isNotEmpty()) query.skillLevels.toSet() else emptySet()

        val parsedTeamQuery = if (hasTeamQuery) parseTeamNumberSuffix(trimmedTeamQuery) else null
        val queryNum = parsedTeamQuery?.num
        val searchPhraseLower = if (parsedTeamQuery != null) {
            (if (queryNum != null) parsedTeamQuery.base else trimmedTeamQuery).lowercase(Locale.ROOT)
        } else {
            ""
        }
        val queryTokens = if (hasTeamQuery) {
            searchPhraseLower.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        } else {
            emptyList()
        }

        val dateExact = query.date
        val dateFrom = query.dateFrom
        val dateTo = query.dateTo
        val radiusKm = query.radiusKm

        val filteredResults = ArrayList<Match>(matches.size)

        for (sample in matches) {
            var dist = sample.distanceKm
            val venueLat = sample.venue?.latitude
            val venueLng = sample.venue?.longitude

            if (validLat != null && validLng != null && venueLat != null && venueLng != null) {
                dist = calculateDistanceKm(
                    validLat,
                    validLng,
                    venueLat,
                    venueLng,
                )
            }

            val kickoffDate = sample.kickoffDate

            // Exact date filter
            if (!dateExact.isNullOrEmpty() && kickoffDate != dateExact) {
                continue
            }

            // Date range start filter
            if (!dateFrom.isNullOrEmpty() && (kickoffDate.isNullOrEmpty() || kickoffDate < dateFrom)) {
                continue
            }

            // Date range end filter
            if (!dateTo.isNullOrEmpty() && (kickoffDate.isNullOrEmpty() || kickoffDate > dateTo)) {
                continue
            }

            // Upcoming & no-result 2-hour cutoff filter
            if (query.onlyUpcoming && cutoff != null && !isMatchUpcoming(sample, cutoff)) {
                continue
            }

            // Multi-league filter
            if (leagueIdSet.isNotEmpty() && sample.leagueId !in leagueIdSet) {
                continue
            }

            // Gender filter (case-insensitive)
            if (genderLowerSet.isNotEmpty()) {
                val geschlecht = sample.league?.geschlecht?.lowercase(Locale.ROOT)
                if (geschlecht == null || geschlecht !in genderLowerSet) {
                    continue
                }
            }

            // Age class filter
            if (ageClassSet.isNotEmpty()) {
                val akName = sample.league?.akName
                if (akName == null || akName !in ageClassSet) {
                    continue
                }
            }

            // Skill level filter
            if (skillLevelSet.isNotEmpty()) {
                val skName = sample.league?.skName
                if (skName == null || skName !in skillLevelSet) {
                    continue
                }
            }

            // Multi-team ID filter (e.g. "Meine Teams" radar quick-filter)
            if (hasTeamIds &&
                sample.homeTeam.id !in validTeamIds &&
                sample.guestTeam.id !in validTeamIds
            ) {
                continue
            }

            // Team text query filter (supports multi-token queries like "MTV Stuttgart U12" & reserve disambiguation)
            if (hasTeamQuery) {
                val isHomeValid = isTeamNumberMatch(
                    teamName = sample.homeTeam.name,
                    shortName = sample.homeTeam.shortName,
                    queryNum = queryNum,
                    rawQuery = trimmedTeamQuery,
                )
                val isGuestValid = isTeamNumberMatch(
                    teamName = sample.guestTeam.name,
                    shortName = sample.guestTeam.shortName,
                    queryNum = queryNum,
                    rawQuery = trimmedTeamQuery,
                )

                val homeNameLower = sample.homeTeam.name.lowercase(Locale.ROOT)
                val homeShortLower = sample.homeTeam.shortName?.lowercase(Locale.ROOT)
                val guestNameLower = sample.guestTeam.name.lowercase(Locale.ROOT)
                val guestShortLower = sample.guestTeam.shortName?.lowercase(Locale.ROOT)

                val homePhraseMatches = isHomeValid && (
                    homeNameLower.contains(searchPhraseLower) ||
                        (homeShortLower?.contains(searchPhraseLower) == true)
                    )
                val guestPhraseMatches = isGuestValid && (
                    guestNameLower.contains(searchPhraseLower) ||
                        (guestShortLower?.contains(searchPhraseLower) == true)
                    )

                val leagueAkLower = sample.league?.akName?.lowercase(Locale.ROOT)
                val leagueGenderLower = sample.league?.geschlecht?.lowercase(Locale.ROOT)

                val multiTokenMatches = queryTokens.size > 1 && queryTokens.all { tok ->
                    val homeMatches = isHomeValid && (
                        homeNameLower.contains(tok) || (homeShortLower?.contains(tok) == true)
                        )
                    val guestMatches = isGuestValid && (
                        guestNameLower.contains(tok) || (guestShortLower?.contains(tok) == true)
                        )
                    val leagueMatches = (leagueAkLower?.contains(tok) == true) ||
                        (leagueGenderLower?.contains(tok) == true)
                    homeMatches || guestMatches || leagueMatches
                }

                if (!homePhraseMatches && !guestPhraseMatches && !multiTokenMatches) {
                    continue
                }
            }

            // Radius filter (bypassed when searching globally by team or followed teams)
            if (!hasGlobalTeamFilter && dist != null && radiusKm != null && dist > radiusKm) {
                continue
            }

            filteredResults.add(sample.copy(distanceKm = dist))
        }

        return sortMatches(
            matches = filteredResults,
            hasTeamQuery = hasGlobalTeamFilter,
        )
    }
}
