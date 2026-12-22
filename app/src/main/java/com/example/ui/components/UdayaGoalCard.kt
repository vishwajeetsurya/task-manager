package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmMath
import com.example.data.local.entity.GoalWithMilestones
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.GoalCategory
import com.example.data.model.GoalStatus
import com.example.ui.theme.UdayaThemeExtras
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

@Composable
fun goalCategoryLabelRes(category: String): Int? = when (category.uppercase()) {
    GoalCategory.CAREER.name -> R.string.goal_category_career
    GoalCategory.FITNESS.name -> R.string.goal_category_fitness
    GoalCategory.LEARNING.name -> R.string.goal_category_learning
    GoalCategory.PERSONAL.name -> R.string.goal_category_personal
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UdayaGoalCard(
    item: GoalWithMilestones,
    linkedTasks: List<TaskWithRecurrence>,
    availableTasksToLink: List<TaskWithRecurrence>,
    onEditGoal: () -> Unit,
    onArchiveToggle: (Boolean) -> Unit,
    onDeleteGoal: () -> Unit,
    onToggleMilestone: (String) -> Unit,
    onAddMilestone: (String) -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onLinkTask: (String) -> Unit,
    onUnlinkTask: (String) -> Unit,
    onToggleTask: (String) -> Unit,
    onSaveWeeklyReview: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(item.goal.id) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var newMilestoneText by remember { mutableStateOf("") }
    var reviewDraft by remember(item.goal.id) { mutableStateOf(item.goal.weeklyReviewNote) }
    var showSavedBadge by remember { mutableStateOf(false) }

    LaunchedEffect(item.goal.weeklyReviewNote) {
        if (item.goal.weeklyReviewNote != reviewDraft && !showSavedBadge) {
            reviewDraft = item.goal.weeklyReviewNote
        }
    }

    val doneMilestones = item.milestones.count { it.isCompleted }
    val doneLinkedTasks = linkedTasks.count { it.task.isCompleted }
    val totalSteps = item.milestones.size + linkedTasks.size
    val doneSteps = doneMilestones + doneLinkedTasks
    val progress = when {
        totalSteps > 0 -> doneSteps.toFloat() / totalSteps
        item.goal.status == GoalStatus.COMPLETED -> 1f
        else -> 0f
    }

    val extended = UdayaThemeExtras.colors
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val isArchived = item.goal.status == GoalStatus.ARCHIVED

    UdayaCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val categoryLabel = goalCategoryLabelRes(item.goal.category)?.let { stringResource(it) }
                        ?: item.goal.category.takeIf { it.isNotBlank() }
                    categoryLabel?.let { cat ->
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = stringResource(R.string.goal_horizon_days_badge, item.goal.horizonDays),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    val statusText = when (item.goal.status) {
                        GoalStatus.COMPLETED -> stringResource(R.string.goal_status_completed)
                        GoalStatus.PAUSED -> stringResource(R.string.goal_status_paused)
                        GoalStatus.ARCHIVED -> stringResource(R.string.goal_status_archived)
                        GoalStatus.ACTIVE -> stringResource(R.string.goal_status_active)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = when (item.goal.status) {
                            GoalStatus.COMPLETED -> extended.successContainer
                            GoalStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = when (item.goal.status) {
                                GoalStatus.COMPLETED -> extended.onSuccessContainer
                                GoalStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = item.goal.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.goal.description.isNotBlank()) {
                    Text(
                        text = item.goal.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                item.goal.targetDate?.let { target ->
                    val today = LocalDate.now(ZoneId.systemDefault())
                    val totalDays = item.goal.horizonDays.coerceAtLeast(1)
                    val startDate = item.goal.createdAt.atZone(ZoneId.systemDefault()).toLocalDate()
                    val elapsedFraction = AlarmMath.computeGoalTimeElapsedFraction(startDate, target, today)
                    val currentDay = (ChronoUnit.DAYS.between(startDate, today) + 1L)
                        .toInt()
                        .coerceIn(1, totalDays)
                    Text(
                        text = "${target.format(dateFormatter)} • ${stringResource(R.string.goal_time_elapsed_label, currentDay, totalDays)} (${(elapsedFraction * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_edit)) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEditGoal()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (isArchived) R.string.action_restore else R.string.action_archive
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onArchiveToggle(!isArchived)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_delete)) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onDeleteGoal()
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Auto-calculated Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.goal_progress_summary, doneSteps, totalSteps),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (progress >= 1f && totalSteps > 0) extended.success else MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(MaterialTheme.shapes.small),
            color = if (progress >= 1f && totalSteps > 0) extended.success else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            onClick = { expanded = !expanded },
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("goal_details_expand_${item.goal.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.goal_details_expand),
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

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Milestones Section
                Text(
                    text = stringResource(R.string.goal_milestones_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                item.milestones.sortedBy { it.sortOrder }.forEach { milestone ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleMilestone(milestone.id) }) {
                            Icon(
                                imageVector = if (milestone.isCompleted) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = if (milestone.isCompleted) {
                                    extended.success
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = milestone.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (milestone.isCompleted) {
                                    TextDecoration.LineThrough
                                } else {
                                    TextDecoration.None
                                }
                            ),
                            color = if (milestone.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteMilestone(milestone.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_item),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newMilestoneText,
                        onValueChange = { newMilestoneText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.milestone_add_hint),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small
                    )
                    IconButton(
                        onClick = {
                            val text = newMilestoneText.trim()
                            if (text.isNotEmpty()) {
                                onAddMilestone(text)
                                newMilestoneText = ""
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_add),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Linked Tasks Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.goal_linked_tasks),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    UdayaButton(
                        text = stringResource(R.string.goal_link_task_action),
                        onClick = { showLinkDialog = true },
                        variant = UdayaButtonVariant.TEXT,
                        leadingIcon = Icons.Outlined.Link,
                        modifier = Modifier.testTag("goal_link_task_${item.goal.id}")
                    )
                }

                linkedTasks.forEach { taskItem ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleTask(taskItem.task.id) }) {
                            Icon(
                                imageVector = if (taskItem.task.isCompleted) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = stringResource(R.string.cd_toggle_task),
                                tint = if (taskItem.task.isCompleted) {
                                    extended.success
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = taskItem.task.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (taskItem.task.isCompleted) {
                                    TextDecoration.LineThrough
                                } else {
                                    TextDecoration.None
                                }
                            ),
                            color = if (taskItem.task.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onUnlinkTask(taskItem.task.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.LinkOff,
                                contentDescription = stringResource(R.string.goal_unlink_task),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Weekly Review Note Section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.goal_weekly_review),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (showSavedBadge) {
                            Text(
                                text = stringResource(R.string.goal_weekly_review_saved),
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.success
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reviewDraft,
                        onValueChange = {
                            reviewDraft = it
                            showSavedBadge = false
                        },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.goal_weekly_review_hint),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (reviewDraft.trim() != item.goal.weeklyReviewNote.trim()) {
                        UdayaButton(
                            text = stringResource(R.string.action_save),
                            onClick = {
                                onSaveWeeklyReview(reviewDraft)
                                showSavedBadge = true
                            },
                            variant = UdayaButtonVariant.TONAL,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text(stringResource(R.string.goal_link_task_action)) },
            text = {
                if (availableTasksToLink.isEmpty()) {
                    Text(
                        text = stringResource(R.string.goal_no_available_tasks),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableTasksToLink.forEach { candidate ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable {
                                        onLinkTask(candidate.task.id)
                                        showLinkDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Link,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = candidate.task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                UdayaButton(
                    text = stringResource(R.string.action_close),
                    onClick = { showLinkDialog = false },
                    variant = UdayaButtonVariant.TEXT
                )
            }
        )
    }
}
