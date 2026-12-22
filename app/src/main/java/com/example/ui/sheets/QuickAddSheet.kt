package com.example.ui.sheets

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmMath
import com.example.data.local.entity.DailyReflectionEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.GoalCategory
import com.example.data.model.HabitFrequency
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.ReminderMode
import com.example.data.model.TaskPriority
import com.example.data.repository.TimeBlock
import com.example.data.repository.UdayaRepository
import com.example.ui.components.GoalHorizonSelector
import com.example.ui.components.ReminderModePicker
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

enum class QuickAddType { TASK, HABIT, GOAL, REFLECTION }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddSheet(
    initialType: QuickAddType,
    defaultDate: LocalDate,
    existingReflection: DailyReflectionEntity?,
    editingTask: TaskWithRecurrence? = null,
    availableGoals: List<GoalEntity> = emptyList(),
    onDismiss: () -> Unit,
    onCreateTask: (
        title: String,
        notes: String,
        dueDate: LocalDate?,
        dueTime: LocalTime?,
        endTime: LocalTime?,
        priority: TaskPriority,
        estimatedMinutes: Int,
        category: String,
        recurrence: RecurrenceFrequency?,
        daysOfWeekMask: Int,
        goalId: String?,
        reminderMode: ReminderMode
    ) -> Unit,
    onUpdateTask: (
        existingTask: TaskEntity,
        title: String,
        notes: String,
        dueDate: LocalDate?,
        dueTime: LocalTime?,
        endTime: LocalTime?,
        priority: TaskPriority,
        estimatedMinutes: Int,
        category: String,
        recurrence: RecurrenceFrequency?,
        daysOfWeekMask: Int,
        goalId: String?,
        reminderMode: ReminderMode
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onCreateHabit: (
        title: String,
        description: String,
        targetCount: Int,
        unit: String,
        frequency: HabitFrequency,
        targetDaysPerWeek: Int,
        daysOfWeekMask: Int,
        reminderTime: LocalTime?,
        reminderMode: ReminderMode
    ) -> Unit,
    onCreateGoal: (String, String, String, LocalDate?, String?, Int) -> Unit,
    onSaveReflection: (LocalDate, Int, Int, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditingTask = editingTask != null
    var selectedType by remember(initialType, editingTask) {
        mutableStateOf(if (isEditingTask) QuickAddType.TASK else initialType)
    }

    // Shared / Task state
    var title by remember(editingTask) { mutableStateOf(editingTask?.task?.title.orEmpty()) }
    var notes by remember(editingTask) { mutableStateOf(editingTask?.task?.notes.orEmpty()) }
    var category by remember(editingTask) { mutableStateOf(editingTask?.task?.category.orEmpty()) }
    var priority by remember(editingTask) { mutableStateOf(editingTask?.task?.priority ?: TaskPriority.MEDIUM) }
    var startTime by remember(editingTask) { mutableStateOf(editingTask?.task?.dueTime) }
    var endTime by remember(editingTask) { mutableStateOf(editingTask?.task?.endTime) }
    var taskReminderMode by remember(editingTask) {
        mutableStateOf(editingTask?.task?.reminderMode ?: ReminderMode.OFF)
    }
    var selectedTimeBlock by remember(editingTask) {
        mutableStateOf(UdayaRepository.timeBlockFor(editingTask?.task?.dueTime))
    }
    var durationText by remember(editingTask) { mutableStateOf((editingTask?.task?.estimatedMinutes ?: 15).toString()) }
    var recurrence by remember(editingTask) { mutableStateOf(editingTask?.recurrenceRule?.frequency) }
    var selectedGoalId by remember(editingTask) { mutableStateOf(editingTask?.task?.goalId) }
    var selectedDays by remember(editingTask) {
        mutableStateOf(
            editingTask?.recurrenceRule?.daysOfWeekMask?.let { UdayaRepository.daysFromMask(it) }
                ?: setOf(defaultDate.dayOfWeek)
        )
    }
    val taskHasExtraDetails = editingTask != null && (
        editingTask.task.notes.isNotBlank() ||
            editingTask.task.category.isNotBlank() ||
            editingTask.task.priority != TaskPriority.MEDIUM ||
            editingTask.task.estimatedMinutes != 15 ||
            editingTask.task.endTime != null ||
            editingTask.task.goalId != null ||
            editingTask.recurrenceRule != null ||
            editingTask.task.reminderMode != ReminderMode.OFF
        )
    var showTaskMoreOptions by remember(editingTask) { mutableStateOf(taskHasExtraDetails) }
    var showTitleError by remember { mutableStateOf(false) }

    // Habit state
    val defaultUnit = stringResource(R.string.default_unit_times)
    var targetCountText by remember { mutableStateOf("1") }
    var unitText by remember { mutableStateOf(defaultUnit) }
    var habitFrequency by remember { mutableStateOf(HabitFrequency.DAILY) }
    var habitDays by remember { mutableStateOf(DayOfWeek.entries.toSet()) }
    var habitReminderTime by remember { mutableStateOf<LocalTime?>(null) }
    var habitReminderMode by remember { mutableStateOf(ReminderMode.OFF) }
    var showHabitMoreOptions by remember { mutableStateOf(false) }

    // Goal state
    var goalCategory by remember { mutableStateOf(GoalCategory.PERSONAL) }
    var isCustomGoalHorizon by remember { mutableStateOf(false) }
    var goalHorizonDays by remember { mutableIntStateOf(30) }
    var customGoalDaysText by remember { mutableStateOf("30") }
    var showCustomGoalDaysError by remember { mutableStateOf(false) }
    var firstMilestone by remember { mutableStateOf("") }
    var showGoalMoreOptions by remember { mutableStateOf(false) }

    // Reflection state
    var mood by remember(existingReflection) { mutableIntStateOf(existingReflection?.mood ?: 4) }
    var energy by remember(existingReflection) { mutableIntStateOf(existingReflection?.energy ?: 3) }
    var gratitude by remember(existingReflection) { mutableStateOf(existingReflection?.gratitudeText.orEmpty()) }
    var highlights by remember(existingReflection) { mutableStateOf(existingReflection?.highlightsText.orEmpty()) }
    var tomorrowFocus by remember(existingReflection) { mutableStateOf(existingReflection?.tomorrowFocusText.orEmpty()) }

    val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val locale = Locale.getDefault()
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
    )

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
                text = stringResource(if (isEditingTask) R.string.edit_task_title else R.string.quick_add_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Type selector chips (hidden when editing existing task)
            if (!isEditingTask) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickAddType.entries.forEach { type ->
                        val labelRes = when (type) {
                            QuickAddType.TASK -> R.string.type_task
                            QuickAddType.HABIT -> R.string.type_habit
                            QuickAddType.GOAL -> R.string.type_goal
                            QuickAddType.REFLECTION -> R.string.type_reflection
                        }
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                showTitleError = false
                            },
                            label = { Text(stringResource(labelRes)) },
                            colors = chipColors,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_add_type_${type.name.lowercase()}")
                        )
                    }
                }
            }

            if (selectedType != QuickAddType.REFLECTION) {
                val titleLabelRes = when (selectedType) {
                    QuickAddType.TASK -> R.string.form_task_title_label
                    QuickAddType.HABIT -> R.string.form_habit_name_label
                    QuickAddType.GOAL -> R.string.form_goal_title_label
                    QuickAddType.REFLECTION -> R.string.field_title
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) showTitleError = false
                    },
                    label = { Text(stringResource(titleLabelRes)) },
                    isError = showTitleError,
                    supportingText = if (showTitleError) {
                        { Text(stringResource(R.string.error_title_required)) }
                    } else null,
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_title_input")
                )
            }

            when (selectedType) {
                QuickAddType.TASK -> {
                    // Always-visible calm Time Slot selector
                    Text(
                        text = stringResource(R.string.form_time_slot_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val slots = listOf(
                            TimeBlock.MORNING to R.string.block_morning,
                            TimeBlock.AFTERNOON to R.string.block_afternoon,
                            TimeBlock.EVENING to R.string.block_evening,
                            TimeBlock.ANYTIME to R.string.block_anytime
                        )
                        slots.forEach { (block, labelRes) ->
                            FilterChip(
                                selected = selectedTimeBlock == block,
                                onClick = {
                                    selectedTimeBlock = block
                                    startTime = if (block == TimeBlock.ANYTIME) {
                                        null
                                    } else {
                                        UdayaRepository.defaultStartTimeFor(block)
                                    }
                                    if (block == TimeBlock.ANYTIME) {
                                        endTime = null
                                        taskReminderMode = ReminderMode.OFF
                                    }
                                },
                                label = { Text(stringResource(labelRes)) },
                                colors = chipColors,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("task_slot_${block.name.lowercase()}")
                            )
                        }
                    }

                    if (startTime != null) {
                        ReminderModePicker(
                            selectedMode = taskReminderMode,
                            onModeChange = { taskReminderMode = it },
                            testTagPrefix = "task_reminder_mode"
                        )
                    }

                    // Compact summary chips when collapsed and user has extra options set
                    if (!showTaskMoreOptions) {
                        val summaryParts = buildList {
                            startTime?.let { add(it.format(timeFormatter)) }
                            val dur = durationText.toIntOrNull() ?: 15
                            if (dur != 15) add("${dur}m")
                            if (priority != TaskPriority.MEDIUM) add(priority.name.lowercase().replaceFirstChar(Char::uppercase))
                            if (category.isNotBlank()) add(category)
                            recurrence?.let { add(it.name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)) }
                        }
                        if (summaryParts.isNotEmpty()) {
                            Text(
                                text = summaryParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Progressive Disclosure Toggle
                    MoreOptionsToggleRow(
                        expanded = showTaskMoreOptions,
                        onToggle = { showTaskMoreOptions = !showTaskMoreOptions },
                        testTag = "task_more_options_toggle"
                    )

                    AnimatedVisibility(visible = showTaskMoreOptions) {
                        UdayaCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // Exact Start / End time
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = startTime != null,
                                        onClick = {
                                            val init = startTime ?: LocalTime.of(8, 0)
                                            TimePickerDialog(context, { _, h, m ->
                                                val picked = LocalTime.of(h, m)
                                                startTime = picked
                                                selectedTimeBlock = UdayaRepository.timeBlockFor(picked)
                                            }, init.hour, init.minute, false).show()
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                                        label = {
                                            Text(
                                                startTime?.format(timeFormatter)
                                                    ?: stringResource(R.string.field_start_time)
                                            )
                                        },
                                        colors = chipColors,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                    FilterChip(
                                        selected = endTime != null,
                                        onClick = {
                                            val init = endTime ?: startTime?.plusMinutes(30) ?: LocalTime.of(8, 30)
                                            TimePickerDialog(context, { _, h, m ->
                                                endTime = LocalTime.of(h, m)
                                            }, init.hour, init.minute, false).show()
                                        },
                                        label = {
                                            Text(
                                                endTime?.format(timeFormatter)
                                                    ?: stringResource(R.string.field_end_time)
                                            )
                                        },
                                        colors = chipColors,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                    if (startTime != null || endTime != null) {
                                        UdayaButton(
                                            text = stringResource(R.string.field_clear_time),
                                            onClick = {
                                                startTime = null
                                                endTime = null
                                                taskReminderMode = ReminderMode.OFF
                                                selectedTimeBlock = TimeBlock.ANYTIME
                                            },
                                            variant = UdayaButtonVariant.TEXT
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = category,
                                        onValueChange = { category = it },
                                        label = { Text(stringResource(R.string.field_category)) },
                                        singleLine = true,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = durationText,
                                        onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                                        label = { Text(stringResource(R.string.field_duration_min)) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.field_priority),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TaskPriority.entries.forEach { p ->
                                        val labelRes = when (p) {
                                            TaskPriority.LOW -> R.string.priority_low
                                            TaskPriority.MEDIUM -> R.string.priority_medium
                                            TaskPriority.HIGH -> R.string.priority_high
                                        }
                                        FilterChip(
                                            selected = priority == p,
                                            onClick = { priority = p },
                                            label = { Text(stringResource(labelRes)) },
                                            colors = chipColors,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.field_recurrence),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val options = listOf(
                                        null to R.string.recurrence_none,
                                        RecurrenceFrequency.DAILY to R.string.recurrence_daily,
                                        RecurrenceFrequency.WEEKLY to R.string.recurrence_weekly,
                                        RecurrenceFrequency.CUSTOM_DAYS to R.string.recurrence_custom
                                    )
                                    options.forEach { (freq, labelRes) ->
                                        FilterChip(
                                            selected = recurrence == freq,
                                            onClick = { recurrence = freq },
                                            label = { Text(stringResource(labelRes)) },
                                            colors = chipColors,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }

                                if (recurrence == RecurrenceFrequency.CUSTOM_DAYS) {
                                    Text(
                                        text = stringResource(R.string.field_select_days),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        DayOfWeek.entries.forEach { day ->
                                            val isSelected = day in selectedDays
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    selectedDays = if (isSelected && selectedDays.size > 1) {
                                                        selectedDays - day
                                                    } else {
                                                        selectedDays + day
                                                    }
                                                },
                                                label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                                                colors = chipColors,
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                }

                                // Optional Goal Link
                                if (availableGoals.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.form_goal_link_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = selectedGoalId == null,
                                            onClick = { selectedGoalId = null },
                                            label = { Text(stringResource(R.string.form_goal_none)) },
                                            colors = chipColors,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                        availableGoals.forEach { goal ->
                                            FilterChip(
                                                selected = selectedGoalId == goal.id,
                                                onClick = { selectedGoalId = goal.id },
                                                label = {
                                                    Text(
                                                        text = goal.title,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                colors = chipColors,
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = { Text(stringResource(R.string.field_notes)) },
                                    maxLines = 3,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                QuickAddType.HABIT -> {
                    Text(
                        text = stringResource(R.string.habit_frequency_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = habitFrequency == HabitFrequency.DAILY,
                            onClick = { habitFrequency = HabitFrequency.DAILY },
                            label = { Text(stringResource(R.string.habit_freq_daily)) },
                            colors = chipColors,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = habitFrequency == HabitFrequency.WEEKLY,
                            onClick = { habitFrequency = HabitFrequency.WEEKLY },
                            label = { Text(stringResource(R.string.habit_freq_weekly)) },
                            colors = chipColors,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }

                    MoreOptionsToggleRow(
                        expanded = showHabitMoreOptions,
                        onToggle = { showHabitMoreOptions = !showHabitMoreOptions },
                        testTag = "habit_more_options_toggle"
                    )

                    AnimatedVisibility(visible = showHabitMoreOptions) {
                        UdayaCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (habitFrequency == HabitFrequency.WEEKLY) {
                                    Text(
                                        text = stringResource(R.string.habit_scheduled_days_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        DayOfWeek.entries.forEach { day ->
                                            val picked = day in habitDays
                                            FilterChip(
                                                selected = picked,
                                                onClick = {
                                                    habitDays = if (picked && habitDays.size > 1) habitDays - day else habitDays + day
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
                                        value = unitText,
                                        onValueChange = { unitText = it },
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
                                        selected = habitReminderTime != null,
                                        onClick = {
                                            val init = habitReminderTime ?: LocalTime.of(7, 30)
                                            TimePickerDialog(context, { _, h, m ->
                                                habitReminderTime = LocalTime.of(h, m)
                                                if (habitReminderMode == ReminderMode.OFF) {
                                                    habitReminderMode = ReminderMode.NOTIFICATION
                                                }
                                            }, init.hour, init.minute, false).show()
                                        },
                                        leadingIcon = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
                                        label = {
                                            Text(
                                                habitReminderTime?.format(timeFormatter)
                                                    ?: stringResource(R.string.habit_reminder_set)
                                            )
                                        },
                                        colors = chipColors,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                    if (habitReminderTime != null) {
                                        UdayaButton(
                                            text = stringResource(R.string.habit_reminder_off),
                                            onClick = {
                                                habitReminderTime = null
                                                habitReminderMode = ReminderMode.OFF
                                            },
                                            variant = UdayaButtonVariant.TEXT
                                        )
                                    }
                                }

                                if (habitReminderTime != null) {
                                    ReminderModePicker(
                                        selectedMode = habitReminderMode,
                                        onModeChange = { habitReminderMode = it },
                                        testTagPrefix = "habit_reminder_mode"
                                    )
                                }

                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = { Text(stringResource(R.string.field_notes)) },
                                    maxLines = 2,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                QuickAddType.GOAL -> {
                    GoalHorizonSelector(
                        baseDate = defaultDate,
                        isCustomMode = isCustomGoalHorizon,
                        horizonDays = goalHorizonDays,
                        customDaysText = customGoalDaysText,
                        isCustomDaysError = showCustomGoalDaysError,
                        onSelectPreset = { days ->
                            isCustomGoalHorizon = false
                            goalHorizonDays = days
                            customGoalDaysText = days.toString()
                            showCustomGoalDaysError = false
                        },
                        onSelectCustom = {
                            isCustomGoalHorizon = true
                            customGoalDaysText = goalHorizonDays.toString()
                            showCustomGoalDaysError = false
                        },
                        onCustomDaysTextChange = { text ->
                            customGoalDaysText = text
                            val parsed = text.toIntOrNull()
                            if (AlarmMath.isValidGoalHorizonDays(parsed)) {
                                goalHorizonDays = parsed!!
                                showCustomGoalDaysError = false
                            } else {
                                showCustomGoalDaysError = text.isNotEmpty()
                            }
                        },
                        onTargetDatePicked = { picked ->
                            val syncedDays = AlarmMath.syncDaysFromTargetDate(defaultDate, picked)
                            isCustomGoalHorizon = true
                            goalHorizonDays = syncedDays
                            customGoalDaysText = syncedDays.toString()
                            showCustomGoalDaysError = false
                        },
                        testTagPrefix = "quick_goal_horizon"
                    )

                    Text(
                        text = stringResource(R.string.field_category),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val categories = listOf(
                            GoalCategory.CAREER to R.string.goal_category_career,
                            GoalCategory.FITNESS to R.string.goal_category_fitness,
                            GoalCategory.LEARNING to R.string.goal_category_learning,
                            GoalCategory.PERSONAL to R.string.goal_category_personal
                        )
                        categories.forEach { (cat, labelRes) ->
                            FilterChip(
                                selected = goalCategory == cat,
                                onClick = { goalCategory = cat },
                                label = { Text(stringResource(labelRes)) },
                                colors = chipColors,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    MoreOptionsToggleRow(
                        expanded = showGoalMoreOptions,
                        onToggle = { showGoalMoreOptions = !showGoalMoreOptions },
                        testTag = "goal_quick_more_options_toggle"
                    )

                    AnimatedVisibility(visible = showGoalMoreOptions) {
                        UdayaCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = firstMilestone,
                                    onValueChange = { firstMilestone = it },
                                    label = { Text(stringResource(R.string.field_first_milestone)) },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = { Text(stringResource(R.string.field_notes)) },
                                    minLines = 2,
                                    maxLines = 3,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                QuickAddType.REFLECTION -> {
                    UdayaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${stringResource(R.string.field_mood)}: $mood / 5",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = mood.toFloat(),
                                onValueChange = { mood = it.roundToInt().coerceIn(1, 5) },
                                valueRange = 1f..5f,
                                steps = 3
                            )
                            Text(
                                text = "${stringResource(R.string.field_energy)}: $energy / 5",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = energy.toFloat(),
                                onValueChange = { energy = it.roundToInt().coerceIn(1, 5) },
                                valueRange = 1f..5f,
                                steps = 3
                            )
                        }
                    }
                    OutlinedTextField(
                        value = gratitude,
                        onValueChange = { gratitude = it },
                        label = { Text(stringResource(R.string.field_gratitude)) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = highlights,
                        onValueChange = { highlights = it },
                        label = { Text(stringResource(R.string.field_highlights)) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tomorrowFocus,
                        onValueChange = { tomorrowFocus = it },
                        label = { Text(stringResource(R.string.field_tomorrow_focus)) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                        when (selectedType) {
                            QuickAddType.TASK -> {
                                if (title.isBlank()) {
                                    showTitleError = true
                                } else {
                                    val duration = durationText.toIntOrNull()?.coerceAtLeast(1) ?: 15
                                    val mask = UdayaRepository.dayOfWeekMask(selectedDays)
                                    val effectiveTaskReminder = if (startTime != null) taskReminderMode else ReminderMode.OFF
                                    if (editingTask != null) {
                                        onUpdateTask(
                                            editingTask.task,
                                            title,
                                            notes,
                                            editingTask.task.dueDate ?: defaultDate,
                                            startTime,
                                            endTime,
                                            priority,
                                            duration,
                                            category,
                                            recurrence,
                                            mask,
                                            selectedGoalId,
                                            effectiveTaskReminder
                                        )
                                    } else {
                                        onCreateTask(
                                            title,
                                            notes,
                                            defaultDate,
                                            startTime,
                                            endTime,
                                            priority,
                                            duration,
                                            category,
                                            recurrence,
                                            mask,
                                            selectedGoalId,
                                            effectiveTaskReminder
                                        )
                                    }
                                    onDismiss()
                                }
                            }
                            QuickAddType.HABIT -> {
                                if (title.isBlank()) {
                                    showTitleError = true
                                } else {
                                    val count = targetCountText.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                    val mask = if (habitFrequency == HabitFrequency.DAILY) 127 else UdayaRepository.dayOfWeekMask(habitDays)
                                    val daysPerWeek = if (habitFrequency == HabitFrequency.DAILY) 7 else habitDays.size
                                    val effectiveHabitReminder = if (habitReminderTime != null) habitReminderMode else ReminderMode.OFF
                                    onCreateHabit(title, notes, count, unitText, habitFrequency, daysPerWeek, mask, habitReminderTime, effectiveHabitReminder)
                                    onDismiss()
                                }
                            }
                            QuickAddType.GOAL -> {
                                if (title.isBlank()) {
                                    showTitleError = true
                                } else {
                                    val resolvedDays = if (isCustomGoalHorizon) {
                                        val parsed = customGoalDaysText.toIntOrNull()
                                        if (!AlarmMath.isValidGoalHorizonDays(parsed)) {
                                            showCustomGoalDaysError = true
                                            return@UdayaButton
                                        }
                                        parsed!!
                                    } else {
                                        goalHorizonDays
                                    }
                                    val resolvedTargetDate = AlarmMath.syncTargetDateFromDays(defaultDate, resolvedDays)
                                    onCreateGoal(
                                        title,
                                        notes,
                                        goalCategory.name,
                                        resolvedTargetDate,
                                        firstMilestone.takeIf { it.isNotBlank() },
                                        resolvedDays
                                    )
                                    onDismiss()
                                }
                            }
                            QuickAddType.REFLECTION -> {
                                onSaveReflection(defaultDate, mood, energy, gratitude, highlights, tomorrowFocus)
                                onDismiss()
                            }
                        }
                    },
                    variant = UdayaButtonVariant.PRIMARY,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_save_button")
                )
            }
        }
    }
}

@Composable
internal fun MoreOptionsToggleRow(
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onToggle,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(if (expanded) R.string.form_fewer_options else R.string.form_more_options),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
