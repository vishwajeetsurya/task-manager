package com.example.ui.sheets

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmMath
import com.example.data.local.entity.GoalEntity
import com.example.data.model.GoalCategory
import com.example.ui.components.GoalHorizonSelector
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalEditorSheet(
    existingGoal: GoalEntity?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onCreateGoal: (
        title: String,
        description: String,
        category: String,
        targetDate: LocalDate?,
        firstMilestone: String?,
        horizonDays: Int
    ) -> Unit,
    onUpdateGoal: (
        existing: GoalEntity,
        title: String,
        description: String,
        category: String,
        horizonDays: Int,
        targetDate: LocalDate?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = existingGoal != null

    var title by remember(existingGoal?.id) { mutableStateOf(existingGoal?.title.orEmpty()) }
    var description by remember(existingGoal?.id) { mutableStateOf(existingGoal?.description.orEmpty()) }
    var selectedCategory by remember(existingGoal?.id) {
        mutableStateOf(
            GoalCategory.entries.firstOrNull {
                it.name.equals(existingGoal?.category, ignoreCase = true)
            } ?: GoalCategory.PERSONAL
        )
    }
    val initialHorizon = existingGoal?.horizonDays ?: 30
    val initialIsPreset = initialHorizon == 30 || initialHorizon == 60 || initialHorizon == 90
    var isCustomHorizon by remember(existingGoal?.id) { mutableStateOf(!initialIsPreset) }
    var horizonDays by remember(existingGoal?.id) { mutableIntStateOf(initialHorizon) }
    var customDaysText by remember(existingGoal?.id) { mutableStateOf(initialHorizon.toString()) }
    var showCustomDaysError by remember { mutableStateOf(false) }
    var firstMilestone by remember { mutableStateOf("") }
    var showTitleError by remember { mutableStateOf(false) }
    var showMoreOptions by remember(existingGoal?.id) {
        mutableStateOf(existingGoal?.description?.isNotBlank() == true)
    }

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
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(if (isEditing) R.string.goal_edit_title else R.string.goal_create_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    showTitleError = false
                },
                label = { Text(stringResource(R.string.form_goal_title_label)) },
                isError = showTitleError,
                supportingText = if (showTitleError) {
                    { Text(stringResource(R.string.error_title_required)) }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_title_input")
            )

            // 30 / 60 / 90 / Custom day horizon with synced date picker
            GoalHorizonSelector(
                baseDate = today,
                isCustomMode = isCustomHorizon,
                horizonDays = horizonDays,
                customDaysText = customDaysText,
                isCustomDaysError = showCustomDaysError,
                onSelectPreset = { days ->
                    isCustomHorizon = false
                    horizonDays = days
                    customDaysText = days.toString()
                    showCustomDaysError = false
                },
                onSelectCustom = {
                    isCustomHorizon = true
                    customDaysText = horizonDays.toString()
                    showCustomDaysError = false
                },
                onCustomDaysTextChange = { text ->
                    customDaysText = text
                    val parsed = text.toIntOrNull()
                    if (AlarmMath.isValidGoalHorizonDays(parsed)) {
                        horizonDays = parsed!!
                        showCustomDaysError = false
                    } else {
                        showCustomDaysError = text.isNotEmpty()
                    }
                },
                onTargetDatePicked = { picked ->
                    val syncedDays = AlarmMath.syncDaysFromTargetDate(today, picked)
                    isCustomHorizon = true
                    horizonDays = syncedDays
                    customDaysText = syncedDays.toString()
                    showCustomDaysError = false
                },
                testTagPrefix = "goal_horizon"
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    categories.forEach { (category, labelRes) ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(stringResource(labelRes)) },
                            colors = chipColors,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("goal_cat_${category.name.lowercase()}")
                        )
                    }
                }
            }

            // Optional Milestone & Notes behind clean progressive disclosure
            MoreOptionsToggleRow(
                expanded = showMoreOptions,
                onToggle = { showMoreOptions = !showMoreOptions },
                testTag = "goal_more_options_toggle"
            )

            AnimatedVisibility(visible = showMoreOptions) {
                UdayaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!isEditing) {
                            OutlinedTextField(
                                value = firstMilestone,
                                onValueChange = { firstMilestone = it },
                                label = { Text(stringResource(R.string.field_first_milestone)) },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text(stringResource(R.string.field_notes)) },
                            minLines = 2,
                            maxLines = 3,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                            return@UdayaButton
                        }
                        val resolvedDays = if (isCustomHorizon) {
                            val parsed = customDaysText.toIntOrNull()
                            if (!AlarmMath.isValidGoalHorizonDays(parsed)) {
                                showCustomDaysError = true
                                return@UdayaButton
                            }
                            parsed!!
                        } else {
                            horizonDays
                        }
                        val resolvedTargetDate = AlarmMath.syncTargetDateFromDays(today, resolvedDays)
                        if (existingGoal != null) {
                            onUpdateGoal(
                                existingGoal,
                                title,
                                description,
                                selectedCategory.name,
                                resolvedDays,
                                resolvedTargetDate
                            )
                        } else {
                            onCreateGoal(
                                title,
                                description,
                                selectedCategory.name,
                                resolvedTargetDate,
                                firstMilestone.takeIf { it.isNotBlank() },
                                resolvedDays
                            )
                        }
                        onDismiss()
                    },
                    variant = UdayaButtonVariant.PRIMARY,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_save_button")
                )
            }
        }
    }
}
