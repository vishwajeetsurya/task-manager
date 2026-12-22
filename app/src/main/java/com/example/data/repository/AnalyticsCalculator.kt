package com.example.data.repository

import com.example.data.local.entity.DailyReflectionEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalWithMilestones
import com.example.data.local.entity.HabitWithLogs
import com.example.data.local.entity.TaskLogEntity
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.GoalStatus
import com.example.data.model.TaskLogStatus
import java.time.LocalDate
import java.time.YearMonth

data class DayAnalyticsPoint(
    val date: LocalDate,
    val completedCount: Int,
    val scheduledCount: Int,
    val focusMinutes: Int
) {
    val completionRate: Float
        get() = if (scheduledCount > 0) (completedCount.toFloat() / scheduledCount).coerceIn(0f, 1f) else 0f
}

data class GoalProgressSummary(
    val activeCount: Int = 0,
    val completedCount: Int = 0,
    val averageProgressPercent: Int = 0
)

data class HeatmapDayCell(
    val date: LocalDate,
    val completedCount: Int,
    val scheduledCount: Int,
    val intensity: Float // 0f..1f strictly based on scheduled items
)

data class InsightsAnalytics(
    val hasAnyData: Boolean = false,
    val todayCompletedScheduled: Int = 0,
    val todayTotalScheduled: Int = 0,
    val todayCompletionRate: Float = 0f,
    val totalHabitsCompleted: Int = 0,
    val totalTasksCompleted: Int = 0,
    val habitConsistencyPercent: Int = 0,
    val totalFocusMinutes: Int = 0,
    val last7DaysFocusMinutes: Int = 0,
    val bestStreakDays: Int = 0,
    val averageMood: Float? = null,
    val totalReflections: Int = 0,
    val goalSummary: GoalProgressSummary = GoalProgressSummary(),
    val last7Days: List<DayAnalyticsPoint> = emptyList(),
    val last30Days: List<DayAnalyticsPoint> = emptyList(),
    val currentMonthHeatmap: List<HeatmapDayCell> = emptyList(),
    val currentMonth: YearMonth = YearMonth.now()
)

/**
 * Pure, deterministic offline analytics calculator.
 * All completion rates are calculated strictly from applicable scheduled active tasks and habits
 * (never inflated or diluted by unscheduled or archived tasks).
 */
object AnalyticsCalculator {

    fun calculate(
        tasks: List<TaskWithRecurrence>,
        taskLogs: List<TaskLogEntity>,
        habits: List<HabitWithLogs>,
        goals: List<GoalWithMilestones>,
        focusSessions: List<FocusSessionEntity>,
        reflections: List<DailyReflectionEntity>,
        today: LocalDate
    ): InsightsAnalytics {
        val activeTasks = tasks.filter { !it.task.isArchived }
        val activeHabits = habits.filter { !it.habit.isArchived }
        val completedHabitLogs = habits.flatMap { it.logs }.filter { it.isCompleted }
        val completedTaskLogs = taskLogs.filter { it.status == TaskLogStatus.COMPLETED }

        val last30Days = (29L downTo 0L).map { offset ->
            computeDayPoint(
                date = today.minusDays(offset),
                activeTasks = activeTasks,
                taskLogs = taskLogs,
                activeHabits = activeHabits,
                focusSessions = focusSessions
            )
        }
        val last7Days = last30Days.takeLast(7)
        val todayPoint = last30Days.lastOrNull() ?: DayAnalyticsPoint(today, 0, 0, 0)

        val currentMonth = YearMonth.from(today)
        val habitConsistencyPercent = computeOverallHabitConsistency(activeHabits, currentMonth, today)

        val totalFocusMinutes = focusSessions.sumOf { it.durationSeconds } / 60
        val sevenDaysAgo = today.minusDays(6)
        val last7FocusMinutes = focusSessions
            .filter { !it.date.isBefore(sevenDaysAgo) && !it.date.isAfter(today) }
            .sumOf { it.durationSeconds } / 60

        val bestStreak = habits.maxOfOrNull {
            UdayaRepository.computeHabitStreak(it.logs, today, it.habit)
        } ?: 0

        val avgMood = reflections
            .takeIf { it.isNotEmpty() }
            ?.map { it.mood }
            ?.average()
            ?.toFloat()

        val goalSummary = computeGoalSummary(goals, tasks)
        val heatmap = computeMonthHeatmap(
            month = currentMonth,
            today = today,
            activeTasks = activeTasks,
            taskLogs = taskLogs,
            activeHabits = activeHabits
        )

        val hasAny = completedHabitLogs.isNotEmpty() ||
            completedTaskLogs.isNotEmpty() ||
            focusSessions.isNotEmpty() ||
            reflections.isNotEmpty() ||
            activeHabits.isNotEmpty() ||
            activeTasks.isNotEmpty() ||
            goals.isNotEmpty()

        return InsightsAnalytics(
            hasAnyData = hasAny,
            todayCompletedScheduled = todayPoint.completedCount,
            todayTotalScheduled = todayPoint.scheduledCount,
            todayCompletionRate = todayPoint.completionRate,
            totalHabitsCompleted = completedHabitLogs.size,
            totalTasksCompleted = completedTaskLogs.size,
            habitConsistencyPercent = habitConsistencyPercent,
            totalFocusMinutes = totalFocusMinutes,
            last7DaysFocusMinutes = last7FocusMinutes,
            bestStreakDays = bestStreak,
            averageMood = avgMood,
            totalReflections = reflections.size,
            goalSummary = goalSummary,
            last7Days = last7Days,
            last30Days = last30Days,
            currentMonthHeatmap = heatmap,
            currentMonth = currentMonth
        )
    }

    /**
     * Computes completion stats for a single calendar date strictly against
     * active tasks & active habits scheduled on [date].
     */
    fun computeDayPoint(
        date: LocalDate,
        activeTasks: List<TaskWithRecurrence>,
        taskLogs: List<TaskLogEntity>,
        activeHabits: List<HabitWithLogs>,
        focusSessions: List<FocusSessionEntity>
    ): DayAnalyticsPoint {
        val scheduledTasks = activeTasks.filter {
            !it.task.isArchived && UdayaRepository.isTaskScheduledOnDate(it, date)
        }
        val completedScheduledTasks = scheduledTasks.count {
            UdayaRepository.isTaskCompletedOnDate(it, taskLogs, date)
        }

        val scheduledHabits = activeHabits.filter {
            !it.habit.isArchived && UdayaRepository.isHabitScheduledOnDate(it.habit, date)
        }
        val completedScheduledHabits = scheduledHabits.count { hw ->
            hw.logs.any { it.date == date && it.isCompleted }
        }

        val focusOnDay = focusSessions
            .filter { it.date == date }
            .sumOf { it.durationSeconds } / 60

        return DayAnalyticsPoint(
            date = date,
            completedCount = completedScheduledTasks + completedScheduledHabits,
            scheduledCount = scheduledTasks.size + scheduledHabits.size,
            focusMinutes = focusOnDay
        )
    }

    fun computeOverallHabitConsistency(
        activeHabits: List<HabitWithLogs>,
        month: YearMonth,
        today: LocalDate
    ): Int {
        if (activeHabits.isEmpty()) return 0
        val start = month.atDay(1)
        val end = if (month == YearMonth.from(today)) today else month.atEndOfMonth()
        if (end.isBefore(start)) return 0

        var scheduledTotal = 0
        var completedTotal = 0
        activeHabits.filter { !it.habit.isArchived }.forEach { hw ->
            val doneDates = hw.logs.filter { it.isCompleted }.map { it.date }.toSet()
            var cursor = start
            while (!cursor.isAfter(end)) {
                if (UdayaRepository.isHabitScheduledOnDate(hw.habit, cursor)) {
                    scheduledTotal++
                    if (cursor in doneDates) completedTotal++
                }
                cursor = cursor.plusDays(1)
            }
        }
        if (scheduledTotal == 0) return 0
        return ((completedTotal * 100f) / scheduledTotal).toInt().coerceIn(0, 100)
    }

    fun computeGoalProgress(
        milestonesDone: Int,
        milestonesTotal: Int,
        linkedTasksDone: Int,
        linkedTasksTotal: Int,
        status: GoalStatus
    ): Float {
        val total = milestonesTotal + linkedTasksTotal
        val done = milestonesDone + linkedTasksDone
        return when {
            total > 0 -> (done.toFloat() / total).coerceIn(0f, 1f)
            status == GoalStatus.COMPLETED -> 1f
            else -> 0f
        }
    }

    fun computeGoalSummary(
        goals: List<GoalWithMilestones>,
        tasks: List<TaskWithRecurrence>
    ): GoalProgressSummary {
        val nonArchived = goals.filter { it.goal.status != GoalStatus.ARCHIVED }
        if (nonArchived.isEmpty()) return GoalProgressSummary()
        val activeCount = nonArchived.count { it.goal.status == GoalStatus.ACTIVE }
        val completedCount = nonArchived.count { it.goal.status == GoalStatus.COMPLETED }
        val avgPercent = nonArchived.map { gw ->
            val linked = tasks.filter { it.task.goalId == gw.goal.id }
            computeGoalProgress(
                milestonesDone = gw.milestones.count { it.isCompleted },
                milestonesTotal = gw.milestones.size,
                linkedTasksDone = linked.count { it.task.isCompleted },
                linkedTasksTotal = linked.size,
                status = gw.goal.status
            )
        }.average()
            .let { (it * 100).toInt().coerceIn(0, 100) }

        return GoalProgressSummary(
            activeCount = activeCount,
            completedCount = completedCount,
            averageProgressPercent = avgPercent
        )
    }

    fun computeMonthHeatmap(
        month: YearMonth,
        today: LocalDate,
        activeTasks: List<TaskWithRecurrence>,
        taskLogs: List<TaskLogEntity>,
        activeHabits: List<HabitWithLogs>
    ): List<HeatmapDayCell> {
        val daysInMonth = month.lengthOfMonth()
        return (1..daysInMonth).map { day ->
            val date = month.atDay(day)
            if (date.isAfter(today)) {
                HeatmapDayCell(date = date, completedCount = 0, scheduledCount = 0, intensity = 0f)
            } else {
                val point = computeDayPoint(
                    date = date,
                    activeTasks = activeTasks,
                    taskLogs = taskLogs,
                    activeHabits = activeHabits,
                    focusSessions = emptyList()
                )
                HeatmapDayCell(
                    date = date,
                    completedCount = point.completedCount,
                    scheduledCount = point.scheduledCount,
                    intensity = point.completionRate
                )
            }
        }
    }
}
