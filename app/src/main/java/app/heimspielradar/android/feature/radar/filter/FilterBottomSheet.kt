package app.heimspielradar.android.feature.radar.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.heimspielradar.android.core.domain.model.DatePreset
import app.heimspielradar.android.feature.radar.RadarUiState
import kotlin.math.roundToInt

private val DATE_PRESET_OPTIONS: List<Pair<DatePreset, String>> = listOf(
    DatePreset.TODAY to "Heute",
    DatePreset.TOMORROW to "Morgen",
    DatePreset.WEEKEND to "Wochenende",
    DatePreset.NEXT_WEEKEND to "Nächstes WE",
    DatePreset.ALL to "Alle",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    uiState: RadarUiState,
    onSetRadius: (Double) -> Unit,
    onSetDatePreset: (DatePreset) -> Unit,
    onSetOnlyUpcoming: (Boolean) -> Unit,
    onSetOnlyFollowedTeams: (Boolean) -> Unit,
    onToggleGender: (String) -> Unit,
    onToggleAgeClass: (String) -> Unit,
    onToggleSkillLevel: (String) -> Unit,
    onToggleLeague: (Int) -> Unit,
    onResetFilters: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Filter",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = onResetFilters) {
                    Text(text = "Zurücksetzen")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Radius slider (5..100 km)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Umkreis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${uiState.radiusKm.roundToInt()} km",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = uiState.radiusKm.toFloat().coerceIn(5f, 100f),
                        onValueChange = { value ->
                            val snapped = ((value / 5f).roundToInt() * 5).coerceIn(5, 100)
                            onSetRadius(snapped.toDouble())
                        },
                        valueRange = 5f..100f,
                        steps = 18,
                    )
                }

                // Date preset chips
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Zeitraum",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DATE_PRESET_OPTIONS.forEach { (preset, label) ->
                            FilterChip(
                                selected = uiState.datePreset == preset,
                                onClick = { onSetDatePreset(preset) },
                                label = { Text(text = label) },
                            )
                        }
                    }
                }

                // Toggles
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterSwitchRow(
                        title = "Nur anstehende Spiele",
                        subtitle = "Beendete Spiele ausblenden",
                        checked = uiState.onlyUpcoming,
                        onCheckedChange = onSetOnlyUpcoming,
                    )
                    FilterSwitchRow(
                        title = "Nur gefolgte Teams",
                        subtitle = if (uiState.followedTeamIds.isEmpty()) {
                            "Noch keine Teams gefolgt"
                        } else {
                            "${uiState.followedTeamIds.size} gefolgte Teams"
                        },
                        checked = uiState.onlyFollowedTeams,
                        onCheckedChange = onSetOnlyFollowedTeams,
                    )
                }

                // Geschlecht
                val genders = uiState.availableGenders
                if (genders.isNotEmpty()) {
                    ChipFilterSection(
                        title = "Geschlecht",
                        options = genders,
                        selected = uiState.selectedGenders,
                        onToggle = onToggleGender,
                    )
                }

                // Altersklasse
                val ageClasses = uiState.availableAgeClasses
                if (ageClasses.isNotEmpty()) {
                    ChipFilterSection(
                        title = "Altersklasse",
                        options = ageClasses,
                        selected = uiState.selectedAgeClasses,
                        onToggle = onToggleAgeClass,
                    )
                }

                // Spielklasse
                val skillLevels = uiState.availableSkillLevels
                if (skillLevels.isNotEmpty()) {
                    ChipFilterSection(
                        title = "Spielklasse",
                        options = skillLevels,
                        selected = uiState.selectedSkillLevels,
                        onToggle = onToggleSkillLevel,
                    )
                }

                // Ligen (optional, if loaded)
                val leagues = uiState.availableLeagues
                if (leagues.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Ligen",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            leagues.take(20).forEach { league ->
                                FilterChip(
                                    selected = league.id in uiState.selectedLeagueIds,
                                    onClick = { onToggleLeague(league.id) },
                                    label = { Text(text = league.name) },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Footer buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onResetFilters,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = "Zurücksetzen")
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = "Anwenden (${uiState.filteredMatches.size})")
                }
            }
        }
    }
}

@Composable
private fun FilterSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFilterSection(
    title: String,
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option in selected,
                    onClick = { onToggle(option) },
                    label = { Text(text = option) },
                )
            }
        }
    }
}
