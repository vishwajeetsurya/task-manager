package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.UdayaRepository
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import com.example.ui.components.UdayaEmptyState
import com.example.ui.components.UdayaSectionHeader
import com.example.ui.components.UdayaTaskRow
import com.example.ui.state.UdayaUiState
import com.example.ui.theme.UdayaThemeExtras
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(
    state: UdayaUiState,
    onSelectDate: (LocalDate) -> Unit,
    onToggleTask: (String, LocalDate) -> Unit,
    onDeleteTask: (String) -> Unit,
    onOpenReflection: (LocalDate) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var displayedMonth by remember { mutableStateOf(YearMonth.from(state.selectedCalendarDate)) }
    val selectedDate = state.selectedCalendarDate
    val locale = Locale.getDefault()
    val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    val selectedDateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMM", locale)
    val extended = UdayaThemeExtras.colors

    val tasksForSelectedDate = remember(state.tasks, selectedDate) {
        state.tasks.filter { UdayaRepository.isTaskScheduledOnDate(it, selectedDate) }
    }
    val habitLogsForSelectedDate = remember(state.habits, selectedDate) {
        state.habits.mapNotNull { hw ->
            val log = hw.logs.firstOrNull { it.date == selectedDate }
            log?.let { hw.habit to it }
        }
    }
    val reflectionForSelectedDate = remember(state.reflections, selectedDate) {
        state.reflections.firstOrNull { it.date == selectedDate }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "calendar_card") {
            UdayaCard(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                // Month navigation row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { displayedMonth = displayedMonth.minusMonths(1) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.calendar_prev_month)
                        )
                    }
                    Text(
                        text = displayedMonth.format(monthFormatter),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { displayedMonth = displayedMonth.plusMonths(1) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.calendar_next_month)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    val orderedDays = listOf(
                        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
                    )
                    orderedDays.forEach { day ->
                        Text(
                            text = day.getDisplayName(TextStyle.NARROW, locale),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Calendar weeks
                val firstOfMonth = displayedMonth.atDay(1)
                val leadingEmpty = firstOfMonth.dayOfWeek.value - 1
                val totalDays = displayedMonth.lengthOfMonth()
                val cellCount = ((leadingEmpty + totalDays + 6) / 7) * 7

                val habitDates = state.habits.flatMap { it.logs }.filter { it.isCompleted }.map { it.date }.toSet()
                val reflectionDates = state.reflections.map { it.date }.toSet()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (week in 0 until (cellCount / 7)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (dow in 0..6) {
                                val index = week * 7 + dow
                                val dayNumber = index - leadingEmpty + 1
                                if (dayNumber in 1..totalDays) {
                                    val date = displayedMonth.atDay(dayNumber)
                                    val isSelected = date == selectedDate
                                    val isToday = date == state.today
                                    val hasTasks = state.tasks.any { UdayaRepository.isTaskScheduledOnDate(it, date) }
                                    val hasHabit = date in habitDates
                                    val hasReflection = date in reflectionDates

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { onSelectDate(date) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$dayNumber",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (hasTasks || hasHabit || hasReflection) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    if (hasHabit) {
                                                        CalendarDot(
                                                            if (isSelected) extended.amberAccent else extended.success
                                                        )
                                                    }
                                                    if (hasTasks) {
                                                        CalendarDot(
                                                            if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                    if (hasReflection) {
                                                        CalendarDot(MaterialTheme.colorScheme.secondary)
                                                    }
                                                }
                                            }
                                        }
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

        // Selected Day Header + Jump Today
        item(key = "agenda_header") {
            UdayaSectionHeader(
                title = selectedDate.format(selectedDateFormatter),
                modifier = Modifier.widthIn(max = 720.dp),
                trailing = if (selectedDate != state.today) {
                    {
                        UdayaButton(
                            text = stringResource(R.string.calendar_jump_today),
                            onClick = {
                                displayedMonth = YearMonth.from(state.today)
                                onSelectDate(state.today)
                            },
                            variant = UdayaButtonVariant.TEXT
                        )
                    }
                } else null
            )
        }

        if (tasksForSelectedDate.isEmpty() && habitLogsForSelectedDate.isEmpty() && reflectionForSelectedDate == null) {
            item(key = "empty_day") {
                UdayaEmptyState(
                    title = stringResource(R.string.empty_calendar_title),
                    body = stringResource(R.string.empty_calendar_body),
                    icon = Icons.Outlined.CalendarToday,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        } else {
            if (tasksForSelectedDate.isNotEmpty()) {
                item(key = "agenda_tasks_label") {
                    Text(
                        text = stringResource(R.string.calendar_agenda_tasks),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    )
                }
                items(tasksForSelectedDate, key = { "cal_task_${it.task.id}" }) { item ->
                    val completed = UdayaRepository.isTaskCompletedOnDate(item, state.taskLogs, selectedDate)
                    UdayaTaskRow(
                        title = item.task.title,
                        isCompleted = completed,
                        priority = item.task.priority,
                        categoryLabel = item.task.category.takeIf { it.isNotBlank() },
                        isRecurring = item.recurrenceRule != null,
                        onToggle = { onToggleTask(item.task.id, selectedDate) },
                        onDelete = { onDeleteTask(item.task.id) },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }

            if (habitLogsForSelectedDate.isNotEmpty()) {
                item(key = "agenda_habits_label") {
                    Text(
                        text = stringResource(R.string.calendar_agenda_habits),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    )
                }
                items(habitLogsForSelectedDate, key = { "cal_habit_${it.second.id}" }) { (habit, log) ->
                    UdayaCard(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (log.isCompleted) extended.success else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = habit.title,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.habit_progress_format,
                                        log.completedCount,
                                        habit.targetCount,
                                        habit.unit
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (reflectionForSelectedDate != null) {
                item(key = "agenda_reflection") {
                    UdayaCard(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                        onClick = { onOpenReflection(selectedDate) },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        borderColor = null
                    ) {
                        Text(
                            text = stringResource(R.string.calendar_agenda_reflection),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (reflectionForSelectedDate.gratitudeText.isNotBlank()) {
                            Text(
                                text = reflectionForSelectedDate.gratitudeText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (reflectionForSelectedDate.highlightsText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = reflectionForSelectedDate.highlightsText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDot(color: Color) {
    Box(
        modifier = Modifier
            .size(4.dp)
            .clip(CircleShape)
            .background(color)
    )
}
