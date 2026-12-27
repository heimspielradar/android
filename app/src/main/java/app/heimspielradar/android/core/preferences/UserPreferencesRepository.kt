package app.heimspielradar.android.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.MapThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_preferences",
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val lastLocation: GeoPoint = DEFAULT_LOCATION,
    val defaultRadiusKm: Int = DEFAULT_RADIUS_KM,
    val mapThemeMode: MapThemeMode = MapThemeMode.FOLLOW_SYSTEM,
    val showRadiusCircle: Boolean = true,
) {
    companion object {
        val DEFAULT_LOCATION: GeoPoint = GeoPoint(
            latitude = 48.7758,
            longitude = 9.1829,
            label = "Stuttgart",
        )
        const val DEFAULT_RADIUS_KM: Int = 30
    }
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    val preferences: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val lat = prefs[Keys.LAST_LAT]
            val lng = prefs[Keys.LAST_LNG]
            val label = prefs[Keys.LAST_LABEL]
            val lastLocation = if (lat != null && lng != null) {
                GeoPoint(
                    latitude = lat,
                    longitude = lng,
                    label = label ?: "",
                )
            } else {
                UserPreferences.DEFAULT_LOCATION
            }

            val mapThemeMode = prefs[Keys.MAP_THEME_MODE]
                ?.let { raw -> runCatching { MapThemeMode.valueOf(raw) }.getOrNull() }
                ?: MapThemeMode.FOLLOW_SYSTEM

            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                lastLocation = lastLocation,
                defaultRadiusKm = prefs[Keys.DEFAULT_RADIUS_KM] ?: UserPreferences.DEFAULT_RADIUS_KM,
                mapThemeMode = mapThemeMode,
                showRadiusCircle = prefs[Keys.SHOW_RADIUS_CIRCLE] ?: true,
            )
        }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setLastLocation(location: GeoPoint) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_LAT] = location.latitude
            prefs[Keys.LAST_LNG] = location.longitude
            prefs[Keys.LAST_LABEL] = location.label
        }
    }

    suspend fun setDefaultRadiusKm(radiusKm: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_RADIUS_KM] = radiusKm
        }
    }

    suspend fun setMapThemeMode(mode: MapThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MAP_THEME_MODE] = mode.name
        }
    }

    suspend fun setShowRadiusCircle(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_RADIUS_CIRCLE] = show
        }
    }

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LAST_LAT = doublePreferencesKey("last_location_lat")
        val LAST_LNG = doublePreferencesKey("last_location_lng")
        val LAST_LABEL = stringPreferencesKey("last_location_label")
        val DEFAULT_RADIUS_KM = intPreferencesKey("default_radius_km")
        val MAP_THEME_MODE = stringPreferencesKey("map_theme_mode")
        val SHOW_RADIUS_CIRCLE = booleanPreferencesKey("show_radius_circle")
    }
}
