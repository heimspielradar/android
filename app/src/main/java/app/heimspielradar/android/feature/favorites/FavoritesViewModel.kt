package app.heimspielradar.android.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.heimspielradar.android.core.data.MatchesRepository
import app.heimspielradar.android.core.database.CacheMetaEntity
import app.heimspielradar.android.core.domain.model.FollowedTeam
import app.heimspielradar.android.core.domain.model.MapThemeMode
import app.heimspielradar.android.core.domain.model.TeamSuggestion
import app.heimspielradar.android.core.preferences.UserPreferences
import app.heimspielradar.android.core.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FavoritesUiState(
    val followedTeams: List<FollowedTeam> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<TeamSuggestion> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val preferences: UserPreferences = UserPreferences(),
    val cacheMeta: CacheMetaEntity? = null,
    val isRefreshingCache: Boolean = false,
    val statusMessage: String? = null,
) {
    val followedTeamIds: Set<Int>
        get() = followedTeams.map { it.teamId }.toSet()
}

private data class SearchState(
    val query: String = "",
    val results: List<TeamSuggestion> = emptyList(),
    val isSearching: Boolean = false,
    val error: String? = null,
)

private data class SyncUiState(
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val matchesRepository: MatchesRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val searchState = MutableStateFlow(SearchState())
    private val syncUiState = MutableStateFlow(SyncUiState())
    private var searchJob: Job? = null

    val uiState: StateFlow<FavoritesUiState> = combine(
        matchesRepository.observeFollowedTeams(),
        matchesRepository.observeCacheMeta(),
        userPreferencesRepository.preferences,
        searchState,
        syncUiState,
    ) { followedTeams, cacheMeta, preferences, search, sync ->
        FavoritesUiState(
            followedTeams = followedTeams,
            searchQuery = search.query,
            searchResults = search.results,
            isSearching = search.isSearching,
            searchError = search.error,
            preferences = preferences,
            cacheMeta = cacheMeta,
            isRefreshingCache = sync.isRefreshing,
            statusMessage = sync.statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FavoritesUiState(),
    )

    fun searchTeams(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            searchState.value = SearchState(query = query)
            return
        }

        searchState.value = searchState.value.copy(
            query = query,
            isSearching = true,
            error = null,
        )

        searchJob = viewModelScope.launch {
            delay(250L)
            matchesRepository.getTeamSuggestions(query)
                .onSuccess { suggestions ->
                    searchState.value = SearchState(
                        query = query,
                        results = suggestions,
                        isSearching = false,
                        error = null,
                    )
                }
                .onFailure { error ->
                    searchState.value = SearchState(
                        query = query,
                        results = emptyList(),
                        isSearching = false,
                        error = error.localizedMessage ?: "Teamsuche fehlgeschlagen.",
                    )
                }
        }
    }

    fun followTeam(suggestion: TeamSuggestion) {
        viewModelScope.launch {
            matchesRepository.followTeamSuggestion(suggestion)
            searchState.value = SearchState()
            syncUiState.value = syncUiState.value.copy(
                statusMessage = "${suggestion.name} zu Favoriten hinzugefügt.",
            )
        }
    }

    fun unfollowTeam(teamId: Int) {
        viewModelScope.launch {
            matchesRepository.unfollowTeam(teamId)
        }
    }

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
        if (syncUiState.value.isRefreshing) return
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            syncUiState.value = SyncUiState(isRefreshing = true)
            val outcome = matchesRepository.syncMasterpool(
                lat = prefs.lastLocation.latitude,
                lng = prefs.lastLocation.longitude,
                requestedRadiusKm = prefs.defaultRadiusKm.toDouble(),
                forceRefresh = true,
            )
            syncUiState.value = SyncUiState(
                isRefreshing = false,
                statusMessage = outcome.errorMessage
                    ?: "Cache aktualisiert (${outcome.matches.size} Spiele).",
            )
        }
    }

    fun clearStatusMessage() {
        syncUiState.value = syncUiState.value.copy(statusMessage = null)
    }

    companion object {
        const val MIN_RADIUS_KM: Int = 10
        const val MAX_RADIUS_KM: Int = 100
    }
}
