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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
        val followedNames = followedTeams.map { it.name.trim().lowercase() }.toSet()

        fun matchesFollowed(match: Match): Boolean =
            match.homeTeam.id in followedIds ||
                match.guestTeam.id in followedIds ||
                match.homeTeam.name.trim().lowercase() in followedNames ||
                match.guestTeam.name.trim().lowercase() in followedNames

        val upcomingMatches = if (followedTeams.isEmpty()) {
            emptyList()
        } else {
            val cutoff = MatchQueryEngine.getUpcomingCutoffBerlin()
            val mergedById = LinkedHashMap<Int, Match>()
            for (match in cachedMatches) {
                if (matchesFollowed(match)) {
                    mergedById[match.id] = match
                }
            }
            for (match in remoteState.remoteMatches) {
                if (matchesFollowed(match)) {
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
            matchesRepository.observeFollowedTeams()
                .distinctUntilChanged()
                .collectLatest { teams ->
                    if (teams.isEmpty()) {
                        followedMatchesState.value = FollowedMatchesState()
                    } else {
                        fetchFollowedMatches(teams)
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
        val teams = uiState.value.followedTeams
        if (teams.isEmpty()) return
        manualRefreshJob?.cancel()
        manualRefreshJob = viewModelScope.launch {
            fetchFollowedMatches(teams)
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    /**
     * Fetches matches by team name (in addition to teamId) because DBB assigns distinct
     * team IDs for cup (Pokal) vs. league competitions for the same club team.
     */
    private suspend fun fetchFollowedMatches(teams: List<FollowedTeam>) {
        followedMatchesState.value = followedMatchesState.value.copy(
            isLoading = true,
            errorMessage = null,
        )

        val results = coroutineScope {
            teams.map { team ->
                async { matchesRepository.searchMatchesByTeam(teamQuery = team.name) }
            }.awaitAll()
        }

        val merged = LinkedHashMap<Int, Match>()
        var firstError: String? = null
        for (result in results) {
            result.onSuccess { matches ->
                for (match in matches) {
                    merged[match.id] = match
                }
            }.onFailure { error ->
                if (firstError == null) {
                    firstError = error.localizedMessage
                }
            }
        }

        if (merged.isEmpty() && firstError != null) {
            followedMatchesState.value = followedMatchesState.value.copy(
                isLoading = false,
                errorMessage = firstError ?: "Kommende Spiele konnten nicht aktualisiert werden.",
            )
        } else {
            followedMatchesState.value = FollowedMatchesState(
                remoteMatches = merged.values.toList(),
                isLoading = false,
                errorMessage = null,
            )
        }
    }
}
