package app.heimspielradar.android.feature.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.heimspielradar.android.core.data.MatchesRepository
import app.heimspielradar.android.core.domain.location.LocationProvider
import app.heimspielradar.android.core.domain.location.LocationSearchService
import app.heimspielradar.android.core.domain.model.DatePreset
import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.NearbyMatchesQuery
import app.heimspielradar.android.core.domain.model.Team
import app.heimspielradar.android.core.domain.query.MatchQueryEngine
import app.heimspielradar.android.core.preferences.UserPreferences
import app.heimspielradar.android.core.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RadarViewModel @Inject constructor(
    private val matchesRepository: MatchesRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val locationProvider: LocationProvider,
    private val locationSearchService: LocationSearchService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RadarUiState())
    val uiState: StateFlow<RadarUiState> = _uiState.asStateFlow()

    private var remoteTeamMatches: List<Match> = emptyList()
    private var hasInitializedPreferences = false
    private var syncJob: Job? = null
    private var placeSearchJob: Job? = null
    private var teamSearchJob: Job? = null
    private var remoteTeamMatchesJob: Job? = null

    init {
        observePreferences()
        observeCachedMatches()
        observeFollowedTeamIds()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                val isFirstEmission = !hasInitializedPreferences
                hasInitializedPreferences = true

                _uiState.update { current ->
                    val updated = if (isFirstEmission) {
                        current.copy(
                            location = prefs.lastLocation,
                            radiusKm = prefs.defaultRadiusKm.toDouble().coerceIn(5.0, 100.0),
                            mapThemeMode = prefs.mapThemeMode,
                            showRadiusCircle = prefs.showRadiusCircle,
                            onboardingCompleted = prefs.onboardingCompleted,
                        )
                    } else {
                        current.copy(
                            mapThemeMode = prefs.mapThemeMode,
                            showRadiusCircle = prefs.showRadiusCircle,
                            onboardingCompleted = prefs.onboardingCompleted,
                        )
                    }
                    updated.copy(filteredMatches = computeFilteredMatches(updated))
                }

                if (isFirstEmission && prefs.onboardingCompleted) {
                    syncPool(forceRefresh = false)
                    loadLeagues(prefs.lastLocation, prefs.defaultRadiusKm.toDouble())
                }
            }
        }
    }

    private fun observeCachedMatches() {
        viewModelScope.launch {
            matchesRepository.observeCachedMatches().collect { cached ->
                _uiState.update { current ->
                    val updated = current.copy(allPoolMatches = cached)
                    updated.copy(filteredMatches = computeFilteredMatches(updated))
                }
            }
        }
    }

    private fun observeFollowedTeamIds() {
        viewModelScope.launch {
            matchesRepository.observeFollowedTeamIds().collect { ids ->
                _uiState.update { current ->
                    val updated = current.copy(followedTeamIds = ids)
                    updated.copy(filteredMatches = computeFilteredMatches(updated))
                }
            }
        }
    }

    fun completeOnboarding(useGps: Boolean) {
        viewModelScope.launch {
            val resolvedLocation = if (useGps) {
                _uiState.update { it.copy(isLocating = true, errorMessage = null) }
                val gpsPoint = locationProvider.getCurrentLocation()
                _uiState.update {
                    it.copy(
                        isLocating = false,
                        userLocation = gpsPoint ?: it.userLocation,
                    )
                }
                gpsPoint ?: UserPreferences.DEFAULT_LOCATION
            } else {
                UserPreferences.DEFAULT_LOCATION
            }

            preferencesRepository.setLastLocation(resolvedLocation)
            preferencesRepository.setOnboardingCompleted(true)

            _uiState.update { current ->
                val updated = current.copy(
                    location = resolvedLocation,
                    onboardingCompleted = true,
                )
                updated.copy(filteredMatches = computeFilteredMatches(updated))
            }

            syncPool(forceRefresh = false)
            loadLeagues(resolvedLocation, _uiState.value.radiusKm)
        }
    }

    fun locateMe() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLocating = true, errorMessage = null) }
            val gpsPoint = locationProvider.getCurrentLocation()
            if (gpsPoint != null) {
                preferencesRepository.setLastLocation(gpsPoint)
                _uiState.update { current ->
                    val updated = current.copy(
                        isLocating = false,
                        userLocation = gpsPoint,
                        location = gpsPoint,
                        placeSuggestions = emptyList(),
                    )
                    updated.copy(filteredMatches = computeFilteredMatches(updated))
                }
                syncPool(forceRefresh = false)
                loadLeagues(gpsPoint, _uiState.value.radiusKm)
            } else {
                _uiState.update {
                    it.copy(
                        isLocating = false,
                        errorMessage = "Standort konnte nicht ermittelt werden",
                    )
                }
            }
        }
    }

    fun selectLocation(point: GeoPoint) {
        viewModelScope.launch {
            preferencesRepository.setLastLocation(point)
        }
        _uiState.update { current ->
            val updated = current.copy(
                location = point,
                placeSuggestions = emptyList(),
                errorMessage = null,
            )
            updated.copy(filteredMatches = computeFilteredMatches(updated))
        }
        syncPool(forceRefresh = false)
        loadLeagues(point, _uiState.value.radiusKm)
    }

    fun searchArea(lat: Double, lng: Double) {
        val areaPoint = GeoPoint(
            latitude = lat,
            longitude = lng,
            label = "Kartenbereich",
        )
        selectLocation(areaPoint)
    }

    fun setRadius(radiusKm: Double) {
        val clamped = radiusKm.coerceIn(5.0, 100.0)
        viewModelScope.launch {
            preferencesRepository.setDefaultRadiusKm(clamped.toInt())
        }
        updateFilterState { it.copy(radiusKm = clamped) }
        syncPool(forceRefresh = false)
    }

    fun setDatePreset(preset: DatePreset) {
        updateFilterState {
            it.copy(
                datePreset = preset,
                customDateFrom = if (preset == DatePreset.CUSTOM) it.customDateFrom else null,
                customDateTo = if (preset == DatePreset.CUSTOM) it.customDateTo else null,
            )
        }
        syncPool(forceRefresh = false)
    }

    fun setOnlyUpcoming(onlyUpcoming: Boolean) {
        updateFilterState { it.copy(onlyUpcoming = onlyUpcoming) }
    }

    fun setOnlyFollowedTeams(onlyFollowed: Boolean) {
        updateFilterState { it.copy(onlyFollowedTeams = onlyFollowed) }
        if (onlyFollowed) {
            fetchRemoteTeamMatchesIfNeeded()
        }
    }

    fun toggleGender(gender: String) {
        updateFilterState { current ->
            val next = current.selectedGenders.toMutableSet()
            if (!next.add(gender)) next.remove(gender)
            current.copy(selectedGenders = next)
        }
    }

    fun toggleAgeClass(ageClass: String) {
        updateFilterState { current ->
            val next = current.selectedAgeClasses.toMutableSet()
            if (!next.add(ageClass)) next.remove(ageClass)
            current.copy(selectedAgeClasses = next)
        }
    }

    fun toggleSkillLevel(skillLevel: String) {
        updateFilterState { current ->
            val next = current.selectedSkillLevels.toMutableSet()
            if (!next.add(skillLevel)) next.remove(skillLevel)
            current.copy(selectedSkillLevels = next)
        }
    }

    fun toggleLeague(leagueId: Int) {
        updateFilterState { current ->
            val next = current.selectedLeagueIds.toMutableSet()
            if (!next.add(leagueId)) next.remove(leagueId)
            current.copy(selectedLeagueIds = next)
        }
    }

    fun setTeamQuery(query: String) {
        val trimmed = query.trim()
        updateFilterState {
            it.copy(
                teamQuery = trimmed,
                teamSuggestions = emptyList(),
                datePreset = if (trimmed.isNotEmpty()) DatePreset.ALL else it.datePreset,
            )
        }
        if (trimmed.isNotEmpty()) {
            fetchRemoteTeamMatchesIfNeeded()
        } else {
            remoteTeamMatches = emptyList()
            updateFilterState { it }
        }
    }

    fun resetFilters() {
        remoteTeamMatches = emptyList()
        viewModelScope.launch {
            preferencesRepository.setDefaultRadiusKm(UserPreferences.DEFAULT_RADIUS_KM)
        }
        updateFilterState {
            it.copy(
                radiusKm = UserPreferences.DEFAULT_RADIUS_KM.toDouble(),
                datePreset = DatePreset.WEEKEND,
                customDateFrom = null,
                customDateTo = null,
                onlyUpcoming = true,
                onlyFollowedTeams = false,
                selectedGenders = emptySet(),
                selectedAgeClasses = emptySet(),
                selectedSkillLevels = emptySet(),
                selectedLeagueIds = emptySet(),
                teamQuery = "",
            )
        }
    }

    fun refresh() {
        syncPool(forceRefresh = true)
        val state = _uiState.value
        loadLeagues(state.location, state.radiusKm)
        if (state.teamQuery.isNotBlank() || state.onlyFollowedTeams) {
            fetchRemoteTeamMatchesIfNeeded()
        }
    }

    fun toggleFollowTeam(team: Team, currentlyFollowed: Boolean) {
        viewModelScope.launch {
            matchesRepository.toggleFollowTeam(team, currentlyFollowed)
        }
    }

    fun focusVenue(venueId: Int?) {
        _uiState.update { it.copy(focusedVenueId = venueId) }
    }

    fun searchPlaces(query: String) {
        placeSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(placeSuggestions = emptyList(), isSearchingPlaces = false) }
            return
        }

        placeSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingPlaces = true) }
            delay(SEARCH_DEBOUNCE_MS)
            val loc = _uiState.value.location
            val results = locationSearchService.searchPlaces(
                query = trimmed,
                biasLat = loc.latitude,
                biasLng = loc.longitude,
            )
            _uiState.update {
                it.copy(
                    placeSuggestions = results,
                    isSearchingPlaces = false,
                )
            }
        }
    }

    fun searchTeams(query: String) {
        teamSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(teamSuggestions = emptyList(), isSearchingTeams = false) }
            return
        }

        teamSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingTeams = true) }
            delay(SEARCH_DEBOUNCE_MS)
            val results = matchesRepository.getTeamSuggestions(trimmed).getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    teamSuggestions = results,
                    isSearchingTeams = false,
                )
            }
        }
    }

    fun clearSearchSuggestions() {
        placeSearchJob?.cancel()
        teamSearchJob?.cancel()
        _uiState.update {
            it.copy(
                placeSuggestions = emptyList(),
                teamSuggestions = emptyList(),
                isSearchingPlaces = false,
                isSearchingTeams = false,
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun updateFilterState(transform: (RadarUiState) -> RadarUiState) {
        _uiState.update { current ->
            val updated = transform(current)
            updated.copy(filteredMatches = computeFilteredMatches(updated))
        }
    }

    private fun syncPool(forceRefresh: Boolean) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val state = _uiState.value
            val (dateFrom, dateTo) = resolveDateRange(state)
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val outcome = matchesRepository.syncMasterpool(
                lat = state.location.latitude,
                lng = state.location.longitude,
                requestedRadiusKm = state.radiusKm,
                dateFrom = dateFrom,
                dateTo = dateTo,
                forceRefresh = forceRefresh,
            )

            _uiState.update { current ->
                val updated = current.copy(
                    allPoolMatches = outcome.matches,
                    isLoading = false,
                    isFromCache = outcome.fromCache,
                    errorMessage = outcome.errorMessage,
                )
                updated.copy(filteredMatches = computeFilteredMatches(updated))
            }
        }
    }

    private fun fetchRemoteTeamMatchesIfNeeded() {
        val state = _uiState.value
        val teamQuery = state.teamQuery.takeIf { it.isNotBlank() }
        val teamIds = if (state.onlyFollowedTeams) state.followedTeamIds.toList() else emptyList()
        if (teamQuery == null && teamIds.isEmpty()) return

        remoteTeamMatchesJob?.cancel()
        remoteTeamMatchesJob = viewModelScope.launch {
            val result = matchesRepository.searchMatchesByTeam(
                teamQuery = teamQuery,
                teamIds = teamIds,
                lat = state.location.latitude,
                lng = state.location.longitude,
            )
            result.onSuccess { fetched ->
                remoteTeamMatches = fetched
                _uiState.update { current ->
                    current.copy(filteredMatches = computeFilteredMatches(current))
                }
            }
        }
    }

    private fun loadLeagues(location: GeoPoint, radiusKm: Double) {
        viewModelScope.launch {
            matchesRepository.getLeagues(
                lat = location.latitude,
                lng = location.longitude,
                radiusKm = radiusKm.coerceAtLeast(50.0),
            ).onSuccess { leagues ->
                _uiState.update { it.copy(availableLeagues = leagues) }
            }
        }
    }

    private fun resolveDateRange(state: RadarUiState): Pair<String?, String?> =
        if (state.datePreset == DatePreset.CUSTOM) {
            state.customDateFrom to state.customDateTo
        } else {
            MatchQueryEngine.resolveDatePreset(state.datePreset)
        }

    private fun computeFilteredMatches(state: RadarUiState): List<Match> {
        val (dateFrom, dateTo) = resolveDateRange(state)
        val teamIds = if (state.onlyFollowedTeams) state.followedTeamIds.toList() else emptyList()

        if (state.onlyFollowedTeams && teamIds.isEmpty()) {
            return emptyList()
        }

        val combinedPool = if (remoteTeamMatches.isEmpty()) {
            state.allPoolMatches
        } else {
            val byId = LinkedHashMap<Int, Match>(state.allPoolMatches.size + remoteTeamMatches.size)
            for (match in state.allPoolMatches) {
                byId[match.id] = match
            }
            for (match in remoteTeamMatches) {
                byId.putIfAbsent(match.id, match)
            }
            byId.values.toList()
        }

        val query = NearbyMatchesQuery(
            dateFrom = dateFrom,
            dateTo = dateTo,
            teamQuery = state.teamQuery.takeIf { it.isNotBlank() },
            teamIds = teamIds,
            lat = state.location.latitude,
            lng = state.location.longitude,
            radiusKm = state.radiusKm,
            leagueIds = state.selectedLeagueIds.toList(),
            genders = state.selectedGenders.toList(),
            ageClasses = state.selectedAgeClasses.toList(),
            skillLevels = state.selectedSkillLevels.toList(),
            onlyUpcoming = state.onlyUpcoming,
        )

        return MatchQueryEngine.evaluateMatchesQuery(
            matches = combinedPool,
            query = query,
        )
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 250L
    }
}
