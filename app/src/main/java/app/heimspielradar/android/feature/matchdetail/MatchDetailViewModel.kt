package app.heimspielradar.android.feature.matchdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.heimspielradar.android.core.data.MatchesRepository
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.MatchReminder
import app.heimspielradar.android.core.domain.model.Team
import app.heimspielradar.android.feature.reminders.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MatchDetailUiState(
    val isLoading: Boolean = true,
    val match: Match? = null,
    val errorMessage: String? = null,
    val followedTeamIds: Set<Int> = emptySet(),
    val activeReminder: MatchReminder? = null,
    val feedbackMessage: String? = null,
) {
    val isHomeTeamFollowed: Boolean
        get() = match?.homeTeam?.id?.let { it in followedTeamIds } ?: false

    val isGuestTeamFollowed: Boolean
        get() = match?.guestTeam?.id?.let { it in followedTeamIds } ?: false
}

private data class MatchLoadState(
    val isLoading: Boolean = true,
    val match: Match? = null,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MatchDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val matchesRepository: MatchesRepository,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {

    private val matchIdFlow = MutableStateFlow<Int?>(savedStateHandle.get<Int>("matchId"))
    private val loadState = MutableStateFlow(MatchLoadState())
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private val reminderFlow = matchIdFlow.flatMapLatest { matchId ->
        if (matchId == null) flowOf(null)
        else matchesRepository.observeReminderForMatch(matchId)
    }

    val uiState: StateFlow<MatchDetailUiState> = combine(
        loadState,
        matchesRepository.observeFollowedTeamIds(),
        reminderFlow,
        feedbackMessage,
    ) { load, followedIds, reminder, message ->
        MatchDetailUiState(
            isLoading = load.isLoading,
            match = load.match,
            errorMessage = load.errorMessage,
            followedTeamIds = followedIds,
            activeReminder = reminder,
            feedbackMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MatchDetailUiState(),
    )

    init {
        matchIdFlow.value?.let { fetchMatch(it) }
    }

    fun loadMatch(matchId: Int) {
        if (matchIdFlow.value == matchId && loadState.value.match?.id == matchId) return
        matchIdFlow.value = matchId
        fetchMatch(matchId)
    }

    fun retry() {
        val currentId = matchIdFlow.value ?: return
        fetchMatch(currentId)
    }

    private fun fetchMatch(matchId: Int) {
        viewModelScope.launch {
            loadState.value = MatchLoadState(isLoading = true)
            matchesRepository.getMatchById(matchId)
                .onSuccess { match ->
                    loadState.value = MatchLoadState(
                        isLoading = false,
                        match = match,
                        errorMessage = null,
                    )
                }
                .onFailure { error ->
                    loadState.value = MatchLoadState(
                        isLoading = false,
                        match = null,
                        errorMessage = error.localizedMessage ?: "Spiel konnte nicht geladen werden.",
                    )
                }
        }
    }

    fun toggleFollowTeam(team: Team) {
        val currentlyFollowed = team.id in uiState.value.followedTeamIds
        viewModelScope.launch {
            matchesRepository.toggleFollowTeam(team, currentlyFollowed)
        }
    }

    fun setReminder(offsetMinutes: Int) {
        val match = uiState.value.match ?: return
        val reminder = ReminderScheduler.buildReminder(match, offsetMinutes)
        if (reminder == null) {
            feedbackMessage.value = "Für dieses Spiel ist keine Tip-off-Zeit hinterlegt."
            return
        }

        val now = System.currentTimeMillis()
        if (reminder.triggerAtEpochMs <= now) {
            feedbackMessage.value = "Dieser Erinnerungszeitpunkt liegt bereits in der Vergangenheit."
            return
        }

        viewModelScope.launch {
            matchesRepository.saveReminder(reminder)
            val scheduled = reminderScheduler.schedule(reminder, now)
            feedbackMessage.value = if (scheduled) {
                "Erinnerung (${ReminderScheduler.offsetLabel(offsetMinutes)} vorher) aktiviert."
            } else {
                "Erinnerung konnte nicht geplant werden."
            }
        }
    }

    fun clearReminder() {
        val matchId = matchIdFlow.value ?: uiState.value.match?.id ?: return
        viewModelScope.launch {
            reminderScheduler.cancel(matchId)
            matchesRepository.deleteReminder(matchId)
            feedbackMessage.value = "Erinnerung entfernt."
        }
    }

    fun clearFeedbackMessage() {
        feedbackMessage.value = null
    }
}
