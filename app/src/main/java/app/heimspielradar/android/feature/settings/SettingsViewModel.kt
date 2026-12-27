package app.heimspielradar.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.heimspielradar.android.core.data.MatchesRepository
import app.heimspielradar.android.core.database.CacheMetaEntity
import app.heimspielradar.android.core.domain.model.MapThemeMode
import app.heimspielradar.android.core.preferences.UserPreferences
import app.heimspielradar.android.core.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val cacheMeta: CacheMetaEntity? = null,
    val isRefreshingCache: Boolean = false,
    val statusMessage: String? = null,
)

private data class CacheSyncState(
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val matchesRepository: MatchesRepository,
) : ViewModel() {

    private val cacheSyncState = MutableStateFlow(CacheSyncState())

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.preferences,
        matchesRepository.observeCacheMeta(),
        cacheSyncState,
    ) { preferences, cacheMeta, sync ->
        SettingsUiState(
            preferences = preferences,
            cacheMeta = cacheMeta,
            isRefreshingCache = sync.isRefreshing,
            statusMessage = sync.statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setMapThemeMode(mode: MapThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setMapThemeMode(mode)
        }
    }

    fun setShowRadiusCircle(show: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setShowRadiusCircle(show)
        }
    }

    fun setDefaultRadiusKm(radiusKm: Int) {
        val clamped = radiusKm.coerceIn(MIN_RADIUS_KM, MAX_RADIUS_KM)
        viewModelScope.launch {
            userPreferencesRepository.setDefaultRadiusKm(clamped)
        }
    }

    fun refreshCache() {
        if (cacheSyncState.value.isRefreshing) return
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            cacheSyncState.value = CacheSyncState(isRefreshing = true)
            val outcome = matchesRepository.syncMasterpool(
                lat = prefs.lastLocation.latitude,
                lng = prefs.lastLocation.longitude,
                requestedRadiusKm = prefs.defaultRadiusKm.toDouble(),
                forceRefresh = true,
            )
            cacheSyncState.value = CacheSyncState(
                isRefreshing = false,
                statusMessage = outcome.errorMessage
                    ?: "Cache aktualisiert (${outcome.matches.size} Spiele).",
            )
        }
    }

    fun clearStatusMessage() {
        cacheSyncState.value = cacheSyncState.value.copy(statusMessage = null)
    }

    companion object {
        const val MIN_RADIUS_KM: Int = 10
        const val MAX_RADIUS_KM: Int = 100
    }
}
