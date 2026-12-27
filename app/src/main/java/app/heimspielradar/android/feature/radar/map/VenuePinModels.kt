package app.heimspielradar.android.feature.radar.map

import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.Venue
import app.heimspielradar.android.core.domain.query.MatchQueryEngine
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val EARTH_RADIUS_KM = 6371.0

data class VenuePinGroup(
    val venue: Venue,
    val latitude: Double,
    val longitude: Double,
    val matches: List<Match>,
    val matchCount: Int,
    val isMarathon: Boolean,
    val hasTopMatch: Boolean,
    val hasFollowedTeam: Boolean,
    val distanceKm: Double?,
)

/**
 * Groups matches with valid venue coordinates by `venue.id` and computes
 * Heimspieltag-Marathon (`matchCount >= 2`), Top-Match, and Followed-Team flags.
 */
fun groupMatchesByVenue(
    matches: List<Match>,
    followedTeamIds: Set<Int>,
): List<VenuePinGroup> {
    val grouped = LinkedHashMap<Int, MutableList<Match>>()

    for (match in matches) {
        val venue = match.venue ?: continue
        val lat = venue.latitude ?: continue
        val lng = venue.longitude ?: continue
        if (!lat.isFinite() || !lng.isFinite()) continue

        grouped.getOrPut(venue.id) { mutableListOf() }.add(match)
    }

    return grouped.values.map { venueMatches ->
        val sortedMatches = venueMatches.sortedWith(MatchQueryEngine::compareMatchesChronologically)
        val venue = sortedMatches.first().venue!!
        val matchCount = sortedMatches.size
        VenuePinGroup(
            venue = venue,
            latitude = venue.latitude!!,
            longitude = venue.longitude!!,
            matches = sortedMatches,
            matchCount = matchCount,
            isMarathon = matchCount >= 2,
            hasTopMatch = sortedMatches.any { it.isFeatured },
            hasFollowedTeam = sortedMatches.any {
                it.homeTeam.id in followedTeamIds || it.guestTeam.id in followedTeamIds
            },
            distanceKm = sortedMatches.mapNotNull { it.distanceKm }.minOrNull(),
        )
    }
}

/**
 * Builds a valid GeoJSON `FeatureCollection` string for MapLibre containing one Point feature
 * per [VenuePinGroup].
 */
fun buildVenuePinsGeoJson(groups: List<VenuePinGroup>): String {
    val root = buildJsonObject {
        put("type", "FeatureCollection")
        put(
            "features",
            buildJsonArray {
                for (group in groups) {
                    add(
                        buildJsonObject {
                            put("type", "Feature")
                            put(
                                "geometry",
                                buildJsonObject {
                                    put("type", "Point")
                                    put(
                                        "coordinates",
                                        buildJsonArray {
                                            add(group.longitude)
                                            add(group.latitude)
                                        },
                                    )
                                },
                            )
                            put(
                                "properties",
                                buildJsonObject {
                                    put("venueId", group.venue.id)
                                    put("venueName", group.venue.name)
                                    put("matchCount", group.matchCount)
                                    put("isMarathon", group.isMarathon)
                                    put("marathonLabel", if (group.isMarathon) "🔥 ${group.matchCount}" else "")
                                    put("hasTopMatch", group.hasTopMatch)
                                    put("hasFollowedTeam", group.hasFollowedTeam)
                                    put(
                                        "pinIcon",
                                        MapPinBitmapFactory.pinImageId(
                                            hasTopMatch = group.hasTopMatch,
                                            hasFollowedTeam = group.hasFollowedTeam,
                                            matchCount = group.matchCount,
                                        ),
                                    )
                                },
                            )
                        },
                    )
                }
            },
        )
    }
    return root.toString()
}

/**
 * Builds a GeoJSON `FeatureCollection` containing a geodesic circle Polygon around
 * `(centerLat, centerLng)` with [radiusKm] using [points] vertices (default 64).
 */
fun buildRadiusCircleGeoJson(
    centerLat: Double,
    centerLng: Double,
    radiusKm: Double,
    points: Int = 64,
): String {
    if (!centerLat.isFinite() || !centerLng.isFinite() || !radiusKm.isFinite() || radiusKm <= 0.0 || points < 3) {
        return EMPTY_FEATURE_COLLECTION_GEOJSON
    }

    val angularDistance = radiusKm / EARTH_RADIUS_KM
    val latRad = Math.toRadians(centerLat)
    val lngRad = Math.toRadians(centerLng)
    val sinLat = sin(latRad)
    val cosLat = cos(latRad)
    val sinDist = sin(angularDistance)
    val cosDist = cos(angularDistance)

    val ring = buildJsonArray {
        var firstCoordinate: JsonArray? = null
        for (i in 0 until points) {
            val bearing = 2.0 * PI * i / points
            val destLatRad = asin(
                (sinLat * cosDist + cosLat * sinDist * cos(bearing)).coerceIn(-1.0, 1.0),
            )
            val destLngRad = lngRad + atan2(
                sin(bearing) * sinDist * cosLat,
                cosDist - sinLat * sin(destLatRad),
            )
            val destLat = Math.toDegrees(destLatRad)
            val destLng = Math.toDegrees(destLngRad)

            val coordinate = buildJsonArray {
                add(destLng)
                add(destLat)
            }
            if (i == 0) {
                firstCoordinate = coordinate
            }
            add(coordinate)
        }
        if (firstCoordinate != null) {
            add(firstCoordinate)
        }
    }

    val root = buildJsonObject {
        put("type", "FeatureCollection")
        put(
            "features",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "Feature")
                        put(
                            "geometry",
                            buildJsonObject {
                                put("type", "Polygon")
                                put(
                                    "coordinates",
                                    buildJsonArray {
                                        add(ring)
                                    },
                                )
                            },
                        )
                        put("properties", buildJsonObject {})
                    },
                )
            },
        )
    }
    return root.toString()
}

/**
 * Builds a GeoJSON `FeatureCollection` containing a single Point feature for the user's GPS position,
 * or an empty `FeatureCollection` if [userLocation] is null.
 */
fun buildUserLocationGeoJson(userLocation: GeoPoint?): String {
    if (userLocation == null || !userLocation.latitude.isFinite() || !userLocation.longitude.isFinite()) {
        return EMPTY_FEATURE_COLLECTION_GEOJSON
    }
    val root = buildJsonObject {
        put("type", "FeatureCollection")
        put(
            "features",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "Feature")
                        put(
                            "geometry",
                            buildJsonObject {
                                put("type", "Point")
                                put(
                                    "coordinates",
                                    buildJsonArray {
                                        add(userLocation.longitude)
                                        add(userLocation.latitude)
                                    },
                                )
                            },
                        )
                        put("properties", buildJsonObject {})
                    },
                )
            },
        )
    }
    return root.toString()
}

const val EMPTY_FEATURE_COLLECTION_GEOJSON = """{"type":"FeatureCollection","features":[]}"""
