package com.example.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.HabitWithLogs
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.AppLanguage
import com.example.data.model.GoalStatus
import com.example.ui.navigation.UDAYA_TOP_LEVEL_TABS
import com.example.ui.navigation.UdayaRoute
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PrivacyInfoScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.sheets.FocusTimerSheet
import com.example.ui.sheets.GoalEditorSheet
import com.example.ui.sheets.HabitEditorSheet
import com.example.ui.sheets.QuickAddSheet
import com.example.ui.sheets.QuickAddType
import com.example.ui.sheets.ReflectionSheet
import com.example.ui.state.TaskUndoMessage
import com.example.ui.state.UdayaEvent
import com.example.ui.state.UdayaViewModel
import com.example.ui.theme.UdayaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UdayaApp(
    viewModel: UdayaViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current

    val targetLocale = remember(state.preferences.language, baseConfig) {
        when (state.preferences.language) {
            AppLanguage.SYSTEM -> baseConfig.locales[0] ?: Locale.getDefault()
            AppLanguage.ENGLISH -> Locale.forLanguageTag("en")
            AppLanguage.MARATHI -> Locale.forLanguageTag("mr")
        }
    }
    val localizedConfig = remember(targetLocale, baseConfig) {
        Configuration(baseConfig).apply { setLocale(targetLocale) }
    }
    val localizedContext: Context = remember(localizedConfig, baseContext) {
        val resourcesContext = baseContext.createConfigurationContext(localizedConfig)
        object : ContextWrapper(baseContext) {
            override fun getResources(): Resources = resourcesContext.resources
        }
    }
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
        ?: remember(baseContext) { baseContext.findOwner<ActivityResultRegistryOwner>() }
    val backPressedDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
        ?: remember(baseContext) { baseContext.findOwner<OnBackPressedDispatcherOwner>() }
    val isDevanagari = targetLocale.language == "mr" || targetLocale.language == "hi"

    val providedValues = buildList {
        add(LocalContext provides localizedContext)
        add(LocalConfiguration provides localizedConfig)
        activityResultRegistryOwner?.let { add(LocalActivityResultRegistryOwner provides it) }
        backPressedDispatcherOwner?.let { add(LocalOnBackPressedDispatcherOwner provides it) }
    }.toTypedArray()

    CompositionLocalProvider(*providedValues) {
        UdayaTheme(
            themeMode = state.preferences.themeMode,
            dynamicColor = state.preferences.dynamicColor,
            isDevanagariLocale = isDevanagari
        ) {
            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                else -> {
                    AnimatedContent(
                        targetState = state.preferences.onboardingCompleted,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "onboarding_gate"
                    ) { onboarded ->
                        if (!onboarded) {
                            OnboardingScreen(
                                selectedLanguage = state.preferences.language,
                                onLanguageChange = viewModel::setLanguage,
                                reminderEnabled = state.preferences.morningReminderEnabled,
                                onReminderToggle = { enabled ->
                                    viewModel.setMorningReminder(
                                        enabled = enabled,
                                        hour = state.preferences.morningReminderHour,
                                        minute = state.preferences.morningReminderMinute
                                    )
                                },
                                initialDisplayName = state.preferences.displayName,
                                initialPrimaryGoal = state.preferences.primaryGoal,
                                onFinish = { goal, template, seed, displayName ->
                                    viewModel.completeOnboarding(goal, template, seed, displayName)
                                }
                            )
                        } else {
                            UdayaMainShell(
                                state = state,
                                viewModel = viewModel,
                                localizedContext = localizedContext
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UdayaMainShell(
    state: com.example.ui.state.UdayaUiState,
    viewModel: UdayaViewModel,
    localizedContext: Context
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val focusTimerState by viewModel.focusTimer.collectAsStateWithLifecycle()

    // Ensure a running focus timer completes accurately even if the sheet is closed.
    LaunchedEffect(focusTimerState.isRunning) {
        while (focusTimerState.isRunning) {
            delay(500L)
            viewModel.checkAndCompleteFocusIfDue()
        }
    }

    LaunchedEffect(viewModel, localizedContext) {
        viewModel.events.collect { event ->
            when (event) {
                is UdayaEvent.TaskUndoAvailable -> {
                    val msgRes = when (event.messageType) {
                        TaskUndoMessage.COMPLETED -> R.string.snackbar_task_completed
                        TaskUndoMessage.REOPENED -> R.string.snackbar_task_reopened
                        TaskUndoMessage.SKIPPED -> R.string.snackbar_task_skipped
                        TaskUndoMessage.ARCHIVED -> R.string.snackbar_task_archived
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = localizedContext.getString(msgRes),
                        actionLabel = localizedContext.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoTaskAction(event.snapshot)
                    }
                }
            }
        }
    }

    val isSettingsScreen = currentDestination?.hasRoute<UdayaRoute.Settings>() == true
    val isPrivacyScreen = currentDestination?.hasRoute<UdayaRoute.PrivacyInfo>() == true
    val isSubScreen = isSettingsScreen || isPrivacyScreen
    val currentTab = UDAYA_TOP_LEVEL_TABS.firstOrNull { tab ->
        when (tab.route) {
            UdayaRoute.Today -> currentDestination?.hasRoute<UdayaRoute.Today>() == true
            UdayaRoute.Calendar -> currentDestination?.hasRoute<UdayaRoute.Calendar>() == true
            UdayaRoute.Habits -> currentDestination?.hasRoute<UdayaRoute.Habits>() == true
            UdayaRoute.Goals -> currentDestination?.hasRoute<UdayaRoute.Goals>() == true
            UdayaRoute.Insights -> currentDestination?.hasRoute<UdayaRoute.Insights>() == true
            UdayaRoute.Settings, UdayaRoute.PrivacyInfo -> false
        }
    } ?: UDAYA_TOP_LEVEL_TABS.first()

    var quickAddSheetType by remember { mutableStateOf<QuickAddType?>(null) }
    var editingTask by remember { mutableStateOf<TaskWithRecurrence?>(null) }
    var editingHabit by remember { mutableStateOf<HabitWithLogs?>(null) }
    var showFocusSheet by remember { mutableStateOf(false) }
    var reflectionSheetDate by remember { mutableStateOf<LocalDate?>(null) }
    var showGoalEditorSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }

    val topBarTitle = when {
        isPrivacyScreen -> stringResource(R.string.privacy_title)
        isSettingsScreen -> stringResource(R.string.nav_settings)
        else -> stringResource(currentTab.labelRes)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = topBarTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        if (isSubScreen) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back)
                                )
                            }
                        }
                    },
                    actions = {
                        if (!isSubScreen) {
                            IconButton(
                                onClick = {
                                    navController.navigate(UdayaRoute.Settings) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier.testTag("top_bar_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.cd_settings)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!isSubScreen && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        UDAYA_TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentTab.route == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!isSubScreen) {
                    FloatingActionButton(
                        onClick = {
                            editingTask = null
                            if (currentTab.route == UdayaRoute.Goals) {
                                editingGoal = null
                                showGoalEditorSheet = true
                            } else {
                                quickAddSheetType = when (currentTab.route) {
                                    UdayaRoute.Habits -> QuickAddType.HABIT
                                    else -> QuickAddType.TASK
                                }
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("quick_add_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_quick_add)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!isSubScreen && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        UDAYA_TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentTab.route == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = UdayaRoute.Today
                    ) {
                        composable<UdayaRoute.Today> {
                            TodayScreen(
                                state = state,
                                onToggleTask = { id -> viewModel.toggleTask(id, state.today) },
                                onEditTask = { taskItem ->
                                    editingTask = taskItem
                                    quickAddSheetType = QuickAddType.TASK
                                },
                                onSkipTask = { id, reason -> viewModel.skipTask(id, state.today, reason) },
                                onUnskipTask = { id -> viewModel.unskipTask(id, state.today) },
                                onArchiveTask = { id -> viewModel.setTaskArchived(id, true) },
                                onRestoreTask = { id -> viewModel.setTaskArchived(id, false) },
                                onDeleteTask = viewModel::deleteTask,
                                onReorderTasks = viewModel::reorderTasks,
                                onIncrementHabit = { id -> viewModel.incrementHabit(id, state.today) },
                                onToggleHabit = { id -> viewModel.toggleHabit(id, state.today) },
                                onOpenQuickAdd = {
                                    editingTask = null
                                    quickAddSheetType = QuickAddType.TASK
                                },
                                onOpenReflection = {
                                    reflectionSheetDate = state.today
                                },
                                onOpenFocusTimer = { showFocusSheet = true },
                                onApplySuggestionShorter = { suggestion ->
                                    viewModel.applySuggestionShorter(suggestion)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            localizedContext.getString(R.string.suggestion_applied_snackbar)
                                        )
                                    }
                                },
                                onApplySuggestionMove = { suggestion ->
                                    viewModel.applySuggestionMoveSlot(suggestion)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            localizedContext.getString(R.string.suggestion_applied_snackbar)
                                        )
                                    }
                                },
                                onApplySuggestionSplit = { suggestion, part1, part2 ->
                                    viewModel.applySuggestionSplit(suggestion, part1, part2)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            localizedContext.getString(R.string.suggestion_applied_snackbar)
                                        )
                                    }
                                },
                                onDismissSuggestion = viewModel::dismissSuggestion,
                                onOpenSettings = {
                                    navController.navigate(UdayaRoute.Settings) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }
                        composable<UdayaRoute.Calendar> {
                            CalendarScreen(
                                state = state,
                                onSelectDate = viewModel::selectCalendarDate,
                                onToggleTask = viewModel::toggleTask,
                                onDeleteTask = viewModel::deleteTask,
                                onOpenReflection = { date -> reflectionSheetDate = date }
                            )
                        }
                        composable<UdayaRoute.Habits> {
                            HabitsScreen(
                                state = state,
                                onIncrementHabit = { id -> viewModel.incrementHabit(id, state.today) },
                                onToggleHabit = { id -> viewModel.toggleHabit(id, state.today) },
                                onEditHabit = { editingHabit = it },
                                onSetArchived = viewModel::setHabitArchived,
                                onDeleteHabit = viewModel::deleteHabit,
                                onCreateHabitClick = {
                                    editingTask = null
                                    quickAddSheetType = QuickAddType.HABIT
                                }
                            )
                        }
                        composable<UdayaRoute.Goals> {
                            GoalsScreen(
                                state = state,
                                onEditGoal = { goal ->
                                    editingGoal = goal
                                    showGoalEditorSheet = true
                                },
                                onArchiveGoal = viewModel::setGoalArchived,
                                onToggleMilestone = viewModel::toggleMilestone,
                                onAddMilestone = viewModel::addMilestone,
                                onDeleteMilestone = viewModel::deleteMilestone,
                                onLinkTask = viewModel::linkTaskToGoal,
                                onToggleTask = { id -> viewModel.toggleTask(id, state.today) },
                                onSaveWeeklyReview = viewModel::saveGoalWeeklyReview,
                                onDeleteGoal = viewModel::deleteGoal,
                                onCreateGoalClick = {
                                    editingGoal = null
                                    showGoalEditorSheet = true
                                }
                            )
                        }
                        composable<UdayaRoute.Insights> {
                            InsightsScreen(state = state)
                        }
                        composable<UdayaRoute.Settings> {
                            SettingsScreen(
                                preferences = state.preferences,
                                onThemeModeChange = viewModel::setThemeMode,
                                onDynamicColorChange = viewModel::setDynamicColor,
                                onLanguageChange = viewModel::setLanguage,
                                onDisplayNameChange = viewModel::setDisplayName,
                                onMorningReminderChange = { enabled ->
                                    viewModel.setMorningReminder(
                                        enabled = enabled,
                                        hour = state.preferences.morningReminderHour,
                                        minute = state.preferences.morningReminderMinute
                                    )
                                },
                                onQuietHoursChange = viewModel::setQuietHours,
                                onAllowAlarmsDuringQuietHoursChange = viewModel::setAllowAlarmsDuringQuietHours,
                                onExportBackupJson = viewModel::exportBackupJson,
                                onValidateBackupJson = viewModel::validateBackupJson,
                                onConfirmImportBackup = viewModel::importBackupPayload,
                                onOpenPrivacyInfo = {
                                    navController.navigate(UdayaRoute.PrivacyInfo) {
                                        launchSingleTop = true
                                    }
                                },
                                onDeleteAllData = viewModel::deleteAllLocalData,
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onReplayOnboarding = {
                                    navController.popBackStack()
                                    viewModel.replayOnboarding()
                                }
                            )
                        }
                        composable<UdayaRoute.PrivacyInfo> {
                            PrivacyInfoScreen()
                        }
                    }
                }
            }
        }

        quickAddSheetType?.let { initialType ->
            QuickAddSheet(
                initialType = initialType,
                defaultDate = if (currentTab.route == UdayaRoute.Calendar) {
                    state.selectedCalendarDate
                } else {
                    state.today
                },
                existingReflection = state.todayReflection,
                editingTask = editingTask,
                availableGoals = state.goals.map { it.goal }.filter { it.status != GoalStatus.ARCHIVED },
                onDismiss = {
                    quickAddSheetType = null
                    editingTask = null
                },
                onCreateTask = viewModel::createTask,
                onUpdateTask = viewModel::updateTask,
                onCreateHabit = viewModel::createHabit,
                onCreateGoal = { title, desc, category, targetDate, firstMilestone, horizonDays ->
                    viewModel.createGoal(title, desc, category, targetDate, firstMilestone, horizonDays)
                },
                onSaveReflection = { date, mood, energy, gratitude, highlights, tomorrowFocus ->
                    viewModel.saveReflection(date, mood, energy, gratitude, highlights, tomorrowFocus)
                }
            )
        }

        editingHabit?.let { habitItem ->
            HabitEditorSheet(
                habit = habitItem.habit,
                onDismiss = { editingHabit = null },
                onSave = viewModel::updateHabit
            )
        }

        if (showGoalEditorSheet) {
            GoalEditorSheet(
                existingGoal = editingGoal,
                today = state.today,
                onDismiss = {
                    showGoalEditorSheet = false
                    editingGoal = null
                },
                onCreateGoal = viewModel::createGoal,
                onUpdateGoal = viewModel::updateGoal
            )
        }

        reflectionSheetDate?.let { initialDate ->
            ReflectionSheet(
                initialDate = initialDate,
                today = state.today,
                reflections = state.reflections,
                onSaveReflection = { date, mood, energy, gratitude, highlights, tomorrowFocus, wins, top3 ->
                    viewModel.saveReflection(date, mood, energy, gratitude, highlights, tomorrowFocus, wins, top3)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            localizedContext.getString(R.string.reflection_saved_snackbar)
                        )
                    }
                },
                onDismiss = { reflectionSheetDate = null }
            )
        }

        if (showFocusSheet) {
            FocusTimerSheet(
                timerState = focusTimerState,
                tasks = state.tasks,
                sessions = state.focusSessions,
                onSelectPreset = viewModel::selectFocusPreset,
                onCustomMinutesChange = viewModel::setFocusCustomMinutes,
                onSelectLinkedTask = viewModel::setFocusLinkedTask,
                onStartOrResume = viewModel::startOrResumeFocus,
                onPause = viewModel::pauseFocus,
                onReset = viewModel::resetFocus,
                onSavePartial = viewModel::savePartialFocusSession,
                onCheckComplete = viewModel::checkAndCompleteFocusIfDue,
                onDismiss = { showFocusSheet = false }
            )
        }
    }
}

private inline fun <reified T> Context.findOwner(): T? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is T) return current
        current = current.baseContext
    }
    return current as? T
}
