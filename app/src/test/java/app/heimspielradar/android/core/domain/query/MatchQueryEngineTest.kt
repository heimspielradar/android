package app.heimspielradar.android.core.domain.query

import app.heimspielradar.android.core.domain.model.DatePreset
import app.heimspielradar.android.core.domain.model.League
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.NearbyMatchesQuery
import app.heimspielradar.android.core.domain.model.Team
import app.heimspielradar.android.core.domain.model.Venue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class MatchQueryEngineTest {

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun testMatch(
        id: Int = 1,
        leagueId: Int = 100,
        league: League? = League(
            id = leagueId,
            name = "Regionalliga",
            skName = "Regionalliga",
            akName = "Senioren",
            geschlecht = "männlich",
        ),
        kickoffDate: String? = "2026-03-14",
        kickoffTime: String? = "18:00",
        homeTeam: Team = Team(id = 10, name = "VfL Kirchheim", shortName = "KIR"),
        guestTeam: Team = Team(id = 20, name = "MTV Stuttgart", shortName = "MTV"),
        venue: Venue? = Venue(
            id = 1,
            name = "Sporthalle Stadtmitte",
            city = "Kirchheim",
            latitude = 48.6485,
            longitude = 9.4516,
        ),
        result: String? = null,
        isFeatured: Boolean = false,
        distanceKm: Double? = null,
    ): Match = Match(
        id = id,
        leagueId = leagueId,
        league = league,
        kickoffDate = kickoffDate,
        kickoffTime = kickoffTime,
        homeTeam = homeTeam,
        guestTeam = guestTeam,
        venue = venue,
        result = result,
        isFeatured = isFeatured,
        distanceKm = distanceKm,
    )

    // -------------------------------------------------------------------------
    // 1. Europe/Berlin 2-hour cutoff & isMatchUpcoming
    // -------------------------------------------------------------------------

    @Test
    fun `getUpcomingCutoffBerlin uses CET (UTC+1) in winter`() {
        // 2026-01-15T15:30:00Z -> 16:30 CET -> minus 2h = 14:30 CET
        val now = Instant.parse("2026-01-15T15:30:00Z")
        val cutoff = MatchQueryEngine.getUpcomingCutoffBerlin(now)

        assertEquals("2026-01-15", cutoff.cutoffDateStr)
        assertEquals("14:30", cutoff.cutoffTimeStr)
    }

    @Test
    fun `getUpcomingCutoffBerlin uses CEST (UTC+2) in summer`() {
        // 2026-07-15T15:30:00Z -> 17:30 CEST -> minus 2h = 15:30 CEST
        val now = Instant.parse("2026-07-15T15:30:00Z")
        val cutoff = MatchQueryEngine.getUpcomingCutoffBerlin(now)

        assertEquals("2026-07-15", cutoff.cutoffDateStr)
        assertEquals("15:30", cutoff.cutoffTimeStr)
    }

    @Test
    fun `getUpcomingCutoffBerlin crosses midnight into previous Berlin day`() {
        // 2026-01-15T00:30:00Z -> 01:30 CET -> minus 2h = 2026-01-14 23:30 CET
        val now = Instant.parse("2026-01-15T00:30:00Z")
        val cutoff = MatchQueryEngine.getUpcomingCutoffBerlin(now)

        assertEquals("2026-01-14", cutoff.cutoffDateStr)
        assertEquals("23:30", cutoff.cutoffTimeStr)
    }

    @Test
    fun `isMatchUpcoming rejects completed matches with non-blank result`() {
        val cutoff = UpcomingCutoff("2026-03-14", "16:00")
        val finished = testMatch(kickoffDate = "2026-03-15", kickoffTime = "18:00", result = "82:75")
        val blankResult = testMatch(kickoffDate = "2026-03-15", kickoffTime = "18:00", result = "   ")

        assertFalse(MatchQueryEngine.isMatchUpcoming(finished, cutoff))
        assertTrue(MatchQueryEngine.isMatchUpcoming(blankResult, cutoff))
    }

    @Test
    fun `isMatchUpcoming rejects matches without kickoffDate`() {
        val cutoff = UpcomingCutoff("2026-03-14", "16:00")
        assertFalse(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = null), cutoff))
        assertFalse(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = ""), cutoff))
    }

    @Test
    fun `isMatchUpcoming treats 00-00 and missing kickoffTime on cutoff date as upcoming`() {
        val cutoff = UpcomingCutoff("2026-03-14", "16:00")

        assertTrue(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = "2026-03-14", kickoffTime = "00:00"), cutoff))
        assertTrue(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = "2026-03-14", kickoffTime = null), cutoff))
        assertTrue(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = "2026-03-14", kickoffTime = "  "), cutoff))
    }

    @Test
    fun `isMatchUpcoming compares kickoffDate and kickoffTime strictly against cutoff`() {
        val cutoff = UpcomingCutoff("2026-03-14", "16:00")

        assertTrue(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = "2026-03-15", kickoffTime = "10:00"), cutoff))
        assertFalse(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = "2026-03-13", kickoffTime = "20:00"), cutoff))
        assertTrue(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = "2026-03-14", kickoffTime = "16:01"), cutoff))
        assertFalse(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = "2026-03-14", kickoffTime = "16:00"), cutoff))
        assertFalse(MatchQueryEngine.isMatchUpcoming(testMatch(kickoffDate = "2026-03-14", kickoffTime = "15:59"), cutoff))
    }

    // -------------------------------------------------------------------------
    // 2. Haversine distance rounding to 0.1 km
    // -------------------------------------------------------------------------

    @Test
    fun `calculateDistanceKm returns 0 for identical coordinates`() {
        assertEquals(0.0, MatchQueryEngine.calculateDistanceKm(48.7758, 9.1829, 48.7758, 9.1829), 0.0)
    }

    @Test
    fun `calculateDistanceKm computes Stuttgart to Kirchheim rounded to 1 decimal place`() {
        // Stuttgart (48.7758, 9.1829) -> Kirchheim unter Teck (48.6485, 9.4516) ~= 24.3 km
        val dist = MatchQueryEngine.calculateDistanceKm(48.7758, 9.1829, 48.6485, 9.4516)
        assertEquals(24.3, dist, 0.0)
    }

    @Test
    fun `calculateDistanceKm computes Berlin to Munich rounded to 1 decimal place`() {
        // Berlin (52.5200, 13.4050) -> Munich (48.1351, 11.5820) ~= 504.4 km
        val dist = MatchQueryEngine.calculateDistanceKm(52.5200, 13.4050, 48.1351, 11.5820)
        assertEquals(504.4, dist, 0.0)
    }

    // -------------------------------------------------------------------------
    // 3. Reserve-team disambiguation
    // -------------------------------------------------------------------------

    @Test
    fun `isTeamNumberMatch excludes reserve teams when querying first team base name`() {
        assertTrue(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim", "KIR", null, "VfL Kirchheim"))
        assertFalse(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim 2", "KIR2", null, "VfL Kirchheim"))
        assertFalse(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim (2)", "KIR2", null, "VfL Kirchheim"))
    }

    @Test
    fun `isTeamNumberMatch matches exact reserve team number when query includes number`() {
        assertFalse(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim", "KIR", 2, "VfL Kirchheim 2"))
        assertTrue(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim 2", "KIR2", 2, "VfL Kirchheim 2"))
        assertTrue(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim (2)", "KIR2", 2, "VfL Kirchheim 2"))
        assertFalse(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim 3", "KIR3", 2, "VfL Kirchheim 2"))
    }

    @Test
    fun `isTeamNumberMatch allows reserve team when query is only partial city prefix`() {
        // Query "Kirchheim" does not contain full base "vfl kirchheim", so reserve teams remain eligible
        assertTrue(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim 2", "KIR2", null, "Kirchheim"))
    }

    @Test
    fun `isTeamNumberMatch excludes reserve team when query matches its shortName`() {
        assertFalse(MatchQueryEngine.isTeamNumberMatch("VfL Kirchheim 2", "KIR", null, "KIR"))
    }

    // -------------------------------------------------------------------------
    // 4. Chronological & featured/distance sorting
    // -------------------------------------------------------------------------

    @Test
    fun `compareMatchesChronologically orders date asc, time asc with 00-00 and nulls last, then id asc`() {
        val m1 = testMatch(id = 10, kickoffDate = "2026-03-14", kickoffTime = "14:00")
        val m2 = testMatch(id = 2, kickoffDate = "2026-03-14", kickoffTime = "18:00")
        val m3 = testMatch(id = 5, kickoffDate = "2026-03-14", kickoffTime = "18:00")
        val m4 = testMatch(id = 1, kickoffDate = "2026-03-14", kickoffTime = "00:00")
        val m5 = testMatch(id = 3, kickoffDate = "2026-03-14", kickoffTime = null)
        val m6 = testMatch(id = 4, kickoffDate = "2026-03-15", kickoffTime = "10:00")
        val m7 = testMatch(id = 6, kickoffDate = null, kickoffTime = "10:00")

        val sorted = listOf(m7, m6, m5, m4, m3, m2, m1).sortedWith(MatchQueryEngine::compareMatchesChronologically)

        assertEquals(listOf(10, 2, 5, 1, 3, 4, 6), sorted.map { it.id })
    }

    @Test
    fun `sortMatches puts featured first then distance asc then chronological when no teamQuery`() {
        val featuredFar = testMatch(id = 1, isFeatured = true, distanceKm = 40.0, kickoffDate = "2026-03-15", kickoffTime = "20:00")
        val nearLater = testMatch(id = 2, isFeatured = false, distanceKm = 5.0, kickoffDate = "2026-03-15", kickoffTime = "18:00")
        val nearEarlier = testMatch(id = 3, isFeatured = false, distanceKm = 5.0, kickoffDate = "2026-03-14", kickoffTime = "18:00")
        val missingDist = testMatch(id = 4, isFeatured = false, distanceKm = null, kickoffDate = "2026-03-14", kickoffTime = "12:00")

        val sorted = MatchQueryEngine.sortMatches(
            listOf(missingDist, nearLater, featuredFar, nearEarlier),
            hasTeamQuery = false,
        )

        assertEquals(listOf(1, 3, 2, 4), sorted.map { it.id })
    }

    @Test
    fun `sortMatches puts featured first then chronological ignoring distance when hasTeamQuery is true`() {
        val featuredLate = testMatch(id = 1, isFeatured = true, distanceKm = 99.0, kickoffDate = "2026-03-20", kickoffTime = "20:00")
        val farEarly = testMatch(id = 2, isFeatured = false, distanceKm = 150.0, kickoffDate = "2026-03-14", kickoffTime = "12:00")
        val nearLate = testMatch(id = 3, isFeatured = false, distanceKm = 1.0, kickoffDate = "2026-03-16", kickoffTime = "18:00")

        val sorted = MatchQueryEngine.sortMatches(
            listOf(nearLate, farEarly, featuredLate),
            hasTeamQuery = true,
        )

        assertEquals(listOf(1, 2, 3), sorted.map { it.id })
    }

    // -------------------------------------------------------------------------
    // 5. resolveDatePreset
    // -------------------------------------------------------------------------

    @Test
    fun `resolveDatePreset handles TODAY, TOMORROW, ALL, CUSTOM`() {
        val wednesday = LocalDate.of(2026, 3, 11) // Wednesday

        assertEquals("2026-03-11" to "2026-03-11", MatchQueryEngine.resolveDatePreset(DatePreset.TODAY, wednesday))
        assertEquals("2026-03-12" to "2026-03-12", MatchQueryEngine.resolveDatePreset(DatePreset.TOMORROW, wednesday))
        assertEquals(null to null, MatchQueryEngine.resolveDatePreset(DatePreset.ALL, wednesday))
        assertEquals(null to null, MatchQueryEngine.resolveDatePreset(DatePreset.CUSTOM, wednesday))
    }

    @Test
    fun `resolveDatePreset handles WEEKEND and NEXT_WEEKEND on weekday vs Saturday vs Sunday`() {
        // Wednesday 2026-03-11 -> upcoming weekend is Sat 2026-03-14 .. Sun 2026-03-15
        val wednesday = LocalDate.of(2026, 3, 11)
        assertEquals("2026-03-14" to "2026-03-15", MatchQueryEngine.resolveDatePreset(DatePreset.WEEKEND, wednesday))
        assertEquals("2026-03-21" to "2026-03-22", MatchQueryEngine.resolveDatePreset(DatePreset.NEXT_WEEKEND, wednesday))

        // Saturday 2026-03-14 -> current weekend is Sat 2026-03-14 .. Sun 2026-03-15
        val saturday = LocalDate.of(2026, 3, 14)
        assertEquals("2026-03-14" to "2026-03-15", MatchQueryEngine.resolveDatePreset(DatePreset.WEEKEND, saturday))
        assertEquals("2026-03-21" to "2026-03-22", MatchQueryEngine.resolveDatePreset(DatePreset.NEXT_WEEKEND, saturday))

        // Sunday 2026-03-15 -> current weekend is still Sat 2026-03-14 .. Sun 2026-03-15
        val sunday = LocalDate.of(2026, 3, 15)
        assertEquals("2026-03-14" to "2026-03-15", MatchQueryEngine.resolveDatePreset(DatePreset.WEEKEND, sunday))
        assertEquals("2026-03-21" to "2026-03-22", MatchQueryEngine.resolveDatePreset(DatePreset.NEXT_WEEKEND, sunday))
    }

    // -------------------------------------------------------------------------
    // 6. evaluateMatchesQuery
    // -------------------------------------------------------------------------

    @Test
    fun `evaluateMatchesQuery recomputes distanceKm and filters by radiusKm`() {
        val now = Instant.parse("2026-03-14T10:00:00Z")
        // User in Stuttgart (48.7758, 9.1829)
        val kirchheimMatch = testMatch(
            id = 1,
            venue = Venue(id = 1, name = "Kirchheim", latitude = 48.6485, longitude = 9.4516), // ~24.3 km
        )
        val munichMatch = testMatch(
            id = 2,
            venue = Venue(id = 2, name = "Munich", latitude = 48.1351, longitude = 11.5820), // ~190.5 km
        )

        val result = MatchQueryEngine.evaluateMatchesQuery(
            matches = listOf(munichMatch, kirchheimMatch),
            query = NearbyMatchesQuery(
                lat = 48.7758,
                lng = 9.1829,
                radiusKm = 30.0,
                onlyUpcoming = true,
            ),
            now = now,
        )

        assertEquals(1, result.size)
        assertEquals(1, result[0].id)
        assertEquals(24.3, result[0].distanceKm!!, 0.0)
    }

    @Test
    fun `evaluateMatchesQuery bypasses radius and sorts chronologically when teamQuery or teamIds is active`() {
        val now = Instant.parse("2026-03-14T10:00:00Z")
        val farEarlier = testMatch(
            id = 1,
            kickoffDate = "2026-03-14",
            kickoffTime = "14:00",
            homeTeam = Team(id = 77, name = "VfL Kirchheim"),
            venue = Venue(id = 1, name = "Munich", latitude = 48.1351, longitude = 11.5820), // ~190.5 km
        )
        val nearLater = testMatch(
            id = 2,
            kickoffDate = "2026-03-15",
            kickoffTime = "18:00",
            homeTeam = Team(id = 77, name = "VfL Kirchheim"),
            venue = Venue(id = 2, name = "Stuttgart", latitude = 48.7758, longitude = 9.1829), // 0 km
        )
        val reserveTeam = testMatch(
            id = 3,
            kickoffDate = "2026-03-14",
            kickoffTime = "16:00",
            homeTeam = Team(id = 78, name = "VfL Kirchheim 2"),
            venue = Venue(id = 3, name = "Stuttgart", latitude = 48.7758, longitude = 9.1829),
        )

        // By teamQuery
        val byQuery = MatchQueryEngine.evaluateMatchesQuery(
            matches = listOf(nearLater, reserveTeam, farEarlier),
            query = NearbyMatchesQuery(
                lat = 48.7758,
                lng = 9.1829,
                radiusKm = 10.0,
                teamQuery = "VfL Kirchheim",
                onlyUpcoming = true,
            ),
            now = now,
        )
        assertEquals(listOf(1, 2), byQuery.map { it.id })

        // By teamIds
        val byTeamIds = MatchQueryEngine.evaluateMatchesQuery(
            matches = listOf(nearLater, reserveTeam, farEarlier),
            query = NearbyMatchesQuery(
                lat = 48.7758,
                lng = 9.1829,
                radiusKm = 10.0,
                teamIds = listOf(77),
                onlyUpcoming = true,
            ),
            now = now,
        )
        assertEquals(listOf(1, 2), byTeamIds.map { it.id })
    }

    @Test
    fun `evaluateMatchesQuery supports multi-token teamQuery matching team plus league akName`() {
        val now = Instant.parse("2026-03-14T10:00:00Z")
        val u12Match = testMatch(
            id = 1,
            league = League(id = 1, name = "U12", akName = "U12", geschlecht = "männlich"),
            homeTeam = Team(id = 10, name = "MTV Stuttgart"),
        )
        val seniorenMatch = testMatch(
            id = 2,
            league = League(id = 2, name = "Senioren", akName = "Senioren", geschlecht = "männlich"),
            homeTeam = Team(id = 11, name = "MTV Stuttgart"),
        )

        val result = MatchQueryEngine.evaluateMatchesQuery(
            matches = listOf(u12Match, seniorenMatch),
            query = NearbyMatchesQuery(teamQuery = "MTV Stuttgart U12", onlyUpcoming = true),
            now = now,
        )

        assertEquals(listOf(1), result.map { it.id })
    }

    @Test
    fun `evaluateMatchesQuery combines date range, leagueIds, genders, ageClasses, skillLevels, and onlyUpcoming`() {
        val now = Instant.parse("2026-03-14T17:00:00Z") // 18:00 CET -> cutoff 16:00 CET
        val matching = testMatch(
            id = 1,
            leagueId = 10,
            league = League(id = 10, name = "Oberliga Damen", skName = "Oberliga", akName = "Senioren", geschlecht = "weiblich"),
            kickoffDate = "2026-03-14",
            kickoffTime = "17:00",
        )
        val wrongLeague = matching.copy(id = 2, leagueId = 99)
        val wrongGender = matching.copy(id = 3, league = matching.league!!.copy(geschlecht = "männlich"))
        val wrongAge = matching.copy(id = 4, league = matching.league!!.copy(akName = "U18"))
        val wrongSkill = matching.copy(id = 5, league = matching.league!!.copy(skName = "Bezirksliga"))
        val pastMatch = matching.copy(id = 6, kickoffTime = "15:00")
        val outOfDateRange = matching.copy(id = 7, kickoffDate = "2026-03-16")
        val finishedMatch = matching.copy(id = 8, result = "70:65")

        val result = MatchQueryEngine.evaluateMatchesQuery(
            matches = listOf(matching, wrongLeague, wrongGender, wrongAge, wrongSkill, pastMatch, outOfDateRange, finishedMatch),
            query = NearbyMatchesQuery(
                dateFrom = "2026-03-14",
                dateTo = "2026-03-15",
                leagueIds = listOf(10, 20),
                genders = listOf("WEIBLICH"), // case-insensitive
                ageClasses = listOf("Senioren"),
                skillLevels = listOf("Oberliga"),
                onlyUpcoming = true,
            ),
            now = now,
        )

        assertEquals(listOf(1), result.map { it.id })
    }

    @Test
    fun `evaluateMatchesQuery preserves existing distanceKm when spatial coords are absent`() {
        val now = Instant.parse("2026-03-14T10:00:00Z")
        val match = testMatch(id = 1, distanceKm = 12.5)

        val result = MatchQueryEngine.evaluateMatchesQuery(
            matches = listOf(match),
            query = NearbyMatchesQuery(onlyUpcoming = true),
            now = now,
        )

        assertEquals(1, result.size)
        assertEquals(12.5, result[0].distanceKm!!, 0.0)
        assertNull(
            MatchQueryEngine.evaluateMatchesQuery(
                matches = listOf(testMatch(id = 2, distanceKm = null)),
                query = NearbyMatchesQuery(onlyUpcoming = true),
                now = now,
            )[0].distanceKm,
        )
    }
}
