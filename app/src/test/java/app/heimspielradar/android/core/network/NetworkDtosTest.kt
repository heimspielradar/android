package app.heimspielradar.android.core.network

import app.heimspielradar.android.core.domain.model.TopMatchMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkDtosTest {

    private val json = NetworkModule.provideJson()

    @Test
    fun `deserializes MatchDto with algorithm featuredMeta and maps to domain`() {
        val payload = """
            {
              "id": 901234,
              "leagueId": 42,
              "league": {
                "id": 42,
                "dbbId": 45678,
                "name": "Regionalliga Südwest Herren",
                "seasonId": 2025,
                "seasonName": "2025/26",
                "verbandName": "RLSW",
                "skName": "Regionalliga",
                "akName": "Senioren",
                "geschlecht": "männlich"
              },
              "matchDay": 14,
              "matchNo": 88,
              "kickoffDate": "2026-03-14",
              "kickoffTime": "19:30",
              "homeTeam": {
                "id": 101,
                "dbbId": 7001,
                "name": "TSV Wieblingen",
                "shortName": "Wieblingen",
                "clubId": 500,
                "primaryVenueId": 300,
                "isWithdrawn": false
              },
              "guestTeam": {
                "id": 102,
                "dbbId": 7002,
                "name": "USC Heidelberg 2",
                "shortName": "USC HD 2",
                "clubId": 501,
                "primaryVenueId": null,
                "isWithdrawn": false
              },
              "venue": {
                "id": 300,
                "name": "Sporthalle Wieblingen",
                "street": "Mannheimer Str. 259",
                "postalCode": "69123",
                "city": "Heidelberg",
                "latitude": 49.4231,
                "longitude": 8.6472,
                "kioskDescription": "Kaffee & Brezeln"
              },
              "result": "78:74",
              "confirmed": true,
              "isFeatured": true,
              "featuredUntil": "2026-03-15T00:00:00Z",
              "featuredReason": "Topspiel: Platz 1 gegen Platz 2",
              "featuredMeta": {
                "type": "algorithm",
                "score": 92,
                "factors": [
                  {
                    "name": "Spitzenspiel",
                    "points": 40,
                    "description": "Erster gegen Zweiter"
                  },
                  {
                    "name": "Derby",
                    "points": 25,
                    "description": "Nur 4,2 km entfernt"
                  }
                ],
                "distanceKm": 4.2,
                "homeRank": 1,
                "guestRank": 2,
                "totalTeams": 12,
                "unexpectedFutureField": "ignored"
              },
              "distanceKm": 3.7,
              "isWithdrawn": false,
              "isCancelled": false,
              "unknownTopLevelField": 123
            }
        """.trimIndent()

        val dto = json.decodeFromString<MatchDto>(payload)
        val match = dto.toDomain()

        assertEquals(901234, match.id)
        assertEquals(42, match.leagueId)
        assertEquals("Regionalliga Südwest Herren", match.league?.name)
        assertEquals(14, match.matchDay)
        assertEquals(88, match.matchNo)
        assertEquals("2026-03-14", match.kickoffDate)
        assertEquals("19:30", match.kickoffTime)
        assertEquals("TSV Wieblingen", match.homeTeam.name)
        assertEquals("USC Heidelberg 2", match.guestTeam.name)
        assertEquals("Sporthalle Wieblingen", match.venue?.name)
        assertEquals(49.4231, match.venue?.latitude ?: 0.0, 0.0001)
        assertEquals("78:74", match.result)
        assertTrue(match.confirmed)
        assertTrue(match.isFeatured)
        assertEquals(3.7, match.distanceKm ?: 0.0, 0.0001)

        val meta = match.featuredMeta as? TopMatchMeta.Algorithm
        assertNotNull(meta)
        assertEquals(92, meta!!.score)
        assertEquals(2, meta.factors.size)
        assertEquals("Spitzenspiel", meta.factors[0].name)
        assertEquals(40, meta.factors[0].points)
        assertEquals(4.2, meta.distanceKm ?: 0.0, 0.0001)
        assertEquals(1, meta.homeRank)
        assertEquals(2, meta.guestRank)
        assertEquals(12, meta.totalTeams)
    }

    @Test
    fun `deserializes MatchDto with admin featuredMeta and maps to TopMatchMeta Admin`() {
        val payload = """
            {
              "id": 555,
              "leagueId": 10,
              "homeTeam": { "id": 1, "name": "Team A" },
              "guestTeam": { "id": 2, "name": "Team B" },
              "isFeatured": true,
              "featuredMeta": {
                "type": "admin",
                "pickedBy": "editor"
              }
            }
        """.trimIndent()

        val match = json.decodeFromString<MatchDto>(payload).toDomain()

        assertTrue(match.isFeatured)
        assertEquals(TopMatchMeta.Admin, match.featuredMeta)
    }

    @Test
    fun `handles null and missing optional fields in MatchDto without crashing`() {
        val payload = """
            {
              "id": 777,
              "leagueId": 12,
              "league": null,
              "matchDay": null,
              "kickoffDate": null,
              "kickoffTime": null,
              "homeTeam": { "id": 10, "name": "Heim" },
              "guestTeam": { "id": 20, "name": "Gast" },
              "venue": {
                "id": 99,
                "name": "Halle Nord",
                "street": null,
                "postalCode": null,
                "city": null,
                "latitude": null,
                "longitude": null
              },
              "result": null,
              "confirmed": null,
              "featuredMeta": { "type": "unknown_future_variant" }
            }
        """.trimIndent()

        val match = json.decodeFromString<MatchDto>(payload).toDomain()

        assertEquals(777, match.id)
        assertNull(match.league)
        assertEquals(0, match.matchDay)
        assertNull(match.kickoffDate)
        assertNull(match.kickoffTime)
        assertNotNull(match.venue)
        assertEquals("", match.venue?.street)
        assertEquals("", match.venue?.postalCode)
        assertEquals("", match.venue?.city)
        assertNull(match.venue?.latitude)
        assertFalse(match.confirmed)
        assertNull(match.featuredMeta)
    }

    @Test
    fun `deserializes TeamSuggestionDto and maps to domain`() {
        val payload = """
            {
              "id": 321,
              "name": "SG Mannheim",
              "shortName": "SG MA",
              "clubId": 45,
              "akName": "Senioren",
              "geschlecht": "männlich",
              "matchCount": 18
            }
        """.trimIndent()

        val suggestion = json.decodeFromString<TeamSuggestionDto>(payload).toDomain()

        assertEquals(321, suggestion.id)
        assertEquals("SG Mannheim", suggestion.name)
        assertEquals("SG MA", suggestion.shortName)
        assertEquals(45, suggestion.clubId)
        assertEquals("Senioren", suggestion.akName)
        assertEquals("männlich", suggestion.geschlecht)
        assertEquals(18, suggestion.matchCount)
    }

    @Test
    fun `deserializes LeagueDto and maps to domain`() {
        val payload = """
            {
              "id": 9,
              "dbbId": 12345,
              "name": "Oberliga Baden-Württemberg",
              "seasonId": 2025,
              "seasonName": "2025/26",
              "verbandName": "BBW",
              "skName": "Oberliga",
              "akName": "U18",
              "geschlecht": "weiblich"
            }
        """.trimIndent()

        val league = json.decodeFromString<LeagueDto>(payload).toDomain()

        assertEquals(9, league.id)
        assertEquals(12345, league.dbbId)
        assertEquals("Oberliga Baden-Württemberg", league.name)
        assertEquals("BBW", league.verbandName)
        assertEquals("U18", league.akName)
        assertEquals("weiblich", league.geschlecht)
    }

    @Test
    fun `deserializes HealthDto and maps to HealthStatus`() {
        val payload = """
            {
              "status": "ok",
              "timestamp": "2026-03-14T12:00:00.000Z",
              "lastSyncedAt": "2026-03-14T11:45:00.000Z",
              "version": "1.4.2",
              "commitSha": "abc1234",
              "uptimeSeconds": 86400,
              "builtAt": "2026-03-10T09:00:00.000Z"
            }
        """.trimIndent()

        val health = json.decodeFromString<HealthDto>(payload).toDomain()

        assertEquals("ok", health.status)
        assertEquals("2026-03-14T11:45:00.000Z", health.lastSyncedAt)
        assertEquals("1.4.2", health.version)
    }

    @Test
    fun `deserializes PhotonResponseDto and maps coordinates and labels to GeoPoints`() {
        val payload = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "Point",
                    "coordinates": [8.6724, 49.3988]
                  },
                  "properties": {
                    "name": "Wieblingen",
                    "city": "Heidelberg",
                    "postcode": "69123",
                    "state": "Baden-Württemberg",
                    "country": "Deutschland"
                  }
                },
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "Point",
                    "coordinates": [8.4660, 49.4875]
                  },
                  "properties": {
                    "name": "Mannheim",
                    "city": "Mannheim",
                    "postcode": "68159"
                  }
                },
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "Point",
                    "coordinates": [8.5]
                  },
                  "properties": {
                    "name": "InvalidCoords"
                  }
                }
              ]
            }
        """.trimIndent()

        val points = json.decodeFromString<PhotonResponseDto>(payload).toDomain()

        assertEquals(2, points.size)

        assertEquals(49.3988, points[0].latitude, 0.0001)
        assertEquals(8.6724, points[0].longitude, 0.0001)
        assertEquals("69123 Wieblingen (Heidelberg)", points[0].label)

        assertEquals(49.4875, points[1].latitude, 0.0001)
        assertEquals(8.4660, points[1].longitude, 0.0001)
        assertEquals("68159 Mannheim", points[1].label)
    }
}
