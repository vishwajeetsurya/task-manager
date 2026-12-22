package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.HabitWithLogs
import com.example.data.model.HabitFrequency
import com.example.data.repository.UdayaRepository
import com.example.ui.components.UdayaCard
import com.example.ui.components.UdayaEmptyState
import com.example.ui.components.UdayaProgressRing
import com.example.ui.state.UdayaUiState
import com.example.ui.theme.UdayaThemeExtras
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HabitsScreen(
    state: UdayaUiState,
    onIncrementHabit: (String) -> Unit,
    onToggleHabit: (String) -> Unit,
    onEditHabit: (HabitWithLogs) -> Unit,
    onSetArchived: (String, Boolean) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onCreateHabitClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showArchived by remember { mutableStateOf(false) }
    val list = if (showArchived) state.archivedHabits else state.activeHabits
    val currentMonth = YearMonth.from(state.today)
    val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "habits_filter_row") {
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = !showArchived,
                    onClick = { showArchived = false },
                    label = { Text(stringResource(R.string.filter_active)) },
                    modifier = Modifier.testTag("habits_filter_active")
                )
                FilterChip(
                    selected = showArchived,
                    onClick = { showArchived = true },
                    label = { Text(stringResource(R.string.filter_archived)) },
                    modifier = Modifier.testTag("habits_filter_archived")
                )
            }
        }

        if (list.isEmpty()) {
            item(key = "habits_empty") {
                UdayaEmptyState(
                    title = stringResource(R.string.empty_habits_title),
                    body = stringResource(R.string.empty_habits_body),
                    icon = Icons.Outlined.SelfImprovement,
                    actionLabel = if (!showArchived) stringResource(R.string.empty_habits_cta) else null,
                    onActionClick = if (!showArchived) onCreateHabitClick else null,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        } else {
            items(list, key = { it.habit.id }) { item ->
                HabitTrackerCard(
                    item = item,
                    today = state.today,
                    month = currentMonth,
                    timeFormatter = timeFormatter,
                    showArchived = showArchived,
                    onIncrement = { onIncrementHabit(item.habit.id) },
                    onToggle = { onToggleHabit(item.habit.id) },
                    onEdit = { onEditHabit(item) },
                    onToggleArchive = { onSetArchived(item.habit.id, !showArchived) },
                    onDelete = { onDeleteHabit(item.habit.id) },
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }
    }
}

@Composable
private fun HabitTrackerCard(
    item: HabitWithLogs,
    today: LocalDate,
    month: YearMonth,
    timeFormatter: DateTimeFormatter,
    showArchived: Boolean,
    onIncrement: () -> Unit,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var calendarExpanded by remember { mutableStateOf(false) }
    val logToday = item.logs.firstOrNull { it.date == today }
    val count = logToday?.completedCount ?: 0
    val target = item.habit.targetCount.coerceAtLeast(1)
    val isComplete = logToday?.isCompleted == true
    val streak = UdayaRepository.computeHabitStreak(item.logs, today, item.habit)
    val consistency = UdayaRepository.computeHabitMonthlyConsistency(item.habit, item.logs, month, today)
    val extended = UdayaThemeExtras.colors

    UdayaCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = if (isComplete) {
            extended.successContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UdayaProgressRing(
                progress = count.toFloat() / target,
                modifier = Modifier.size(54.dp),
                strokeWidth = 6.dp,
                indicatorColor = if (isComplete) extended.success else MaterialTheme.colorScheme.primary
            ) {
                if (isComplete) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = extended.success,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.habit.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.habit_progress_format, count, target, item.habit.unit),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.habit_consistency_label, consistency),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.streak_days, streak),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.habit.frequency == HabitFrequency.WEEKLY) {
                        Text(
                            text = stringResource(R.string.habit_weekly_target_format, item.habit.targetDaysPerWeek),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item.habit.reminderTime?.let { rTime ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = stringResource(R.string.cd_habit_reminder),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = rTime.format(timeFormatter),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (!showArchived) {
                IconButton(onClick = if (target > 1) onIncrement else onToggle) {
                    Icon(
                        imageVector = if (isComplete) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = stringResource(
                            if (target > 1) R.string.cd_increment_habit else R.string.cd_toggle_habit
                        ),
                        tint = if (isComplete) extended.success else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Action strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { calendarExpanded = !calendarExpanded }) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = stringResource(R.string.cd_habit_calendar),
                    tint = if (calendarExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (!showArchived) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.action_edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(onClick = onToggleArchive) {
                Icon(
                    imageVector = if (showArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    contentDescription = stringResource(
                        if (showArchived) R.string.action_restore else R.string.action_archive
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Expandable Monthly Completion Calendar
        AnimatedVisibility(visible = calendarExpanded) {
            HabitMonthlyCalendar(
                item = item,
                month = month,
                today = today
            )
        }
    }
}

@Composable
private fun HabitMonthlyCalendar(
    item: HabitWithLogs,
    month: YearMonth,
    today: LocalDate
) {
    val extended = UdayaThemeExtras.colors
    val completedDates = remember(item.logs) {
        item.logs.filter { it.isCompleted }.map { it.date }.toSet()
    }
    val locale = Locale.getDefault()
    val monthLabel = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
    val consistency = UdayaRepository.computeHabitMonthlyConsistency(item.habit, item.logs, month, today)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = monthLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${stringResource(R.string.habit_consistency_this_month)}: $consistency%",
                style = MaterialTheme.typography.labelSmall,
                color = extended.success
            )
        }

        // Weekday headers
        Row(modifier = Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach { dow ->
                Text(
                    text = dow.getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val firstOfMonth = month.atDay(1)
        val leadingEmpty = firstOfMonth.dayOfWeek.value - 1
        val totalDays = month.lengthOfMonth()
        val cellCount = ((leadingEmpty + totalDays + 6) / 7) * 7

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (week in 0 until (cellCount / 7)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0..6) {
                        val dayNum = week * 7 + col - leadingEmpty + 1
                        if (dayNum in 1..totalDays) {
                            val date = month.atDay(dayNum)
                            val isDone = date in completedDates
                            val isScheduled = UdayaRepository.isHabitScheduledOnDate(item.habit, date)
                            val isFuture = date.isAfter(today)
                            val bgColor = when {
                                isDone -> extended.success
                                isFuture -> Color.Transparent
                                isScheduled -> MaterialTheme.colorScheme.surfaceVariant
                                else -> Color.Transparent
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bgColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$dayNum",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = when {
                                        isDone -> extended.onSuccess
                                        date == today -> MaterialTheme.colorScheme.primary
                                        isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
