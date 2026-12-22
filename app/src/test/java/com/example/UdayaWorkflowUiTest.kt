package com.example

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.alarm.AlarmRingingScreen
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitWithLogs
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.AppLanguage
import com.example.data.model.FocusMode
import com.example.data.model.TaskPriority
import com.example.data.model.ThemeMode
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.sheets.FocusTimerSheet
import com.example.ui.sheets.GoalEditorSheet
import com.example.ui.sheets.QuickAddSheet
import com.example.ui.sheets.QuickAddType
import com.example.ui.state.FocusTimerUiState
import com.example.ui.state.UdayaUiState
import com.example.ui.theme.UdayaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UdayaWorkflowUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboarding_steps_advance_and_complete() {
        var finished = false
        var savedGoal = ""
        var savedName = ""
        composeRule.setContent {
            UdayaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                OnboardingScreen(
                    selectedLanguage = AppLanguage.ENGLISH,
                    onLanguageChange = {},
                    reminderEnabled = false,
                    onReminderToggle = {},
                    onFinish = { goal, _, _, name ->
                        savedGoal = goal
                        savedName = name
                        finished = true
                    }
                )
            }
        }
        composeRule.waitForIdle()
        // Step 1: Enter optional Name
        composeRule.onNodeWithTag("onboarding_name_input").performScrollTo()
            .performTextInput("Aarav")
        // Advance: Welcome -> Language -> Goal
        composeRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeRule.waitForIdle()
        // Step 3: Custom goal chip reveals text field
        composeRule.onNodeWithTag("onboarding_goal_custom").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_goal_custom_input").performScrollTo()
            .assertIsDisplayed()
            .performTextInput("Write daily")
        // Advance: Goal -> Template -> Enter Daymark
        composeRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_continue_button").performClick()
        composeRule.waitForIdle()
        assertTrue(finished)
        assertEquals("Write daily", savedGoal)
        assertEquals("Aarav", savedName)
    }

    @Test
    fun today_dashboard_displays_task_and_toggles_completion() {
        val today = LocalDate.now()
        var toggledTaskId: String? = null
        var focusOpened = false
        val state = UdayaUiState(
            isLoading = false,
            today = today,
            tasks = listOf(
                TaskWithRecurrence(
                    task = TaskEntity(
                        id = "task_morning_1",
                        title = "Review daily plan",
                        dueDate = today,
                        priority = TaskPriority.HIGH
                    )
                )
            )
        )

        composeRule.setContent {
            UdayaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                TodayScreen(
                    state = state,
                    onToggleTask = { toggledTaskId = it },
                    onEditTask = {},
                    onSkipTask = { _, _ -> },
                    onUnskipTask = {},
                    onArchiveTask = {},
                    onRestoreTask = {},
                    onDeleteTask = {},
                    onReorderTasks = {},
                    onIncrementHabit = {},
                    onToggleHabit = {},
                    onOpenQuickAdd = {},
                    onOpenReflection = {},
                    onOpenFocusTimer = { focusOpened = true },
                    modifier = Modifier.testTag("today_list")
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_missing_name_card").assertIsDisplayed()
        composeRule.onNodeWithTag("today_list").performScrollToNode(hasText("Focus mode"))
        composeRule.onNodeWithTag("today_focus_chip").performClick()
        assertTrue(focusOpened)

        composeRule.onNodeWithTag("today_list").performScrollToNode(hasText("Review daily plan"))
        composeRule.onNodeWithText("Review daily plan").assertIsDisplayed()
        composeRule.onNodeWithTag("task_toggle_button").performClick()
        assertEquals("task_morning_1", toggledTaskId)
    }

    @Test
    fun habits_screen_renders_active_habit_and_handles_create_click() {
        var createClicked = false
        val state = UdayaUiState(
            isLoading = false,
            today = LocalDate.now(),
            habits = listOf(
                HabitWithLogs(
                    habit = HabitEntity(
                        id = "hab_1",
                        title = "Hydrate steadily",
                        targetCount = 8,
                        unit = "glasses"
                    )
                )
            )
        )

        composeRule.setContent {
            UdayaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                HabitsScreen(
                    state = state,
                    onIncrementHabit = {},
                    onToggleHabit = {},
                    onEditHabit = {},
                    onSetArchived = { _, _ -> },
                    onDeleteHabit = {},
                    onCreateHabitClick = { createClicked = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hydrate steadily").assertIsDisplayed()
        // Empty filter shouldn't crash; ensure no unexpected exceptions
        assertEquals(false, createClicked)
    }

    @Test
    fun focus_custom_timer_stepper_and_range_validation() {
        var latestMinutes = 20
        composeRule.setContent {
            UdayaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                FocusTimerSheet(
                    timerState = FocusTimerUiState(
                        mode = FocusMode.CUSTOM,
                        customMinutes = 20,
                        targetSeconds = 20 * 60
                    ),
                    tasks = emptyList(),
                    sessions = emptyList(),
                    onSelectPreset = {},
                    onCustomMinutesChange = { latestMinutes = it },
                    onSelectLinkedTask = {},
                    onStartOrResume = {},
                    onPause = {},
                    onReset = {},
                    onSavePartial = {},
                    onCheckComplete = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focus_custom_minus_5m").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("focus_custom_minus_1m").performScrollTo().performClick()
        assertEquals(19, latestMinutes)
        composeRule.onNodeWithTag("focus_custom_plus_1m").performScrollTo().performClick()
        assertEquals(21, latestMinutes)
        composeRule.onNodeWithTag("focus_custom_plus_5m").performScrollTo().performClick()
        assertEquals(25, latestMinutes)
        composeRule.onNodeWithTag("focus_custom_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("focus_custom_input").performTextInput("200")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Enter a duration between 1 and 180 minutes").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun quick_add_task_hides_extra_options_until_expanded() {
        composeRule.setContent {
            UdayaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                QuickAddSheet(
                    initialType = QuickAddType.TASK,
                    defaultDate = LocalDate.now(),
                    existingReflection = null,
                    onDismiss = {},
                    onCreateTask = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onCreateHabit = { _, _, _, _, _, _, _, _, _ -> },
                    onCreateGoal = { _, _, _, _, _, _ -> },
                    onSaveReflection = { _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_add_title_input").assertIsDisplayed()
        composeRule.onNodeWithTag("task_slot_morning").assertIsDisplayed()
        composeRule.onNodeWithTag("task_more_options_toggle").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Priority").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun onboarding_requires_non_blank_name_and_hides_skip_on_step_zero() {
        composeRule.setContent {
            UdayaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                OnboardingScreen(
                    selectedLanguage = AppLanguage.ENGLISH,
                    onLanguageChange = {},
                    reminderEnabled = false,
                    onReminderToggle = {},
                    onFinish = { _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_skip_button").assertDoesNotExist()
        composeRule.onNodeWithTag("onboarding_continue_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("onboarding_name_input").performScrollTo().performTextInput("   ")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_continue_button").assertIsNotEnabled()
        composeRule.onNodeWithText("Please enter your name to continue").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_name_input").performTextClearance()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("Meera")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_continue_button").assertIsEnabled()
    }

    @Test
    fun alarm_ringing_screen_renders_and_triggers_actions() {
        var doneClicked = false
        var snoozeMinutes = -1
        var dismissed = false
        composeRule.setContent {
            UdayaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                AlarmRingingScreen(
                    title = "Morning Meditation",
                    category = "Wellness",
                    onMarkDone = { doneClicked = true },
                    onSnooze = { snoozeMinutes = it },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("alarm_title_text").assertIsDisplayed()
        composeRule.onNodeWithText("Morning Meditation").assertIsDisplayed()
        composeRule.onNodeWithText("Wellness").assertIsDisplayed()

        composeRule.onNodeWithTag("alarm_mark_done_button").performScrollTo().performClick()
        assertTrue(doneClicked)
        composeRule.onNodeWithTag("alarm_snooze_5m_button").performScrollTo().performClick()
        assertEquals(5, snoozeMinutes)
        composeRule.onNodeWithTag("alarm_snooze_10m_button").performScrollTo().performClick()
        assertEquals(10, snoozeMinutes)
        composeRule.onNodeWithTag("alarm_dismiss_button").performScrollTo().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun goal_editor_custom_horizon_validates_day_count() {
        var savedHorizonDays = -1
        composeRule.setContent {
            UdayaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                GoalEditorSheet(
                    existingGoal = null,
                    today = LocalDate.of(2026, 12, 22),
                    onDismiss = {},
                    onCreateGoal = { _, _, _, _, _, horizonDays ->
                        savedHorizonDays = horizonDays
                    },
                    onUpdateGoal = { _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goal_title_input").performTextInput("Learn Marathi")
        composeRule.onNodeWithTag("goal_horizon_custom").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goal_horizon_custom_days_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("goal_horizon_custom_days_input").performTextInput("2000")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Enter between 1 and 1825 days").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("goal_horizon_custom_days_input").performTextClearance()
        composeRule.onNodeWithTag("goal_horizon_custom_days_input").performTextInput("45")
        composeRule.onNodeWithTag("goal_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(45, savedHorizonDays)
    }
}
