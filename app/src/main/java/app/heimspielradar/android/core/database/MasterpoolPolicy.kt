package app.heimspielradar.android.core.database

import java.time.LocalDate
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class MasterpoolRequest(
    val lat: Double,
    val lng: Double,
    val radiusKm: Double,
    val dateFrom: String? = null,
    val dateTo: String? = null,
)

enum class RefetchReason {
    MISSING_META,
    STALE_CACHE,
    LOCATION_MOVED,
    RADIUS_EXCEEDED,
    DATE_RANGE_OUTSIDE_CACHE,
}

object MasterpoolPolicy {
    const val MASTERPOOL_RADIUS_KM: Double = 50.0
    const val MASTERPOOL_WINDOW_DAYS: Long = 28L
    const val LOCATION_DRIFT_THRESHOLD_KM: Double = 5.0
    const val CACHE_TTL_MS: Long = 30L * 60L * 1000L

    private const val EARTH_RADIUS_KM: Double = 6371.0

    fun shouldRefetch(
        meta: CacheMetaEntity?,
        request: MasterpoolRequest,
        nowEpochMs: Long,
    ): Boolean = evaluateRefetchReason(meta, request, nowEpochMs) != null

    fun shouldRefetch(
        meta: CacheMetaEntity?,
        lat: Double,
        lng: Double,
        radiusKm: Double,
        dateFrom: String? = null,
        dateTo: String? = null,
        nowEpochMs: Long,
    ): Boolean = shouldRefetch(
        meta = meta,
        request = MasterpoolRequest(
            lat = lat,
            lng = lng,
            radiusKm = radiusKm,
            dateFrom = dateFrom,
            dateTo = dateTo,
        ),
        nowEpochMs = nowEpochMs,
    )

    fun evaluateRefetchReason(
        meta: CacheMetaEntity?,
        request: MasterpoolRequest,
        nowEpochMs: Long,
    ): RefetchReason? {
        if (meta == null) return RefetchReason.MISSING_META

        if (nowEpochMs - meta.fetchedAtEpochMs > CACHE_TTL_MS) {
            return RefetchReason.STALE_CACHE
        }

        val movedKm = haversineDistanceKm(
            lat1 = meta.centerLat,
            lng1 = meta.centerLng,
            lat2 = request.lat,
            lng2 = request.lng,
        )
        if (movedKm > LOCATION_DRIFT_THRESHOLD_KM) {
            return RefetchReason.LOCATION_MOVED
        }

        if (request.radiusKm > meta.radiusKm) {
            return RefetchReason.RADIUS_EXCEEDED
        }

        if (isDateRangeOutsideCache(request.dateFrom, request.dateTo, meta.dateFrom, meta.dateTo)) {
            return RefetchReason.DATE_RANGE_OUTSIDE_CACHE
        }

        return null
    }

    fun masterpoolDateRange(today: LocalDate): Pair<String, String> =
        today.toString() to today.plusDays(MASTERPOOL_WINDOW_DAYS).toString()

    fun haversineDistanceKm(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    private fun isDateRangeOutsideCache(
        requestFrom: String?,
        requestTo: String?,
        cachedFrom: String,
        cachedTo: String,
    ): Boolean {
        if (requestFrom != null && (requestFrom < cachedFrom || requestFrom > cachedTo)) {
            return true
        }
        if (requestTo != null && (requestTo > cachedTo || requestTo < cachedFrom)) {
            return true
        }
        return false
    }
}
