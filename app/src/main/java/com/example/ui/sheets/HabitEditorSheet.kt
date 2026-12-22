package com.example.ui.sheets

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.entity.HabitEntity
import com.example.data.model.HabitFrequency
import com.example.data.model.ReminderMode
import com.example.data.repository.UdayaRepository
import com.example.ui.components.ReminderModePicker
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitEditorSheet(
    habit: HabitEntity,
    onDismiss: () -> Unit,
    onSave: (
        existing: HabitEntity,
        title: String,
        description: String,
        targetCount: Int,
        unit: String,
        frequency: HabitFrequency,
        targetDaysPerWeek: Int,
        daysOfWeekMask: Int,
        reminderTime: LocalTime?,
        reminderMode: ReminderMode
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(habit) { mutableStateOf(habit.title) }
    var description by remember(habit) { mutableStateOf(habit.description) }
    var targetCountText by remember(habit) { mutableStateOf(habit.targetCount.toString()) }
    var unit by remember(habit) { mutableStateOf(habit.unit) }
    var frequency by remember(habit) { mutableStateOf(habit.frequency) }
    var selectedDays by remember(habit) {
        mutableStateOf(
            UdayaRepository.daysFromMask(habit.daysOfWeekMask).ifEmpty { DayOfWeek.entries.toSet() }
        )
    }
    var reminderTime by remember(habit) { mutableStateOf(habit.reminderTime) }
    var reminderMode by remember(habit) { mutableStateOf(habit.reminderMode) }
    var showTitleError by remember { mutableStateOf(false) }

    val hasExtras = habit.description.isNotBlank() ||
        habit.targetCount != 1 ||
        habit.reminderTime != null ||
        habit.frequency == HabitFrequency.WEEKLY
    var showMoreOptions by remember(habit) { mutableStateOf(hasExtras) }

    val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val locale = Locale.getDefault()
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
    )

    val showPicker = {
        val init = reminderTime ?: LocalTime.of(7, 30)
        TimePickerDialog(context, { _, h, m ->
            reminderTime = LocalTime.of(h, m)
            if (reminderMode == ReminderMode.OFF) reminderMode = ReminderMode.NOTIFICATION
        }, init.hour, init.minute, false).show()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showPicker()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.habit_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (it.isNotBlank()) showTitleError = false
                },
                label = { Text(stringResource(R.string.form_habit_name_label)) },
                isError = showTitleError,
                supportingText = if (showTitleError) {
                    { Text(stringResource(R.string.error_title_required)) }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(R.string.habit_frequency_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = frequency == HabitFrequency.DAILY,
                    onClick = { frequency = HabitFrequency.DAILY },
                    label = { Text(stringResource(R.string.habit_freq_daily)) },
                    colors = chipColors,
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = frequency == HabitFrequency.WEEKLY,
                    onClick = { frequency = HabitFrequency.WEEKLY },
                    label = { Text(stringResource(R.string.habit_freq_weekly)) },
                    colors = chipColors,
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }

            MoreOptionsToggleRow(
                expanded = showMoreOptions,
                onToggle = { showMoreOptions = !showMoreOptions },
                testTag = "habit_editor_more_options_toggle"
            )

            AnimatedVisibility(visible = showMoreOptions) {
                UdayaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (frequency == HabitFrequency.WEEKLY) {
                            Text(
                                text = stringResource(R.string.habit_scheduled_days_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DayOfWeek.entries.forEach { day ->
                                    val picked = day in selectedDays
                                    FilterChip(
                                        selected = picked,
                                        onClick = {
                                            selectedDays = if (picked && selectedDays.size > 1) selectedDays - day else selectedDays + day
                                        },
                                        label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                                        colors = chipColors,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = targetCountText,
                                onValueChange = { targetCountText = it.filter(Char::isDigit).take(3) },
                                label = { Text(stringResource(R.string.field_target_count)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = unit,
                                onValueChange = { unit = it },
                                label = { Text(stringResource(R.string.field_unit)) },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = reminderTime != null,
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) showPicker() else permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        showPicker()
                                    }
                                },
                                leadingIcon = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
                                label = {
                                    Text(
                                        reminderTime?.format(timeFormatter)
                                            ?: stringResource(R.string.habit_reminder_set)
                                    )
                                },
                                colors = chipColors,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            if (reminderTime != null) {
                                UdayaButton(
                                    text = stringResource(R.string.habit_reminder_off),
                                    onClick = {
                                        reminderTime = null
                                        reminderMode = ReminderMode.OFF
                                    },
                                    variant = UdayaButtonVariant.TEXT
                                )
                            }
                        }

                        if (reminderTime != null) {
                            ReminderModePicker(
                                selectedMode = reminderMode,
                                onModeChange = { reminderMode = it },
                                testTagPrefix = "habit_editor_reminder_mode"
                            )
                        }

                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text(stringResource(R.string.field_notes)) },
                            maxLines = 2,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UdayaButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    variant = UdayaButtonVariant.OUTLINED,
                    modifier = Modifier.weight(1f)
                )
                UdayaButton(
                    text = stringResource(R.string.action_save),
                    onClick = {
                        if (title.isBlank()) {
                            showTitleError = true
                        } else {
                            val count = targetCountText.toIntOrNull()?.coerceAtLeast(1) ?: 1
                            val mask = if (frequency == HabitFrequency.DAILY) 127 else UdayaRepository.dayOfWeekMask(selectedDays)
                            val daysPerWeek = if (frequency == HabitFrequency.DAILY) 7 else selectedDays.size
                            val effectiveMode = if (reminderTime != null) reminderMode else ReminderMode.OFF
                            onSave(habit, title, description, count, unit, frequency, daysPerWeek, mask, reminderTime, effectiveMode)
                            onDismiss()
                        }
                    },
                    variant = UdayaButtonVariant.PRIMARY,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
