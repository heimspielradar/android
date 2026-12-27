package app.heimspielradar.android.core.domain.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.network.PhotonApi
import app.heimspielradar.android.core.network.toDomain
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

@Singleton
class LocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val fusedLocationClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): GeoPoint? {
        if (!hasLocationPermission()) return null

        val cancellationTokenSource = CancellationTokenSource()
        val freshLocation = try {
            withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                fusedLocationClient
                    .getCurrentLocation(
                        Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        cancellationTokenSource.token,
                    )
                    .await()
            }
        } catch (_: Exception) {
            null
        } finally {
            cancellationTokenSource.cancel()
        }

        val resolved = freshLocation ?: try {
            fusedLocationClient.lastLocation.await()
        } catch (_: Exception) {
            null
        }

        return resolved?.let { location ->
            GeoPoint(
                latitude = location.latitude,
                longitude = location.longitude,
                label = "Mein Standort",
            )
        }
    }

    private companion object {
        const val LOCATION_TIMEOUT_MS = 8_000L
    }
}

@Singleton
class LocationSearchService @Inject constructor(
    private val photonApi: PhotonApi,
) {
    suspend fun searchPlaces(
        query: String,
        biasLat: Double? = null,
        biasLng: Double? = null,
    ): List<GeoPoint> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val localMatches = LocalCities.search(trimmed, limit = 5)
        if (trimmed.length < 2) {
            return localMatches
        }

        val remoteMatches = runCatching {
            photonApi.search(
                query = trimmed,
                limit = 5,
                lat = biasLat,
                lon = biasLng,
            ).toDomain()
        }.getOrDefault(emptyList())

        val seenLabels = HashSet<String>()
        val combined = ArrayList<GeoPoint>(localMatches.size + remoteMatches.size)

        for (point in localMatches) {
            val key = point.label.trim().lowercase(Locale.GERMAN)
            if (key.isNotEmpty() && seenLabels.add(key)) {
                combined.add(point)
            }
        }

        for (point in remoteMatches) {
            val key = point.label.trim().lowercase(Locale.GERMAN)
            if (key.isNotEmpty() && seenLabels.add(key)) {
                combined.add(point)
            }
        }

        return combined.take(8)
    }
}
