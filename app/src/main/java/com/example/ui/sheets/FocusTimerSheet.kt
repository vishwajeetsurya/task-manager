package com.example.ui.sheets

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.FocusMode
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import com.example.ui.components.UdayaProgressRing
import com.example.ui.state.FocusTimerUiState
import com.example.ui.theme.UdayaThemeExtras
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

private const val FOCUS_MIN_MINUTES = 1
private const val FOCUS_MAX_MINUTES = 180

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerSheet(
    timerState: FocusTimerUiState,
    tasks: List<TaskWithRecurrence>,
    sessions: List<FocusSessionEntity>,
    onSelectPreset: (FocusMode) -> Unit,
    onCustomMinutesChange: (Int) -> Unit,
    onSelectLinkedTask: (String?) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onSavePartial: () -> Unit,
    onCheckComplete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var customInputText by remember { mutableStateOf(timerState.customMinutes.toString()) }
    var customInputError by remember { mutableStateOf(false) }
    val extended = UdayaThemeExtras.colors

    // Keep text field in sync when preset/stepper/slider updates customMinutes
    LaunchedEffect(timerState.customMinutes) {
        val parsed = customInputText.toIntOrNull()
        if (parsed != timerState.customMinutes && !customInputError) {
            customInputText = timerState.customMinutes.toString()
        }
    }

    // Poll elapsedRealtime cleanly so UI stays in sync with backgrounded time.
    LaunchedEffect(timerState.isRunning, timerState.targetSeconds, timerState.accumulatedElapsedMs) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        while (timerState.isRunning) {
            delay(250L)
            nowElapsedMs = SystemClock.elapsedRealtime()
            onCheckComplete()
        }
    }

    val elapsedSeconds = timerState.currentElapsedSeconds(nowElapsedMs)
    val remainingSeconds = timerState.remainingSeconds(nowElapsedMs)
    val progress = elapsedSeconds.toFloat() / timerState.targetSeconds.coerceAtLeast(1)
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val timeLabel = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)

    val activeTasks = remember(tasks) { tasks.filter { !it.task.isArchived && !it.task.isCompleted } }
    val taskTitleById = remember(tasks) { tasks.associate { it.task.id to it.task.title } }
    val recentSessions = remember(sessions) { sessions.sortedByDescending { it.endedAt }.take(10) }
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val timeFormatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
    )

    val applyCustomDelta: (Int) -> Unit = { delta ->
        if (!timerState.isRunning) {
            val next = (timerState.customMinutes + delta).coerceIn(FOCUS_MIN_MINUTES, FOCUS_MAX_MINUTES)
            customInputError = false
            customInputText = next.toString()
            onCustomMinutesChange(next)
        }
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.focus_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Presets: 5 min Quick Start, 25 min Pomodoro, Custom
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val presets = listOf(
                    FocusMode.QUICK_5 to R.string.focus_mode_5m,
                    FocusMode.POMODORO to R.string.focus_mode_25m,
                    FocusMode.CUSTOM to R.string.focus_mode_custom
                )
                presets.forEach { (mode, labelRes) ->
                    FilterChip(
                        selected = timerState.mode == mode,
                        enabled = !timerState.isRunning,
                        onClick = { onSelectPreset(mode) },
                        label = { Text(stringResource(labelRes)) },
                        colors = chipColors,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("focus_preset_${mode.name.lowercase()}")
                    )
                }
            }

            // Custom duration picker (-5m, -1m, +1m, +5m + validated numeric input + slider 1..180)
            if (timerState.mode == FocusMode.CUSTOM) {
                UdayaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OutlinedTextField(
                            value = customInputText,
                            onValueChange = { raw ->
                                val digits = raw.filter(Char::isDigit).take(3)
                                customInputText = digits
                                val parsed = digits.toIntOrNull()
                                if (parsed == null || parsed !in FOCUS_MIN_MINUTES..FOCUS_MAX_MINUTES) {
                                    customInputError = true
                                } else {
                                    customInputError = false
                                    onCustomMinutesChange(parsed)
                                }
                            },
                            enabled = !timerState.isRunning,
                            label = { Text(stringResource(R.string.focus_custom_input_label)) },
                            isError = customInputError,
                            supportingText = if (customInputError) {
                                { Text(stringResource(R.string.focus_custom_error_range)) }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("focus_custom_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FocusStepButton(
                                label = stringResource(R.string.focus_minus_5m),
                                enabled = !timerState.isRunning && timerState.customMinutes > FOCUS_MIN_MINUTES,
                                onClick = { applyCustomDelta(-5) },
                                testTag = "focus_custom_minus_5m",
                                modifier = Modifier.weight(1f)
                            )
                            FocusStepButton(
                                label = stringResource(R.string.focus_minus_1m),
                                enabled = !timerState.isRunning && timerState.customMinutes > FOCUS_MIN_MINUTES,
                                onClick = { applyCustomDelta(-1) },
                                testTag = "focus_custom_minus_1m",
                                modifier = Modifier.weight(1f)
                            )
                            FocusStepButton(
                                label = stringResource(R.string.focus_plus_1m),
                                enabled = !timerState.isRunning && timerState.customMinutes < FOCUS_MAX_MINUTES,
                                onClick = { applyCustomDelta(1) },
                                testTag = "focus_custom_plus_1m",
                                modifier = Modifier.weight(1f)
                            )
                            FocusStepButton(
                                label = stringResource(R.string.focus_plus_5m),
                                enabled = !timerState.isRunning && timerState.customMinutes < FOCUS_MAX_MINUTES,
                                onClick = { applyCustomDelta(5) },
                                testTag = "focus_custom_plus_5m",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Slider(
                            value = timerState.customMinutes.toFloat(),
                            onValueChange = {
                                val next = it.roundToInt().coerceIn(FOCUS_MIN_MINUTES, FOCUS_MAX_MINUTES)
                                customInputError = false
                                customInputText = next.toString()
                                onCustomMinutesChange(next)
                            },
                            valueRange = FOCUS_MIN_MINUTES.toFloat()..FOCUS_MAX_MINUTES.toFloat(),
                            enabled = !timerState.isRunning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("focus_custom_slider")
                        )
                    }
                }
            }

            // Progress ring + time readout
            UdayaProgressRing(
                progress = progress,
                modifier = Modifier.size(204.dp),
                strokeWidth = 12.dp,
                indicatorColor = if (timerState.sessionSaved) {
                    extended.success
                } else {
                    MaterialTheme.colorScheme.primary
                }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (timerState.sessionSaved) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.focus_session_complete),
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.success
                        )
                    } else if (timerState.linkedTaskId != null) {
                        taskTitleById[timerState.linkedTaskId]?.let { linkedTitle ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = linkedTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                }
            }

            // Optional Task Association
            if (activeTasks.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.focus_link_task),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "no_task") {
                            FilterChip(
                                selected = timerState.linkedTaskId == null,
                                onClick = { onSelectLinkedTask(null) },
                                label = { Text(stringResource(R.string.focus_no_task)) },
                                colors = chipColors,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        items(activeTasks, key = { it.task.id }) { taskItem ->
                            FilterChip(
                                selected = timerState.linkedTaskId == taskItem.task.id,
                                onClick = { onSelectLinkedTask(taskItem.task.id) },
                                label = {
                                    Text(
                                        text = taskItem.task.title,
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
            }

            // Controls: Reset, Start/Resume/Pause
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UdayaButton(
                    text = stringResource(R.string.action_reset),
                    onClick = {
                        onReset()
                        nowElapsedMs = SystemClock.elapsedRealtime()
                    },
                    variant = UdayaButtonVariant.OUTLINED,
                    leadingIcon = Icons.Rounded.Refresh,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_reset_button")
                )
                val primaryLabelRes = when {
                    timerState.isRunning -> R.string.action_pause
                    elapsedSeconds > 0 && !timerState.sessionSaved -> R.string.focus_resume
                    else -> R.string.action_start
                }
                UdayaButton(
                    text = stringResource(primaryLabelRes),
                    onClick = {
                        if (timerState.isRunning) {
                            onPause()
                        } else if (!(timerState.mode == FocusMode.CUSTOM && customInputError)) {
                            if (timerState.sessionSaved || remainingSeconds <= 0) {
                                onReset()
                            }
                            onStartOrResume()
                        }
                        nowElapsedMs = SystemClock.elapsedRealtime()
                    },
                    enabled = !(timerState.mode == FocusMode.CUSTOM && customInputError && !timerState.isRunning),
                    variant = UdayaButtonVariant.PRIMARY,
                    leadingIcon = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_start_pause_button")
                )
            }

            if (elapsedSeconds >= 30 && !timerState.sessionSaved) {
                UdayaButton(
                    text = stringResource(R.string.focus_save_session),
                    onClick = {
                        onSavePartial()
                        nowElapsedMs = SystemClock.elapsedRealtime()
                    },
                    variant = UdayaButtonVariant.TONAL,
                    leadingIcon = Icons.Rounded.Check,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("focus_save_session_button")
                )
            }

            // Recent Session History
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.focus_recent_history),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (recentSessions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.focus_history_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    recentSessions.forEach { session ->
                        FocusSessionHistoryRow(
                            session = session,
                            linkedTaskTitle = session.taskId?.let { taskTitleById[it] },
                            dateFormatter = dateFormatter,
                            timeFormatter = timeFormatter
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusStepButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        color = if (enabled) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FocusSessionHistoryRow(
    session: FocusSessionEntity,
    linkedTaskTitle: String?,
    dateFormatter: DateTimeFormatter,
    timeFormatter: DateTimeFormatter
) {
    val extended = UdayaThemeExtras.colors
    val modeLabelRes = when (session.mode) {
        FocusMode.QUICK_5 -> R.string.focus_mode_5m
        FocusMode.QUICK -> R.string.focus_mode_quick
        FocusMode.POMODORO -> R.string.focus_mode_25m
        FocusMode.DEEP_WORK -> R.string.focus_mode_deep
        FocusMode.CUSTOM -> R.string.focus_mode_custom
    }
    val durationLabel = if (session.durationSeconds >= 60) {
        stringResource(R.string.focus_custom_minutes, (session.durationSeconds / 60).coerceAtLeast(1))
    } else {
        "${session.durationSeconds}s"
    }
    val endLocalTime = session.endedAt.atZone(ZoneId.systemDefault()).toLocalTime().format(timeFormatter)

    UdayaCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        borderColor = null,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (session.completed) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
                contentDescription = null,
                tint = if (session.completed) extended.success else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = linkedTaskTitle ?: stringResource(modeLabelRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${session.date.format(dateFormatter)} • $endLocalTime",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = durationLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = if (session.completed) {
                        extended.successContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = stringResource(
                            if (session.completed) R.string.focus_status_completed else R.string.focus_status_partial
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (session.completed) {
                            extended.onSuccessContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
