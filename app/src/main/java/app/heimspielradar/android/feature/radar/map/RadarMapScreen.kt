package app.heimspielradar.android.feature.radar.map

import android.graphics.Color as AndroidColor
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.MapThemeMode
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.Team
import app.heimspielradar.android.core.domain.query.MatchQueryEngine
import app.heimspielradar.android.feature.radar.venue.VenueBottomSheet
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val STYLE_OPENFREEMAP_BRIGHT = "https://tiles.openfreemap.org/styles/bright"
private const val STYLE_OPENFREEMAP_DARK = "https://tiles.openfreemap.org/styles/dark"

private const val RADIUS_SOURCE_ID = "radar-radius-source"
private const val RADIUS_FILL_LAYER_ID = "radar-radius-fill-layer"
private const val RADIUS_LINE_LAYER_ID = "radar-radius-line-layer"

private const val VENUE_SOURCE_ID = "radar-venue-pins-source"
private const val CLUSTER_CIRCLE_LAYER_ID = "radar-cluster-circle-layer"
private const val CLUSTER_COUNT_LAYER_ID = "radar-cluster-count-layer"
private const val VENUE_FOLLOWED_HALO_LAYER_ID = "radar-venue-followed-halo-layer"
private const val VENUE_PIN_LAYER_ID = "radar-venue-pin-layer"
private const val VENUE_MARATHON_LABEL_LAYER_ID = "radar-venue-marathon-label-layer"

private const val USER_LOCATION_SOURCE_ID = "radar-user-location-source"
private const val USER_LOCATION_HALO_LAYER_ID = "radar-user-location-halo-layer"
private const val USER_LOCATION_DOT_LAYER_ID = "radar-user-location-dot-layer"

private const val PAN_SEARCH_THRESHOLD_KM = 2.0

private data class MapPalette(
    val primaryPinColor: Int,
    val topMatchPinColor: Int,
    val followedHaloColor: Int,
    val clusterColor: Int,
    val radiusColor: Int,
    val strokeColor: Int,
    val labelTextColor: Int,
    val labelHaloColor: Int,
)

@Composable
fun RadarMapScreen(
    matches: List<Match>,
    centerLocation: GeoPoint,
    userLocation: GeoPoint?,
    radiusKm: Double,
    showRadiusCircle: Boolean,
    mapThemeMode: MapThemeMode,
    followedTeamIds: Set<Int>,
    focusedVenueId: Int?,
    activeFilterCount: Int,
    isLoading: Boolean,
    onSearchArea: (Double, Double) -> Unit,
    onMyLocationClick: () -> Unit,
    onOpenFilters: () -> Unit,
    onMatchClick: (Int) -> Unit,
    onToggleFollowTeam: (Team, Boolean) -> Unit,
    onClearFocusedVenue: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDarkSystem = isSystemInDarkTheme()
    val useDarkStyle = mapThemeMode == MapThemeMode.FOLLOW_SYSTEM && isDarkSystem
    val styleUrl = if (useDarkStyle) STYLE_OPENFREEMAP_DARK else STYLE_OPENFREEMAP_BRIGHT

    val colorScheme = MaterialTheme.colorScheme
    val mapPalette = remember(colorScheme, useDarkStyle) {
        MapPalette(
            primaryPinColor = colorScheme.primary.toArgb(),
            topMatchPinColor = AndroidColor.parseColor("#E65100"),
            followedHaloColor = AndroidColor.parseColor("#F59E0B"),
            clusterColor = colorScheme.primary.toArgb(),
            radiusColor = colorScheme.primary.toArgb(),
            strokeColor = if (useDarkStyle) AndroidColor.parseColor("#121212") else AndroidColor.WHITE,
            labelTextColor = if (useDarkStyle) AndroidColor.WHITE else AndroidColor.parseColor("#1C1B1F"),
            labelHaloColor = if (useDarkStyle) AndroidColor.parseColor("#121212") else AndroidColor.WHITE,
        )
    }

    val venueGroups = remember(matches, followedTeamIds) {
        groupMatchesByVenue(matches, followedTeamIds)
    }
    val venuePinsGeoJson = remember(venueGroups) {
        buildVenuePinsGeoJson(venueGroups)
    }
    val radiusGeoJson = remember(centerLocation, radiusKm, showRadiusCircle) {
        if (showRadiusCircle) {
            buildRadiusCircleGeoJson(centerLocation.latitude, centerLocation.longitude, radiusKm)
        } else {
            EMPTY_FEATURE_COLLECTION_GEOJSON
        }
    }
    val userLocationGeoJson = remember(userLocation) {
        buildUserLocationGeoJson(userLocation)
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var isStyleLoaded by remember { mutableStateOf(false) }
    var selectedVenueId by remember { mutableStateOf<Int?>(null) }
    var pannedSearchTarget by remember { mutableStateOf<GeoPoint?>(null) }
    var hasInitializedCamera by remember { mutableStateOf(false) }

    val latestVenueGroups by rememberUpdatedState(venueGroups)
    val latestCenterLocation by rememberUpdatedState(centerLocation)
    val latestVenuePinsGeoJson by rememberUpdatedState(venuePinsGeoJson)
    val latestRadiusGeoJson by rememberUpdatedState(radiusGeoJson)
    val latestUserLocationGeoJson by rememberUpdatedState(userLocationGeoJson)
    val latestPalette by rememberUpdatedState(mapPalette)

    val mapView = remember(context) {
        MapLibre.getInstance(context)
        MapView(context).apply {
            onCreate(null)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        var isDestroyed = false
        val observer = LifecycleEventObserver { _, event ->
            if (isDestroyed) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> {
                    isDestroyed = true
                    mapView.onDestroy()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        // Sync initial lifecycle state if already started/resumed
        val currentState = lifecycleOwner.lifecycle.currentState
        if (currentState.isAtLeast(Lifecycle.State.STARTED)) {
            mapView.onStart()
        }
        if (currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isDestroyed) {
                isDestroyed = true
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    // Load OpenFreeMap style and configure sources & layers whenever styleUrl changes
    LaunchedEffect(mapLibreMap, styleUrl) {
        val map = mapLibreMap ?: return@LaunchedEffect
        isStyleLoaded = false
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            setupRadarMapLayers(
                style = style,
                radiusGeoJson = latestRadiusGeoJson,
                venuePinsGeoJson = latestVenuePinsGeoJson,
                userLocationGeoJson = latestUserLocationGeoJson,
                palette = latestPalette,
            )
            isStyleLoaded = true
        }
    }

    // Update venue pins GeoJSON reactively
    LaunchedEffect(mapLibreMap, isStyleLoaded, venuePinsGeoJson) {
        if (!isStyleLoaded) return@LaunchedEffect
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        Log.d("RadarMap", "Updating venue pins: groups=${venueGroups.size}, matches=${matches.size}")
        style.getSourceAs<GeoJsonSource>(VENUE_SOURCE_ID)
            ?.setGeoJson(FeatureCollection.fromJson(venuePinsGeoJson))
    }

    // Update radius circle GeoJSON reactively
    LaunchedEffect(mapLibreMap, isStyleLoaded, radiusGeoJson) {
        if (!isStyleLoaded) return@LaunchedEffect
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>(RADIUS_SOURCE_ID)
            ?.setGeoJson(FeatureCollection.fromJson(radiusGeoJson))
    }

    // Update user GPS dot GeoJSON reactively
    LaunchedEffect(mapLibreMap, isStyleLoaded, userLocationGeoJson) {
        if (!isStyleLoaded) return@LaunchedEffect
        val style = mapLibreMap?.style ?: return@LaunchedEffect
        style.getSourceAs<GeoJsonSource>(USER_LOCATION_SOURCE_ID)
            ?.setGeoJson(FeatureCollection.fromJson(userLocationGeoJson))
    }

    // Move/animate camera when centerLocation or radiusKm changes
    LaunchedEffect(mapLibreMap, centerLocation.latitude, centerLocation.longitude) {
        val map = mapLibreMap ?: return@LaunchedEffect
        pannedSearchTarget = null
        val target = LatLng(centerLocation.latitude, centerLocation.longitude)
        val zoom = zoomForRadiusKm(radiusKm)
        val position = CameraPosition.Builder()
            .target(target)
            .zoom(zoom)
            .build()
        if (!hasInitializedCamera) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(position))
            hasInitializedCamera = true
        } else {
            map.animateCamera(CameraUpdateFactory.newCameraPosition(position), 450)
        }
    }

    // Focus requested venue from list/deep-link
    LaunchedEffect(mapLibreMap, focusedVenueId, venueGroups) {
        val targetVenueId = focusedVenueId ?: return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        val targetGroup = venueGroups.firstOrNull { it.venue.id == targetVenueId } ?: return@LaunchedEffect

        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(targetGroup.latitude, targetGroup.longitude),
                14.5,
            ),
            500,
        )
        selectedVenueId = targetGroup.venue.id
        onClearFocusedVenue()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        map.uiSettings.isRotateGesturesEnabled = false
                        map.uiSettings.isTiltGesturesEnabled = false
                        map.uiSettings.isCompassEnabled = false

                        map.addOnMapClickListener { latLng ->
                            handleMapClick(
                                map = map,
                                latLng = latLng,
                                venueGroups = latestVenueGroups,
                                onSelectVenue = { venueId -> selectedVenueId = venueId },
                            )
                        }

                        map.addOnCameraIdleListener {
                            val cameraTarget = map.cameraPosition.target ?: return@addOnCameraIdleListener
                            val center = latestCenterLocation
                            val distKm = MatchQueryEngine.calculateDistanceKm(
                                center.latitude,
                                center.longitude,
                                cameraTarget.latitude,
                                cameraTarget.longitude,
                            )
                            pannedSearchTarget = if (distKm > PAN_SEARCH_THRESHOLD_KM) {
                                GeoPoint(
                                    latitude = cameraTarget.latitude,
                                    longitude = cameraTarget.longitude,
                                )
                            } else {
                                null
                            }
                        }

                        mapLibreMap = map
                    }
                }
            },
        )

        // Top Floating Pill + "In diesem Bereich suchen" Chip
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TopMapStatusPill(
                locationLabel = centerLocation.label.ifBlank { "Aktueller Bereich" },
                matchCount = matches.size,
                activeFilterCount = activeFilterCount,
                isLoading = isLoading,
                onOpenFilters = onOpenFilters,
            )

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedVisibility(
                visible = pannedSearchTarget != null,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
            ) {
                ElevatedButton(
                    onClick = {
                        val target = pannedSearchTarget ?: return@ElevatedButton
                        pannedSearchTarget = null
                        onSearchArea(target.latitude, target.longitude)
                    },
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "In diesem Bereich suchen")
                }
            }
        }

        // Bottom-End "Mein Standort" FAB
        FloatingActionButton(
            onClick = {
                userLocation?.let { loc ->
                    mapLibreMap?.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(loc.latitude, loc.longitude),
                            zoomForRadiusKm(radiusKm),
                        ),
                        450,
                    )
                }
                onMyLocationClick()
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Icon(
                imageVector = Icons.Rounded.MyLocation,
                contentDescription = "Mein Standort",
            )
        }
    }

    // Venue Bottom Sheet
    val selectedGroup = remember(selectedVenueId, venueGroups) {
        selectedVenueId?.let { id -> venueGroups.firstOrNull { it.venue.id == id } }
    }

    if (selectedGroup != null) {
        VenueBottomSheet(
            venue = selectedGroup.venue,
            matches = selectedGroup.matches,
            distanceKm = selectedGroup.distanceKm,
            followedTeamIds = followedTeamIds,
            onDismiss = { selectedVenueId = null },
            onMatchClick = { matchId ->
                selectedVenueId = null
                onMatchClick(matchId)
            },
            onToggleFollowTeam = onToggleFollowTeam,
        )
    }
}

@Composable
private fun TopMapStatusPill(
    locationLabel: String,
    matchCount: Int,
    activeFilterCount: Int,
    isLoading: Boolean,
    onOpenFilters: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = locationLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (matchCount == 1) "1 Spiel" else "$matchCount Spiele",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.8.dp,
                        )
                    }
                }
            }

            IconButton(onClick = onOpenFilters) {
                BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) {
                            Badge {
                                Text(text = activeFilterCount.toString())
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Filter öffnen",
                    )
                }
            }
        }
    }
}

private fun setupRadarMapLayers(
    style: Style,
    radiusGeoJson: String,
    venuePinsGeoJson: String,
    userLocationGeoJson: String,
    palette: MapPalette,
) {
    // 1. Search radius circle source & layers
    style.addSource(GeoJsonSource(RADIUS_SOURCE_ID, FeatureCollection.fromJson(radiusGeoJson)))
    style.addLayer(
        FillLayer(RADIUS_FILL_LAYER_ID, RADIUS_SOURCE_ID).withProperties(
            PropertyFactory.fillColor(palette.radiusColor),
            PropertyFactory.fillOpacity(0.08f),
        ),
    )
    style.addLayer(
        LineLayer(RADIUS_LINE_LAYER_ID, RADIUS_SOURCE_ID).withProperties(
            PropertyFactory.lineColor(palette.radiusColor),
            PropertyFactory.lineWidth(2f),
            PropertyFactory.lineOpacity(0.55f),
        ),
    )

    // 2. User GPS dot source & layers
    style.addSource(GeoJsonSource(USER_LOCATION_SOURCE_ID, FeatureCollection.fromJson(userLocationGeoJson)))
    style.addLayer(
        CircleLayer(USER_LOCATION_HALO_LAYER_ID, USER_LOCATION_SOURCE_ID).withProperties(
            PropertyFactory.circleColor(AndroidColor.parseColor("#1A73E8")),
            PropertyFactory.circleRadius(14f),
            PropertyFactory.circleOpacity(0.22f),
        ),
    )
    style.addLayer(
        CircleLayer(USER_LOCATION_DOT_LAYER_ID, USER_LOCATION_SOURCE_ID).withProperties(
            PropertyFactory.circleColor(AndroidColor.parseColor("#1A73E8")),
            PropertyFactory.circleRadius(6.5f),
            PropertyFactory.circleStrokeColor(AndroidColor.WHITE),
            PropertyFactory.circleStrokeWidth(2.5f),
        ),
    )

    // 3. Clustered venue pins source & layers
    val clusterOptions = GeoJsonOptions()
        .withCluster(true)
        .withClusterMaxZoom(12)
        .withClusterRadius(48)

    style.addSource(
        GeoJsonSource(
            VENUE_SOURCE_ID,
            FeatureCollection.fromJson(venuePinsGeoJson),
            clusterOptions,
        ),
    )

    // Followed-team halo ring behind individual pins
    style.addLayer(
        CircleLayer(VENUE_FOLLOWED_HALO_LAYER_ID, VENUE_SOURCE_ID)
            .withFilter(
                Expression.all(
                    Expression.not(Expression.has("point_count")),
                    Expression.toBool(Expression.get("hasFollowedTeam")),
                ),
            )
            .withProperties(
                PropertyFactory.circleColor(palette.followedHaloColor),
                PropertyFactory.circleOpacity(0.32f),
                PropertyFactory.circleRadius(17f),
                PropertyFactory.circleStrokeColor(palette.followedHaloColor),
                PropertyFactory.circleStrokeWidth(2.5f),
            ),
    )

    // Individual venue pins (color-coded: Top-Match accent vs primary)
    style.addLayer(
        CircleLayer(VENUE_PIN_LAYER_ID, VENUE_SOURCE_ID)
            .withFilter(Expression.not(Expression.has("point_count")))
            .withProperties(
                PropertyFactory.circleColor(
                    Expression.switchCase(
                        Expression.toBool(Expression.get("hasTopMatch")),
                        Expression.color(palette.topMatchPinColor),
                        Expression.color(palette.primaryPinColor),
                    ),
                ),
                PropertyFactory.circleRadius(
                    Expression.switchCase(
                        Expression.toBool(Expression.get("hasTopMatch")),
                        Expression.literal(11.5f),
                        Expression.toBool(Expression.get("isMarathon")),
                        Expression.literal(11f),
                        Expression.literal(9.5f),
                    ),
                ),
                PropertyFactory.circleStrokeColor(palette.strokeColor),
                PropertyFactory.circleStrokeWidth(2.5f),
            ),
    )

    // Heimspieltag-Marathon label ("🔥 N") for venues with matchCount >= 2
    style.addLayer(
        SymbolLayer(VENUE_MARATHON_LABEL_LAYER_ID, VENUE_SOURCE_ID)
            .withFilter(
                Expression.all(
                    Expression.not(Expression.has("point_count")),
                    Expression.toBool(Expression.get("isMarathon")),
                ),
            )
            .withProperties(
                PropertyFactory.textField(Expression.get("marathonLabel")),
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textSize(12f),
                PropertyFactory.textColor(palette.labelTextColor),
                PropertyFactory.textHaloColor(palette.labelHaloColor),
                PropertyFactory.textHaloWidth(1.8f),
                PropertyFactory.textAnchor(Property.TEXT_ANCHOR_BOTTOM),
                PropertyFactory.textOffset(arrayOf(0f, -1.2f)),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
            ),
    )

    // Cluster circles
    style.addLayer(
        CircleLayer(CLUSTER_CIRCLE_LAYER_ID, VENUE_SOURCE_ID)
            .withFilter(Expression.has("point_count"))
            .withProperties(
                PropertyFactory.circleColor(palette.clusterColor),
                PropertyFactory.circleRadius(
                    Expression.step(
                        Expression.toNumber(Expression.get("point_count")),
                        Expression.literal(18f),
                        Expression.stop(10, 22f),
                        Expression.stop(25, 26f),
                    ),
                ),
                PropertyFactory.circleStrokeColor(palette.strokeColor),
                PropertyFactory.circleStrokeWidth(2.5f),
            ),
    )

    // Cluster count labels
    style.addLayer(
        SymbolLayer(CLUSTER_COUNT_LAYER_ID, VENUE_SOURCE_ID)
            .withFilter(Expression.has("point_count"))
            .withProperties(
                PropertyFactory.textField(Expression.toString(Expression.get("point_count_abbreviated"))),
                PropertyFactory.textFont(arrayOf("Noto Sans Bold")),
                PropertyFactory.textSize(13f),
                PropertyFactory.textColor(AndroidColor.WHITE),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
            ),
    )
}

private fun handleMapClick(
    map: MapLibreMap,
    latLng: LatLng,
    venueGroups: List<VenuePinGroup>,
    onSelectVenue: (Int) -> Unit,
): Boolean {
    val screenPoint = map.projection.toScreenLocation(latLng)

    // 1. Check individual venue pins / marathon labels first
    val venueFeatures = map.queryRenderedFeatures(
        screenPoint,
        VENUE_PIN_LAYER_ID,
        VENUE_MARATHON_LABEL_LAYER_ID,
        VENUE_FOLLOWED_HALO_LAYER_ID,
    )
    val clickedVenueFeature = venueFeatures.firstOrNull { it.hasProperty("venueId") }
    if (clickedVenueFeature != null) {
        val venueId = clickedVenueFeature.getNumberProperty("venueId")?.toInt()
        if (venueId != null && venueGroups.any { it.venue.id == venueId }) {
            onSelectVenue(venueId)
            return true
        }
    }

    // 2. Check cluster circles and zoom in on tap
    val clusterFeatures = map.queryRenderedFeatures(
        screenPoint,
        CLUSTER_CIRCLE_LAYER_ID,
        CLUSTER_COUNT_LAYER_ID,
    )
    val clickedCluster = clusterFeatures.firstOrNull()
    if (clickedCluster != null) {
        val clusterPoint = clickedCluster.geometry() as? Point
        val targetLatLng = if (clusterPoint != null) {
            LatLng(clusterPoint.latitude(), clusterPoint.longitude())
        } else {
            latLng
        }
        val nextZoom = (map.cameraPosition.zoom + 2.0).coerceAtMost(15.0)
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(targetLatLng, nextZoom), 400)
        return true
    }

    return false
}

private fun zoomForRadiusKm(radiusKm: Double): Double = when {
    radiusKm <= 5.0 -> 12.2
    radiusKm <= 10.0 -> 11.4
    radiusKm <= 25.0 -> 10.4
    radiusKm <= 50.0 -> 9.4
    radiusKm <= 100.0 -> 8.4
    else -> 7.6
}
