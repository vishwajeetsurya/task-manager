package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.local.entity.GoalEntity
import com.example.data.model.GoalStatus
import com.example.ui.components.UdayaEmptyState
import com.example.ui.components.UdayaGoalCard
import com.example.ui.state.UdayaUiState

private enum class GoalFilter { ALL, ACTIVE, COMPLETED, ARCHIVED }

@Composable
fun GoalsScreen(
    state: UdayaUiState,
    onEditGoal: (GoalEntity) -> Unit,
    onArchiveGoal: (String, Boolean) -> Unit,
    onToggleMilestone: (String) -> Unit,
    onAddMilestone: (String, String) -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onLinkTask: (String, String?) -> Unit,
    onToggleTask: (String) -> Unit,
    onSaveWeeklyReview: (String, String) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onCreateGoalClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(GoalFilter.ALL) }
    val filteredGoals = remember(state.goals, filter) {
        when (filter) {
            GoalFilter.ALL -> state.goals.filter { it.goal.status != GoalStatus.ARCHIVED }
            GoalFilter.ACTIVE -> state.goals.filter { it.goal.status == GoalStatus.ACTIVE }
            GoalFilter.COMPLETED -> state.goals.filter { it.goal.status == GoalStatus.COMPLETED }
            GoalFilter.ARCHIVED -> state.goals.filter { it.goal.status == GoalStatus.ARCHIVED }
        }
    }
    val availableTasksToLink = remember(state.tasks) {
        state.tasks.filter { !it.task.isArchived && it.task.goalId == null }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val primaryGoalKey = state.preferences.primaryGoal.trim()
        if (primaryGoalKey.isNotEmpty()) {
            item(key = "goals_primary_focus_pill") {
                val primaryGoalLabel = when (primaryGoalKey) {
                    "consistency" -> stringResource(R.string.onboarding_goal_consistency)
                    "focus" -> stringResource(R.string.onboarding_goal_focus)
                    "balance" -> stringResource(R.string.onboarding_goal_balance)
                    "milestones" -> stringResource(R.string.onboarding_goal_milestones)
                    else -> primaryGoalKey
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .testTag("goals_primary_focus_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = primaryGoalLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        item(key = "goals_filter_row") {
            val chipColors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
            LazyRow(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filter == GoalFilter.ALL,
                        onClick = { filter = GoalFilter.ALL },
                        label = { Text(stringResource(R.string.goals_filter_all)) },
                        colors = chipColors
                    )
                }
                item {
                    FilterChip(
                        selected = filter == GoalFilter.ACTIVE,
                        onClick = { filter = GoalFilter.ACTIVE },
                        label = { Text(stringResource(R.string.goals_filter_active)) },
                        colors = chipColors
                    )
                }
                item {
                    FilterChip(
                        selected = filter == GoalFilter.COMPLETED,
                        onClick = { filter = GoalFilter.COMPLETED },
                        label = { Text(stringResource(R.string.goals_filter_completed)) },
                        colors = chipColors
                    )
                }
                item {
                    FilterChip(
                        selected = filter == GoalFilter.ARCHIVED,
                        onClick = { filter = GoalFilter.ARCHIVED },
                        label = { Text(stringResource(R.string.goals_filter_archived)) },
                        colors = chipColors
                    )
                }
            }
        }

        if (filteredGoals.isEmpty()) {
            item(key = "goals_empty") {
                if (filter == GoalFilter.ARCHIVED) {
                    UdayaEmptyState(
                        title = stringResource(R.string.goal_empty_archived),
                        body = stringResource(R.string.goal_empty_archived_body),
                        icon = Icons.Outlined.Archive,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                } else {
                    UdayaEmptyState(
                        title = stringResource(R.string.empty_goals_title),
                        body = stringResource(R.string.empty_goals_body),
                        icon = Icons.Outlined.Flag,
                        actionLabel = stringResource(R.string.empty_goals_cta),
                        onActionClick = onCreateGoalClick,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }
        } else {
            items(filteredGoals, key = { it.goal.id }) { item ->
                val linkedTasks = remember(state.tasks, item.goal.id) {
                    state.tasks.filter { it.task.goalId == item.goal.id }
                }
                UdayaGoalCard(
                    item = item,
                    linkedTasks = linkedTasks,
                    availableTasksToLink = availableTasksToLink,
                    onEditGoal = { onEditGoal(item.goal) },
                    onArchiveToggle = { archived -> onArchiveGoal(item.goal.id, archived) },
                    onDeleteGoal = { onDeleteGoal(item.goal.id) },
                    onToggleMilestone = onToggleMilestone,
                    onAddMilestone = { title -> onAddMilestone(item.goal.id, title) },
                    onDeleteMilestone = onDeleteMilestone,
                    onLinkTask = { taskId -> onLinkTask(taskId, item.goal.id) },
                    onUnlinkTask = { taskId -> onLinkTask(taskId, null) },
                    onToggleTask = onToggleTask,
                    onSaveWeeklyReview = { note -> onSaveWeeklyReview(item.goal.id, note) },
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }
    }
}
