package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BrevardConstants
import com.example.model.UserPreferences
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterModalSheet(
    preferences: UserPreferences,
    onToggleInterest: (String) -> Unit,
    onAddCustomInterest: (String) -> Unit,
    onRemoveCustomInterest: (String) -> Unit,
    onToggleCity: (String) -> Unit,
    onSetMatchAll: (Boolean) -> Unit,
    onSetAgeRange: (Long, Long) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customInput by remember { mutableStateOf("") }
    var ageSliderState by remember(preferences.minAge, preferences.maxAge) {
        mutableStateOf(preferences.minAge.toFloat()..preferences.maxAge.toFloat())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.filter_sheet_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.testTag("clear_filters_button")
                ) {
                    Text("Reset all")
                }
            }

            // Match Logic Toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Interest Match Mode",
                    style = MaterialTheme.typography.titleMedium
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !preferences.filterMatchAll,
                        onClick = { onSetMatchAll(false) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("filter_mode_any")
                    ) {
                        Text("Any selected")
                    }
                    SegmentedButton(
                        selected = preferences.filterMatchAll,
                        onClick = { onSetMatchAll(true) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("filter_mode_all")
                    ) {
                        Text("All selected")
                    }
                }
            }

            // Predefined Interests & Hobbies
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Space Coast Interests & Hobbies",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BrevardConstants.PREDEFINED_INTERESTS.forEach { interest ->
                        val isSelected = preferences.selectedFilterInterests.any {
                            it.equals(interest, ignoreCase = true)
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { onToggleInterest(interest) },
                            label = { Text(interest) },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("filter_chip_${interest.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }

            HorizontalDivider()

            // Custom Interests Filter Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Custom Interests & Hobbies",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Add your own niche hobbies to filter Space Coast matches by exactly what you love.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { if (it.length <= 32) customInput = it },
                        placeholder = { Text(stringResource(R.string.add_custom_interest_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_filter_interest_input")
                    )
                    Button(
                        onClick = {
                            if (customInput.isNotBlank()) {
                                onAddCustomInterest(customInput)
                                customInput = ""
                            }
                        },
                        enabled = customInput.trim().length >= 2,
                        modifier = Modifier.testTag("add_custom_filter_interest_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add custom interest")
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                if (preferences.customInterests.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        preferences.customInterests.forEach { custom ->
                            val isSelected = preferences.selectedFilterInterests.any {
                                it.equals(custom, ignoreCase = true)
                            }
                            InputChip(
                                selected = isSelected,
                                onClick = { onToggleInterest(custom) },
                                label = { Text(custom) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Filled.Check, contentDescription = null) }
                                } else null,
                                trailingIcon = {
                                    IconButton(
                                        onClick = { onRemoveCustomInterest(custom) },
                                        modifier = Modifier.padding(0.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove $custom"
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("custom_filter_chip_${custom.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // Brevard County Cities Filter
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Brevard County Cities",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BrevardConstants.BREVARD_CITIES.forEach { city ->
                        val isSelected = preferences.selectedCities.any {
                            it.equals(city, ignoreCase = true)
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { onToggleCity(city) },
                            label = { Text(city) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }

            HorizontalDivider()

            // Age Range Slider (18+)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Age Range (18+)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${ageSliderState.start.roundToInt()} – ${ageSliderState.endInclusive.roundToInt()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                RangeSlider(
                    value = ageSliderState,
                    onValueChange = { ageSliderState = it },
                    onValueChangeFinished = {
                        onSetAgeRange(
                            ageSliderState.start.roundToInt().toLong().coerceIn(18L, 99L),
                            ageSliderState.endInclusive.roundToInt().toLong().coerceIn(18L, 99L)
                        )
                    },
                    valueRange = 18f..75f
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Close")
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apply_filters_button")
                ) {
                    Text("Show Matches")
                }
            }
        }
    }
}
