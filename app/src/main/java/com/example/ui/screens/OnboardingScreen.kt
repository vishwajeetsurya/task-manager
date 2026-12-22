package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.alarm.AlarmMath
import com.example.data.model.AppLanguage
import com.example.data.model.HabitFrequency
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.TaskPriority
import com.example.data.repository.RoutineTemplate
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import com.example.ui.state.StarterHabitSeed
import com.example.ui.state.StarterTaskSeed
import com.example.ui.state.StarterTemplateSeed
import com.example.ui.theme.UdayaThemeExtras
import java.time.LocalTime

private val PRESET_GOAL_KEYS = setOf("consistency", "focus", "balance", "milestones")

@Composable
fun OnboardingScreen(
    selectedLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    reminderEnabled: Boolean,
    onReminderToggle: (Boolean) -> Unit,
    initialDisplayName: String = "",
    initialPrimaryGoal: String = "consistency",
    onFinish: (
        primaryGoal: String,
        template: RoutineTemplate,
        seed: StarterTemplateSeed,
        displayName: String
    ) -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) } // 0..3: Welcome -> Language -> Goal -> Template
    var nameDraft by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }
    var nameTouched by remember { mutableStateOf(false) }
    val isNameValid = AlarmMath.isValidDisplayName(nameDraft)
    val initialIsCustom = initialPrimaryGoal.isNotBlank() && initialPrimaryGoal !in PRESET_GOAL_KEYS
    var selectedGoalKey by remember(initialPrimaryGoal) {
        mutableStateOf(
            when {
                initialPrimaryGoal in PRESET_GOAL_KEYS -> initialPrimaryGoal
                initialIsCustom -> "custom"
                else -> "consistency"
            }
        )
    }
    var customGoalDraft by remember(initialPrimaryGoal) {
        mutableStateOf(if (initialIsCustom) initialPrimaryGoal else "")
    }
    var selectedTemplate by remember { mutableStateOf(RoutineTemplate.BLANK) }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val resolvedPrimaryGoal = if (selectedGoalKey == "custom") {
        customGoalDraft.trim().ifBlank { "consistency" }
    } else {
        selectedGoalKey
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onReminderToggle(true)
        } else {
            permissionDeniedNote = true
            onReminderToggle(false)
        }
    }

    // Build localized starter template seed ONLY if user explicitly chooses one
    val currentSeed = buildStarterSeed(selectedTemplate)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Top progress & back/skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 0) {
                    IconButton(onClick = { step -= 1 }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Text(
                    text = stringResource(R.string.onboarding_step_of, step + 1, 4),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (step in 1..2) {
                    UdayaButton(
                        text = stringResource(R.string.onboarding_skip),
                        onClick = {
                            onFinish(
                                resolvedPrimaryGoal,
                                RoutineTemplate.BLANK,
                                StarterTemplateSeed(),
                                nameDraft.trim()
                            )
                        },
                        variant = UdayaButtonVariant.TEXT,
                        modifier = Modifier.testTag("onboarding_skip_button")
                    )
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            LinearProgressIndicator(
                progress = { (step + 1) / 4f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                strokeCap = StrokeCap.Round,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Animated Step Content
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                label = "onboarding_step_transition"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        0 -> {
                            Image(
                                painter = painterResource(id = R.drawable.img_onboarding_welcome_1797873719446),
                                contentDescription = stringResource(R.string.cd_onboarding_art),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(MaterialTheme.shapes.large)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.onboarding_welcome_title),
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = stringResource(R.string.onboarding_welcome_body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = {
                                    nameDraft = it
                                    nameTouched = true
                                },
                                label = { Text(stringResource(R.string.onboarding_name_required_label)) },
                                isError = nameTouched && !isNameValid,
                                supportingText = {
                                    Text(
                                        text = if (nameTouched && !isNameValid) {
                                            stringResource(R.string.onboarding_name_error_required)
                                        } else {
                                            stringResource(R.string.onboarding_name_required_hint)
                                        },
                                        modifier = Modifier.testTag("onboarding_name_supporting_text")
                                    )
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_name_input")
                            )
                        }

                        1 -> {
                            Text(
                                text = stringResource(R.string.onboarding_lang_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.onboarding_lang_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ChoiceOptionCard(
                                title = "English",
                                subtitle = "English interface & Fraunces display typography",
                                icon = Icons.Outlined.WbSunny,
                                selected = selectedLanguage == AppLanguage.ENGLISH || selectedLanguage == AppLanguage.SYSTEM,
                                onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                                testTag = "onboarding_lang_en"
                            )
                            ChoiceOptionCard(
                                title = "मराठी (Marathi)",
                                subtitle = "मराठी इंटरफेस आणि देवनागरी फॉन्ट",
                                icon = Icons.Outlined.WbSunny,
                                selected = selectedLanguage == AppLanguage.MARATHI,
                                onClick = { onLanguageChange(AppLanguage.MARATHI) },
                                testTag = "onboarding_lang_mr"
                            )
                        }

                        2 -> {
                            Text(
                                text = stringResource(R.string.onboarding_goal_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.onboarding_goal_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val goals = listOf(
                                Triple("consistency", R.string.onboarding_goal_consistency, Icons.Outlined.SelfImprovement),
                                Triple("focus", R.string.onboarding_goal_focus, Icons.Outlined.CenterFocusStrong),
                                Triple("balance", R.string.onboarding_goal_balance, Icons.Outlined.Balance),
                                Triple("milestones", R.string.onboarding_goal_milestones, Icons.Outlined.Flag)
                            )
                            goals.forEach { (key, titleRes, icon) ->
                                ChoiceOptionCard(
                                    title = stringResource(titleRes),
                                    subtitle = null,
                                    icon = icon,
                                    selected = selectedGoalKey == key,
                                    onClick = { selectedGoalKey = key },
                                    testTag = "onboarding_goal_$key"
                                )
                            }
                            FilterChip(
                                selected = selectedGoalKey == "custom",
                                onClick = { selectedGoalKey = "custom" },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = { Text(stringResource(R.string.onboarding_goal_custom)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_goal_custom")
                            )
                            AnimatedVisibility(visible = selectedGoalKey == "custom") {
                                OutlinedTextField(
                                    value = customGoalDraft,
                                    onValueChange = { customGoalDraft = it },
                                    label = { Text(stringResource(R.string.onboarding_goal_custom)) },
                                    placeholder = { Text(stringResource(R.string.onboarding_goal_custom_hint)) },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_goal_custom_input")
                                )
                            }
                        }

                        3 -> {
                            Text(
                                text = stringResource(R.string.onboarding_template_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.onboarding_template_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val templates = listOf(
                                Triple(RoutineTemplate.BLANK, R.string.template_blank_title, R.string.template_blank_desc),
                                Triple(RoutineTemplate.CALM_MORNING, R.string.template_morning_title, R.string.template_morning_desc),
                                Triple(RoutineTemplate.DEEP_FOCUS, R.string.template_focus_title, R.string.template_focus_desc),
                                Triple(RoutineTemplate.MINDFUL_WELLNESS, R.string.template_wellness_title, R.string.template_wellness_desc)
                            )
                            templates.forEach { (tpl, titleRes, descRes) ->
                                ChoiceOptionCard(
                                    title = stringResource(titleRes),
                                    subtitle = stringResource(descRes),
                                    icon = if (tpl == RoutineTemplate.BLANK) Icons.Rounded.Spa else Icons.Outlined.WbSunny,
                                    selected = selectedTemplate == tpl,
                                    onClick = { selectedTemplate = tpl },
                                    testTag = "onboarding_template_${tpl.name.lowercase()}"
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            UdayaCard(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Notifications,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = stringResource(R.string.onboarding_reminder_optional),
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = stringResource(R.string.onboarding_reminder_note),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = reminderEnabled,
                                        onCheckedChange = { enable ->
                                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.POST_NOTIFICATIONS
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    permissionDeniedNote = false
                                                    onReminderToggle(true)
                                                } else {
                                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                }
                                            } else {
                                                onReminderToggle(enable)
                                            }
                                        }
                                    )
                                }
                                if (permissionDeniedNote) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.permission_notif_denied),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            UdayaButton(
                text = stringResource(if (step < 3) R.string.onboarding_next else R.string.onboarding_enter_dashboard),
                enabled = step != 0 || isNameValid,
                onClick = {
                    if (step == 0 && !isNameValid) {
                        nameTouched = true
                        return@UdayaButton
                    }
                    if (step < 3) {
                        step += 1
                    } else {
                        onFinish(
                            resolvedPrimaryGoal,
                            selectedTemplate,
                            currentSeed,
                            nameDraft.trim()
                        )
                    }
                },
                variant = UdayaButtonVariant.PRIMARY,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_continue_button")
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ChoiceOptionCard(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val extended = UdayaThemeExtras.colors
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extended.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun buildStarterSeed(template: RoutineTemplate): StarterTemplateSeed {
    return when (template) {
        RoutineTemplate.BLANK -> StarterTemplateSeed()
        RoutineTemplate.CALM_MORNING -> StarterTemplateSeed(
            habits = listOf(
                StarterHabitSeed(
                    title = stringResource(R.string.tpl_habit_hydrate),
                    targetCount = 8,
                    unit = stringResource(R.string.tpl_habit_hydrate_unit)
                ),
                StarterHabitSeed(
                    title = stringResource(R.string.tpl_habit_stretch),
                    targetCount = 10,
                    unit = stringResource(R.string.tpl_habit_unit_min)
                ),
                StarterHabitSeed(
                    title = stringResource(R.string.tpl_habit_meditate),
                    targetCount = 5,
                    unit = stringResource(R.string.tpl_habit_unit_min)
                )
            ),
            tasks = listOf(
                StarterTaskSeed(
                    title = stringResource(R.string.tpl_task_top3),
                    startTime = LocalTime.of(8, 30),
                    estimatedMinutes = 10,
                    priority = TaskPriority.HIGH
                )
            )
        )
        RoutineTemplate.DEEP_FOCUS -> StarterTemplateSeed(
            habits = listOf(
                StarterHabitSeed(
                    title = stringResource(R.string.tpl_habit_hydrate),
                    targetCount = 8,
                    unit = stringResource(R.string.tpl_habit_hydrate_unit)
                )
            ),
            tasks = listOf(
                StarterTaskSeed(
                    title = stringResource(R.string.tpl_task_deep_work),
                    startTime = LocalTime.of(9, 30),
                    estimatedMinutes = 90,
                    priority = TaskPriority.HIGH
                ),
                StarterTaskSeed(
                    title = stringResource(R.string.tpl_task_lunch),
                    startTime = LocalTime.of(13, 0),
                    estimatedMinutes = 30,
                    priority = TaskPriority.MEDIUM
                ),
                StarterTaskSeed(
                    title = stringResource(R.string.tpl_task_review),
                    startTime = LocalTime.of(18, 0),
                    estimatedMinutes = 15,
                    priority = TaskPriority.MEDIUM
                )
            )
        )
        RoutineTemplate.MINDFUL_WELLNESS -> StarterTemplateSeed(
            habits = listOf(
                StarterHabitSeed(
                    title = stringResource(R.string.tpl_habit_walk),
                    targetCount = 20,
                    unit = stringResource(R.string.tpl_habit_unit_min),
                    frequency = HabitFrequency.DAILY
                ),
                StarterHabitSeed(
                    title = stringResource(R.string.tpl_habit_read),
                    targetCount = 15,
                    unit = stringResource(R.string.tpl_habit_unit_pages),
                    frequency = HabitFrequency.DAILY
                ),
                StarterHabitSeed(
                    title = stringResource(R.string.tpl_habit_hydrate),
                    targetCount = 8,
                    unit = stringResource(R.string.tpl_habit_hydrate_unit)
                )
            ),
            tasks = listOf(
                StarterTaskSeed(
                    title = stringResource(R.string.tpl_task_gratitude),
                    startTime = LocalTime.of(20, 30),
                    estimatedMinutes = 10,
                    priority = TaskPriority.LOW
                )
            )
        )
    }
}
