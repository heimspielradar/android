package app.heimspielradar.android.feature.radar

import app.heimspielradar.android.core.domain.model.DatePreset
import app.heimspielradar.android.core.domain.model.GeoPoint
import app.heimspielradar.android.core.domain.model.League
import app.heimspielradar.android.core.domain.model.MapThemeMode
import app.heimspielradar.android.core.domain.model.Match
import app.heimspielradar.android.core.domain.model.TeamSuggestion
import app.heimspielradar.android.core.preferences.UserPreferences

data class RadarUiState(
    val allPoolMatches: List<Match> = emptyList(),
    val filteredMatches: List<Match> = emptyList(),
    val location: GeoPoint = UserPreferences.DEFAULT_LOCATION,
    val userLocation: GeoPoint? = null,
    val radiusKm: Double = UserPreferences.DEFAULT_RADIUS_KM.toDouble(),
    val datePreset: DatePreset = DatePreset.WEEKEND,
    val customDateFrom: String? = null,
    val customDateTo: String? = null,
    val onlyUpcoming: Boolean = true,
    val onlyFollowedTeams: Boolean = false,
    val selectedGenders: Set<String> = emptySet(),
    val selectedAgeClasses: Set<String> = emptySet(),
    val selectedSkillLevels: Set<String> = emptySet(),
    val selectedLeagueIds: Set<Int> = emptySet(),
    val teamQuery: String = "",
    val followedTeamIds: Set<Int> = emptySet(),
    val availableLeagues: List<League> = emptyList(),
    val isLoading: Boolean = false,
    val isLocating: Boolean = false,
    val isFromCache: Boolean = false,
    val errorMessage: String? = null,
    val focusedVenueId: Int? = null,
    val mapThemeMode: MapThemeMode = MapThemeMode.FOLLOW_SYSTEM,
    val showRadiusCircle: Boolean = true,
    val onboardingCompleted: Boolean? = null,
    val placeSuggestions: List<GeoPoint> = emptyList(),
    val teamSuggestions: List<TeamSuggestion> = emptyList(),
    val isSearchingPlaces: Boolean = false,
    val isSearchingTeams: Boolean = false,
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (radiusKm != UserPreferences.DEFAULT_RADIUS_KM.toDouble()) count++
            if (datePreset != DatePreset.WEEKEND) count++
            if (!onlyUpcoming) count++
            if (onlyFollowedTeams) count++
            if (teamQuery.isNotBlank()) count++
            count += selectedGenders.size
            count += selectedAgeClasses.size
            count += selectedSkillLevels.size
            count += selectedLeagueIds.size
            return count
        }

    val availableGenders: List<String>
        get() = buildSet {
            availableLeagues.forEach { league ->
                league.geschlecht?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            }
            allPoolMatches.forEach { match ->
                match.league?.geschlecht?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            }
        }.sorted()

    val availableAgeClasses: List<String>
        get() = buildSet {
            availableLeagues.forEach { league ->
                league.akName?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            }
            allPoolMatches.forEach { match ->
                match.league?.akName?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            }
        }.sorted()

    val availableSkillLevels: List<String>
        get() = buildSet {
            availableLeagues.forEach { league ->
                league.skName?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            }
            allPoolMatches.forEach { match ->
                match.league?.skName?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            }
        }.sorted()
}
