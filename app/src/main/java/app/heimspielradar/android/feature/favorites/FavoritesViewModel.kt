package app.heimspielradar.android.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.heimspielradar.android.core.data.MatchesRepository
import app.heimspielradar.android.core.domain.model.FollowedTeam
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.TeamSuggestion
import app.heimspielradar.android.core.domain.query.MatchQueryEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FavoritesUiState(
    val followedTeams: List<FollowedTeam> = emptyList(),
    val upcomingMatches: List<Match> = emptyList(),
    val isLoadingMatches: Boolean = false,
    val matchesError: String? = null,
    val searchQuery: String = "",
    val searchResults: List<TeamSuggestion> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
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

private data class FollowedMatchesState(
    val remoteMatches: List<Match> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val matchesRepository: MatchesRepository,
) : ViewModel() {

    private val searchState = MutableStateFlow(SearchState())
    private val followedMatchesState = MutableStateFlow(FollowedMatchesState())
    private val statusMessage = MutableStateFlow<String?>(null)
    private var searchJob: Job? = null
    private var manualRefreshJob: Job? = null

    val uiState: StateFlow<FavoritesUiState> = combine(
        matchesRepository.observeFollowedTeams(),
        matchesRepository.observeCachedMatches(),
        followedMatchesState,
        searchState,
        statusMessage,
    ) { followedTeams, cachedMatches, remoteState, search, message ->
        val followedIds = followedTeams.map { it.teamId }.toSet()
        val upcomingMatches = if (followedIds.isEmpty()) {
            emptyList()
        } else {
            val cutoff = MatchQueryEngine.getUpcomingCutoffBerlin()
            val mergedById = LinkedHashMap<Int, Match>()
            for (match in cachedMatches) {
                if (match.homeTeam.id in followedIds || match.guestTeam.id in followedIds) {
                    mergedById[match.id] = match
                }
            }
            for (match in remoteState.remoteMatches) {
                if (match.homeTeam.id in followedIds || match.guestTeam.id in followedIds) {
                    mergedById[match.id] = match
                }
            }
            mergedById.values
                .filter { MatchQueryEngine.isMatchUpcoming(it, cutoff) }
                .sortedWith(MatchQueryEngine::compareMatchesChronologically)
        }

        FavoritesUiState(
            followedTeams = followedTeams,
            upcomingMatches = upcomingMatches,
            isLoadingMatches = remoteState.isLoading,
            matchesError = remoteState.errorMessage,
            searchQuery = search.query,
            searchResults = search.results,
            isSearching = search.isSearching,
            searchError = search.error,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FavoritesUiState(),
    )

    init {
        viewModelScope.launch {
            matchesRepository.observeFollowedTeamIds()
                .map { it.sorted() }
                .distinctUntilChanged()
                .collectLatest { ids ->
                    if (ids.isEmpty()) {
                        followedMatchesState.value = FollowedMatchesState()
                    } else {
                        fetchFollowedMatches(ids)
                    }
                }
        }
    }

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
            statusMessage.value = "${suggestion.name} zu Favoriten hinzugefügt."
        }
    }

    fun unfollowTeam(teamId: Int) {
        viewModelScope.launch {
            matchesRepository.unfollowTeam(teamId)
        }
    }

    fun refreshFollowedMatches() {
        val ids = uiState.value.followedTeamIds.sorted()
        if (ids.isEmpty()) return
        manualRefreshJob?.cancel()
        manualRefreshJob = viewModelScope.launch {
            fetchFollowedMatches(ids)
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    private suspend fun fetchFollowedMatches(teamIds: List<Int>) {
        followedMatchesState.value = followedMatchesState.value.copy(
            isLoading = true,
            errorMessage = null,
        )
        matchesRepository.searchMatchesByTeam(teamIds = teamIds)
            .onSuccess { matches ->
                followedMatchesState.value = FollowedMatchesState(
                    remoteMatches = matches,
                    isLoading = false,
                    errorMessage = null,
                )
            }
            .onFailure { error ->
                followedMatchesState.value = followedMatchesState.value.copy(
                    isLoading = false,
                    errorMessage = error.localizedMessage
                        ?: "Kommende Spiele konnten nicht aktualisiert werden.",
                )
            }
    }
}
