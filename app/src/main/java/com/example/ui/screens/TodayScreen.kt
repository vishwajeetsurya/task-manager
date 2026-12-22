package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.entity.HabitWithLogs
import com.example.data.local.entity.TaskWithRecurrence
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.rounded.ChevronRight
import com.example.data.repository.RoutineSuggestion
import com.example.data.repository.TimeBlock
import com.example.data.repository.UdayaRepository
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import com.example.ui.components.UdayaEmptyState
import com.example.ui.components.UdayaProgressRing
import com.example.ui.components.UdayaSectionHeader
import com.example.ui.components.UdayaTaskRow
import com.example.ui.state.UdayaUiState
import com.example.ui.theme.UdayaThemeExtras
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun TodayScreen(
    state: UdayaUiState,
    onToggleTask: (String) -> Unit,
    onEditTask: (TaskWithRecurrence) -> Unit,
    onSkipTask: (String, String) -> Unit,
    onUnskipTask: (String) -> Unit,
    onArchiveTask: (String) -> Unit,
    onRestoreTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onReorderTasks: (List<String>) -> Unit,
    onIncrementHabit: (String) -> Unit,
    onToggleHabit: (String) -> Unit,
    onOpenQuickAdd: () -> Unit,
    onOpenReflection: () -> Unit,
    onOpenFocusTimer: () -> Unit,
    onApplySuggestionShorter: (RoutineSuggestion) -> Unit = {},
    onApplySuggestionMove: (RoutineSuggestion) -> Unit = {},
    onApplySuggestionSplit: (RoutineSuggestion, String, String) -> Unit = { _, _, _ -> },
    onDismissSuggestion: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val counters = state.todayCounters
    val greetingRes = when (LocalTime.now().hour) {
        in 4..11 -> R.string.greeting_morning
        in 12..16 -> R.string.greeting_afternoon
        else -> R.string.greeting_evening
    }
    val greetingBase = stringResource(greetingRes)
    val greeting = if (state.preferences.displayName.isNotBlank()) {
        "$greetingBase, ${state.preferences.displayName}"
    } else {
        greetingBase
    }
    val formattedDate = state.today.format(
        DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())
    )
    val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    val extended = UdayaThemeExtras.colors

    var showArchivedTasks by remember { mutableStateOf(false) }
    var skipTargetTask by remember { mutableStateOf<TaskWithRecurrence?>(null) }
    var skipReasonText by remember { mutableStateOf("") }

    // Drag-to-reorder state within a time block
    var draggingTaskId by remember { mutableStateOf<String?>(null) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Editorial Dawn Hero Banner
        item(key = "dawn_hero") {
            Box(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_dawn_hero_1797872971345),
                    contentDescription = stringResource(R.string.cd_dawn_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xD9123B35),
                                    Color(0x88123B35),
                                    Color(0x22123B35)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(color = Color(0x33F5B85B), shape = CircleShape) {
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFDF5E6),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Column {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color(0xFFF7F5EF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE0ECE9)
                        )
                    }
                }
            }
        }

        // Gentle non-blocking prompt for existing onboarded users whose display name is blank
        if (state.preferences.displayName.isBlank()) {
            item(key = "missing_name_prompt") {
                UdayaCard(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .testTag("today_missing_name_card"),
                    onClick = onOpenSettings,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.today_missing_name_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.today_missing_name_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        UdayaButton(
                            text = stringResource(R.string.today_missing_name_cta),
                            onClick = onOpenSettings,
                            variant = UdayaButtonVariant.TONAL,
                            modifier = Modifier.testTag("today_missing_name_button")
                        )
                    }
                }
            }
        }

        // Daily Rhythm Summary Card with Progress Ring + Completed / Pending / Skipped counters
        item(key = "today_summary") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    UdayaProgressRing(
                        progress = counters.progress,
                        modifier = Modifier.size(80.dp),
                        strokeWidth = 8.dp,
                        indicatorColor = if (counters.total > 0 && counters.progress >= 1f) {
                            extended.success
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    ) {
                        Text(
                            text = "${(counters.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.today_summary_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            SummaryCounterPill(
                                value = counters.completed,
                                label = stringResource(R.string.counter_completed),
                                color = extended.success
                            )
                            SummaryCounterPill(
                                value = counters.pending,
                                label = stringResource(R.string.counter_pending),
                                color = MaterialTheme.colorScheme.primary
                            )
                            SummaryCounterPill(
                                value = counters.skipped,
                                label = stringResource(R.string.counter_skipped),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        // Shortcut Chips Row: Focus Mode + Reflection + Active/Archived
        item(key = "shortcut_chips") {
            LazyRow(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AssistChip(
                        onClick = onOpenFocusTimer,
                        label = { Text(stringResource(R.string.chip_focus_mode)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            leadingIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = null,
                        modifier = Modifier.testTag("today_focus_chip")
                    )
                }
                item {
                    AssistChip(
                        onClick = onOpenReflection,
                        label = {
                            Text(
                                if (state.todayReflection != null) {
                                    stringResource(R.string.reflection_saved_label)
                                } else {
                                    stringResource(R.string.section_reflection_today)
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.AutoStories,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            leadingIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = null,
                        modifier = Modifier.testTag("today_reflection_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = !showArchivedTasks,
                        onClick = { showArchivedTasks = false },
                        label = { Text(stringResource(R.string.chip_active_tasks)) }
                    )
                }
                item {
                    FilterChip(
                        selected = showArchivedTasks,
                        onClick = { showArchivedTasks = true },
                        label = { Text(stringResource(R.string.chip_archived_tasks)) }
                    )
                }
            }
        }

        // Calm, Offline Smart Routine Suggestions (never auto-modifies tasks)
        if (!showArchivedTasks && state.routineSuggestions.isNotEmpty()) {
            items(
                items = state.routineSuggestions,
                key = { "suggestion_${it.key}" }
            ) { suggestion ->
                RoutineSuggestionCard(
                    suggestion = suggestion,
                    onShorter = { onApplySuggestionShorter(suggestion) },
                    onMoveSlot = { onApplySuggestionMove(suggestion) },
                    onSplit = { part1, part2 -> onApplySuggestionSplit(suggestion, part1, part2) },
                    onDismiss = { onDismissSuggestion(suggestion.key) },
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }

        if (showArchivedTasks) {
            if (state.archivedTasks.isEmpty()) {
                item(key = "archived_empty") {
                    UdayaEmptyState(
                        title = stringResource(R.string.empty_archived_tasks),
                        body = stringResource(R.string.empty_archived_tasks_body),
                        icon = Icons.Outlined.Schedule,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            } else {
                items(state.archivedTasks, key = { "arch_${it.task.id}" }) { taskItem ->
                    val timeRange = formatTimeRange(taskItem.task.dueTime, taskItem.task.endTime, timeFormatter)
                    UdayaTaskRow(
                        title = taskItem.task.title,
                        isCompleted = taskItem.task.isCompleted,
                        priority = taskItem.task.priority,
                        isArchived = true,
                        notes = taskItem.task.notes,
                        timeLabel = timeRange,
                        durationMinutes = taskItem.task.estimatedMinutes,
                        categoryLabel = taskItem.task.category.takeIf { it.isNotBlank() },
                        isRecurring = taskItem.recurrenceRule != null,
                        onToggle = {},
                        onRestore = { onRestoreTask(taskItem.task.id) },
                        onDelete = { onDeleteTask(taskItem.task.id) },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }
        } else if (state.todayActiveHabits.isEmpty() && state.todayTasks.isEmpty()) {
            item(key = "empty_today") {
                UdayaEmptyState(
                    title = stringResource(R.string.empty_today_title),
                    body = stringResource(R.string.empty_today_body),
                    illustrationRes = R.drawable.img_empty_dawn_1797872973127,
                    illustrationContentDescription = stringResource(R.string.cd_empty_illustration),
                    actionLabel = stringResource(R.string.empty_today_cta),
                    onActionClick = onOpenQuickAdd,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        } else {
            // Today's Habits Strip
            if (state.todayActiveHabits.isNotEmpty()) {
                item(key = "habits_header") {
                    UdayaSectionHeader(
                        title = stringResource(R.string.section_habits_today),
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
                item(key = "habits_strip") {
                    LazyRow(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.todayActiveHabits, key = { it.habit.id }) { habitWithLogs ->
                            TodayHabitMiniCard(
                                item = habitWithLogs,
                                today = state.today,
                                onToggle = { onToggleHabit(habitWithLogs.habit.id) },
                                onIncrement = { onIncrementHabit(habitWithLogs.habit.id) }
                            )
                        }
                    }
                }
            }

            // Morning / Afternoon / Evening / Anytime grouped tasks
            val orderedBlocks = listOf(
                TimeBlock.MORNING,
                TimeBlock.AFTERNOON,
                TimeBlock.EVENING,
                TimeBlock.ANYTIME
            )
            val grouped = state.todayTasksByBlock
            orderedBlocks.forEach { block ->
                val blockTasks = grouped[block].orEmpty()
                if (blockTasks.isNotEmpty()) {
                    item(key = "block_header_${block.name}") {
                        val (labelRes, icon) = when (block) {
                            TimeBlock.MORNING -> R.string.block_morning to Icons.Outlined.WbTwilight
                            TimeBlock.AFTERNOON -> R.string.block_afternoon to Icons.Outlined.WbSunny
                            TimeBlock.EVENING -> R.string.block_evening to Icons.Outlined.NightsStay
                            TimeBlock.ANYTIME -> R.string.block_anytime to Icons.Outlined.Schedule
                        }
                        Row(
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${blockTasks.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    itemsIndexed(
                        items = blockTasks,
                        key = { _, item -> item.task.id }
                    ) { index, taskItem ->
                        val log = UdayaRepository.getTaskLogForDate(taskItem, state.taskLogs, state.today)
                        val isDone = UdayaRepository.isTaskCompletedOnDate(taskItem, state.taskLogs, state.today)
                        val isSkipped = UdayaRepository.isTaskSkippedOnDate(taskItem, state.taskLogs, state.today)
                        val isDragging = draggingTaskId == taskItem.task.id
                        val timeRange = formatTimeRange(taskItem.task.dueTime, taskItem.task.endTime, timeFormatter)

                        UdayaTaskRow(
                            title = taskItem.task.title,
                            isCompleted = isDone,
                            isSkipped = isSkipped,
                            skipReason = if (isSkipped) log?.note else null,
                            priority = taskItem.task.priority,
                            notes = taskItem.task.notes,
                            timeLabel = timeRange,
                            durationMinutes = taskItem.task.estimatedMinutes,
                            categoryLabel = taskItem.task.category.takeIf { it.isNotBlank() },
                            isRecurring = taskItem.recurrenceRule != null,
                            showDragHandle = state.todayTasks.size > 1,
                            onDragStart = {
                                draggingTaskId = taskItem.task.id
                                dragAccumulatedY = 0f
                            },
                            onDragDelta = { deltaY ->
                                dragAccumulatedY += deltaY
                                val threshold = 110f
                                if (dragAccumulatedY > threshold && index < blockTasks.lastIndex) {
                                    val fullList = state.todayTasks.map { it.task.id }.toMutableList()
                                    val fromIdx = fullList.indexOf(taskItem.task.id)
                                    val swapIdx = fullList.indexOf(blockTasks[index + 1].task.id)
                                    if (fromIdx >= 0 && swapIdx >= 0) {
                                        val tmp = fullList[fromIdx]
                                        fullList[fromIdx] = fullList[swapIdx]
                                        fullList[swapIdx] = tmp
                                        onReorderTasks(fullList)
                                    }
                                    dragAccumulatedY = 0f
                                } else if (dragAccumulatedY < -threshold && index > 0) {
                                    val fullList = state.todayTasks.map { it.task.id }.toMutableList()
                                    val fromIdx = fullList.indexOf(taskItem.task.id)
                                    val swapIdx = fullList.indexOf(blockTasks[index - 1].task.id)
                                    if (fromIdx >= 0 && swapIdx >= 0) {
                                        val tmp = fullList[fromIdx]
                                        fullList[fromIdx] = fullList[swapIdx]
                                        fullList[swapIdx] = tmp
                                        onReorderTasks(fullList)
                                    }
                                    dragAccumulatedY = 0f
                                }
                            },
                            onDragEnd = {
                                draggingTaskId = null
                                dragAccumulatedY = 0f
                            },
                            onToggle = { onToggleTask(taskItem.task.id) },
                            onEdit = { onEditTask(taskItem) },
                            onSkip = {
                                skipReasonText = ""
                                skipTargetTask = taskItem
                            },
                            onUnskip = { onUnskipTask(taskItem.task.id) },
                            onArchive = { onArchiveTask(taskItem.task.id) },
                            onDelete = { onDeleteTask(taskItem.task.id) },
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .zIndex(if (isDragging) 10f else 0f)
                                .graphicsLayer {
                                    scaleX = if (isDragging) 1.02f else 1f
                                    scaleY = if (isDragging) 1.02f else 1f
                                    shadowElevation = if (isDragging) 12f else 0f
                                }
                        )
                    }
                }
            }
        }

        // Evening Check-in / Daily Reflection Card
        item(key = "evening_reflection_card") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .testTag("today_evening_reflection_card"),
                onClick = onOpenReflection,
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                borderColor = null,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AutoStories,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.todayReflection != null) {
                                stringResource(R.string.reflection_saved_label)
                            } else {
                                stringResource(R.string.reflection_evening_card_title)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = stringResource(R.string.reflection_evening_card_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.action_reflect),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }

    // Skip Task Dialog with optional reason
    skipTargetTask?.let { target ->
        AlertDialog(
            onDismissRequest = { skipTargetTask = null },
            title = { Text(stringResource(R.string.skip_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.skip_dialog_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = skipReasonText,
                        onValueChange = { skipReasonText = it },
                        label = { Text(stringResource(R.string.skip_reason_label)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                UdayaButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { skipTargetTask = null },
                    variant = UdayaButtonVariant.TEXT
                )
            },
            confirmButton = {
                UdayaButton(
                    text = stringResource(R.string.action_skip_task),
                    onClick = {
                        onSkipTask(target.task.id, skipReasonText)
                        skipTargetTask = null
                    },
                    variant = UdayaButtonVariant.SECONDARY
                )
            }
        )
    }
}

@Composable
private fun SummaryCounterPill(
    value: Int,
    label: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun formatTimeRange(
    start: LocalTime?,
    end: LocalTime?,
    formatter: DateTimeFormatter
): String? = when {
    start != null && end != null -> "${start.format(formatter)} – ${end.format(formatter)}"
    start != null -> start.format(formatter)
    else -> null
}

@Composable
private fun TodayHabitMiniCard(
    item: HabitWithLogs,
    today: java.time.LocalDate,
    onToggle: () -> Unit,
    onIncrement: () -> Unit
) {
    val log = item.logs.firstOrNull { it.date == today }
    val done = log?.completedCount ?: 0
    val target = item.habit.targetCount.coerceAtLeast(1)
    val isComplete = log?.isCompleted == true
    val streak = UdayaRepository.computeHabitStreak(item.logs, today, item.habit)
    val extended = UdayaThemeExtras.colors

    UdayaCard(
        modifier = Modifier.width(164.dp),
        onClick = if (target > 1) onIncrement else onToggle,
        containerColor = if (isComplete) extended.successContainer else MaterialTheme.colorScheme.surface,
        borderColor = if (isComplete) extended.success.copy(alpha = 0.4f) else extended.cardBorder,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            UdayaProgressRing(
                progress = done.toFloat() / target,
                modifier = Modifier.size(38.dp),
                strokeWidth = 4.dp,
                indicatorColor = if (isComplete) extended.success else MaterialTheme.colorScheme.primary
            ) {
                if (isComplete) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = extended.success,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = "$done",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            IconButton(
                onClick = if (target > 1) onIncrement else onToggle
            ) {
                Icon(
                    imageVector = if (isComplete) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = stringResource(
                        if (target > 1) R.string.cd_increment_habit else R.string.cd_toggle_habit
                    ),
                    tint = if (isComplete) extended.success else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.habit.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isComplete) extended.onSuccessContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (streak > 0) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = if (target > 1) {
                    stringResource(R.string.habit_progress_format, done, target, item.habit.unit)
                } else {
                    stringResource(R.string.streak_days, streak)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isComplete) {
                    extended.onSuccessContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineSuggestionCard(
    suggestion: RoutineSuggestion,
    onShorter: () -> Unit,
    onMoveSlot: () -> Unit,
    onSplit: (String, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val slotLabel = when (suggestion.suggestedNextSlot) {
        TimeBlock.MORNING -> stringResource(R.string.block_morning)
        TimeBlock.AFTERNOON -> stringResource(R.string.block_afternoon)
        TimeBlock.EVENING -> stringResource(R.string.block_evening)
        TimeBlock.ANYTIME -> stringResource(R.string.block_anytime)
    }
    val part1Title = stringResource(R.string.suggestion_split_part1, suggestion.task.task.title)
    val part2Title = stringResource(R.string.suggestion_split_part2, suggestion.task.task.title)

    UdayaCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.suggestion_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.suggestion_card_title, suggestion.task.task.title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.suggestion_card_body, suggestion.skipCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = onShorter,
                    label = {
                        Text(stringResource(R.string.suggestion_action_shorter, suggestion.suggestedMinutes))
                    }
                )
                AssistChip(
                    onClick = onMoveSlot,
                    label = {
                        Text(stringResource(R.string.suggestion_action_move, slotLabel))
                    }
                )
                AssistChip(
                    onClick = { onSplit(part1Title, part2Title) },
                    label = { Text(stringResource(R.string.suggestion_action_split)) }
                )
                AssistChip(
                    onClick = onDismiss,
                    label = { Text(stringResource(R.string.suggestion_action_dismiss)) }
                )
            }
        }
    }
}

