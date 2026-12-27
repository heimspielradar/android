package app.heimspielradar.android.core.database

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterpoolPolicyTest {

    private val baseTimeMs = 1_700_000_000_000L

    private val stuttgartMeta = CacheMetaEntity(
        key = CacheMetaEntity.MASTERPOOL_KEY,
        centerLat = 48.7758,
        centerLng = 9.1829,
        radiusKm = MasterpoolPolicy.MASTERPOOL_RADIUS_KM,
        dateFrom = "2026-03-01",
        dateTo = "2026-03-29",
        fetchedAtEpochMs = baseTimeMs,
        matchCount = 42,
    )

    private val validRequest = MasterpoolRequest(
        lat = 48.7758,
        lng = 9.1829,
        radiusKm = 30.0,
        dateFrom = "2026-03-05",
        dateTo = "2026-03-10",
    )

    @Test
    fun `missing meta requires refetch`() {
        val reason = MasterpoolPolicy.evaluateRefetchReason(
            meta = null,
            request = validRequest,
            nowEpochMs = baseTimeMs,
        )

        assertEquals(RefetchReason.MISSING_META, reason)
        assertTrue(MasterpoolPolicy.shouldRefetch(null, validRequest, baseTimeMs))
    }

    @Test
    fun `fresh cache within location radius and date window does not refetch`() {
        val nowMs = baseTimeMs + 15L * 60L * 1000L // 15 min later
        val reason = MasterpoolPolicy.evaluateRefetchReason(
            meta = stuttgartMeta,
            request = validRequest,
            nowEpochMs = nowMs,
        )

        assertNull(reason)
        assertFalse(MasterpoolPolicy.shouldRefetch(stuttgartMeta, validRequest, nowMs))
    }

    @Test
    fun `cache at exact 30 minute boundary is still valid`() {
        val atBoundaryMs = baseTimeMs + MasterpoolPolicy.CACHE_TTL_MS

        assertFalse(MasterpoolPolicy.shouldRefetch(stuttgartMeta, validRequest, atBoundaryMs))
    }

    @Test
    fun `cache older than 30 minutes requires refetch`() {
        val staleMs = baseTimeMs + MasterpoolPolicy.CACHE_TTL_MS + 1L

        val reason = MasterpoolPolicy.evaluateRefetchReason(
            meta = stuttgartMeta,
            request = validRequest,
            nowEpochMs = staleMs,
        )

        assertEquals(RefetchReason.STALE_CACHE, reason)
        assertTrue(MasterpoolPolicy.shouldRefetch(stuttgartMeta, validRequest, staleMs))
    }

    @Test
    fun `small location shift within 5 km does not refetch`() {
        // ~2.2 km north of Stuttgart center
        val nearbyRequest = validRequest.copy(lat = 48.7958, lng = 9.1829)

        assertFalse(MasterpoolPolicy.shouldRefetch(stuttgartMeta, nearbyRequest, baseTimeMs))
    }

    @Test
    fun `location shift over 5 km requires refetch`() {
        // Esslingen (~11 km away)
        val movedRequest = validRequest.copy(lat = 48.7428, lng = 9.3071)

        val reason = MasterpoolPolicy.evaluateRefetchReason(
            meta = stuttgartMeta,
            request = movedRequest,
            nowEpochMs = baseTimeMs,
        )

        assertEquals(RefetchReason.LOCATION_MOVED, reason)
        assertTrue(MasterpoolPolicy.shouldRefetch(stuttgartMeta, movedRequest, baseTimeMs))
    }

    @Test
    fun `requested radius equal to cached radius does not refetch`() {
        val exactRadiusRequest = validRequest.copy(radiusKm = 50.0)

        assertFalse(MasterpoolPolicy.shouldRefetch(stuttgartMeta, exactRadiusRequest, baseTimeMs))
    }

    @Test
    fun `requested radius larger than cached radius requires refetch`() {
        val largerRadiusRequest = validRequest.copy(radiusKm = 75.0)

        val reason = MasterpoolPolicy.evaluateRefetchReason(
            meta = stuttgartMeta,
            request = largerRadiusRequest,
            nowEpochMs = baseTimeMs,
        )

        assertEquals(RefetchReason.RADIUS_EXCEEDED, reason)
        assertTrue(MasterpoolPolicy.shouldRefetch(stuttgartMeta, largerRadiusRequest, baseTimeMs))
    }

    @Test
    fun `dateFrom before cached window requires refetch`() {
        val earlierRequest = validRequest.copy(dateFrom = "2026-02-28", dateTo = "2026-03-10")

        val reason = MasterpoolPolicy.evaluateRefetchReason(
            meta = stuttgartMeta,
            request = earlierRequest,
            nowEpochMs = baseTimeMs,
        )

        assertEquals(RefetchReason.DATE_RANGE_OUTSIDE_CACHE, reason)
        assertTrue(MasterpoolPolicy.shouldRefetch(stuttgartMeta, earlierRequest, baseTimeMs))
    }

    @Test
    fun `dateTo after cached window requires refetch`() {
        val laterRequest = validRequest.copy(dateFrom = "2026-03-10", dateTo = "2026-03-30")

        val reason = MasterpoolPolicy.evaluateRefetchReason(
            meta = stuttgartMeta,
            request = laterRequest,
            nowEpochMs = baseTimeMs,
        )

        assertEquals(RefetchReason.DATE_RANGE_OUTSIDE_CACHE, reason)
        assertTrue(MasterpoolPolicy.shouldRefetch(stuttgartMeta, laterRequest, baseTimeMs))
    }

    @Test
    fun `exact cached date bounds do not refetch`() {
        val exactBoundsRequest = validRequest.copy(dateFrom = "2026-03-01", dateTo = "2026-03-29")

        assertFalse(MasterpoolPolicy.shouldRefetch(stuttgartMeta, exactBoundsRequest, baseTimeMs))
    }

    @Test
    fun `null date bounds stay valid when other conditions pass`() {
        val openDateRequest = validRequest.copy(dateFrom = null, dateTo = null)

        assertFalse(MasterpoolPolicy.shouldRefetch(stuttgartMeta, openDateRequest, baseTimeMs))
    }

    @Test
    fun `masterpoolDateRange spans 28 days from today`() {
        val (from, to) = MasterpoolPolicy.masterpoolDateRange(LocalDate.of(2026, 3, 1))

        assertEquals("2026-03-01", from)
        assertEquals("2026-03-29", to)
    }

    @Test
    fun `haversineDistanceKm computes realistic Stuttgart to Munich distance`() {
        val distance = MasterpoolPolicy.haversineDistanceKm(
            lat1 = 48.7758,
            lng1 = 9.1829,
            lat2 = 48.1351,
            lng2 = 11.5820,
        )

        assertTrue("Expected ~190 km, was $distance", distance in 185.0..195.0)
    }
}
