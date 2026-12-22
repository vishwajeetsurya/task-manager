package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmMath
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Reusable goal time horizon selector supporting 30 / 60 / 90 presets plus a validated
 * Custom horizon (1..1825 days) kept bidirectionally synced with a DatePickerDialog.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GoalHorizonSelector(
    baseDate: LocalDate,
    isCustomMode: Boolean,
    horizonDays: Int,
    customDaysText: String,
    isCustomDaysError: Boolean,
    onSelectPreset: (Int) -> Unit,
    onSelectCustom: () -> Unit,
    onCustomDaysTextChange: (String) -> Unit,
    onTargetDatePicked: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "goal_horizon"
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
    )

    val effectiveDays = if (isCustomMode) {
        customDaysText.toIntOrNull()?.takeIf { AlarmMath.isValidGoalHorizonDays(it) } ?: horizonDays
    } else {
        horizonDays
    }
    val previewTargetDate = remember(baseDate, effectiveDays) {
        AlarmMath.syncTargetDateFromDays(baseDate, effectiveDays)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.goal_horizon_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(30, 60, 90).forEach { days ->
                FilterChip(
                    selected = !isCustomMode && horizonDays == days,
                    onClick = { onSelectPreset(days) },
                    label = { Text(stringResource(R.string.goal_horizon_days, days)) },
                    colors = chipColors,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_$days")
                )
            }
            FilterChip(
                selected = isCustomMode,
                onClick = onSelectCustom,
                label = { Text(stringResource(R.string.goal_horizon_custom)) },
                colors = chipColors,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_custom")
            )
        }

        AnimatedVisibility(visible = isCustomMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = customDaysText,
                    onValueChange = { raw ->
                        onCustomDaysTextChange(raw.filter(Char::isDigit).take(4))
                    },
                    label = { Text(stringResource(R.string.goal_horizon_custom_days_label)) },
                    isError = isCustomDaysError,
                    supportingText = if (isCustomDaysError) {
                        { Text(stringResource(R.string.goal_horizon_custom_error)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${testTagPrefix}_custom_days_input")
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .testTag("${testTagPrefix}_pick_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = " ${stringResource(R.string.goal_horizon_pick_date)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Text(
            text = "${stringResource(R.string.field_target_date)}: ${previewTargetDate.format(dateFormatter)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showDatePicker) {
        val minEpochMs = remember(baseDate) {
            baseDate.plusDays(AlarmMath.MIN_GOAL_HORIZON_DAYS.toLong())
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val maxEpochMs = remember(baseDate) {
            baseDate.plusDays(AlarmMath.MAX_GOAL_HORIZON_DAYS.toLong())
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val initialEpochMs = remember(previewTargetDate) {
            previewTargetDate.atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
                .coerceIn(minEpochMs, maxEpochMs)
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialEpochMs,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis in minEpochMs..maxEpochMs
            }
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onTargetDatePicked(picked)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_done))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
