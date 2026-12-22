package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.DayAnalyticsPoint
import com.example.data.repository.HeatmapDayCell
import com.example.ui.components.UdayaCard
import com.example.ui.components.UdayaEmptyState
import com.example.ui.components.UdayaProgressRing
import com.example.ui.components.UdayaSectionHeader
import com.example.ui.state.UdayaUiState
import com.example.ui.theme.UdayaThemeExtras
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class TrendRange { WEEKLY, MONTHLY }

@Composable
fun InsightsScreen(
    state: UdayaUiState,
    modifier: Modifier = Modifier
) {
    val insights = state.insights
    val extended = UdayaThemeExtras.colors
    var trendRange by remember { mutableStateOf(TrendRange.WEEKLY) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!insights.hasAnyData) {
            item(key = "insights_empty") {
                UdayaEmptyState(
                    title = stringResource(R.string.empty_insights_title),
                    body = stringResource(R.string.empty_insights_body),
                    icon = Icons.Outlined.BarChart,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        } else {
            // Daily completion rate ring (strictly scheduled items)
            item(key = "daily_rate_card") {
                UdayaCard(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    borderColor = null,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        UdayaProgressRing(
                            progress = insights.todayCompletionRate,
                            modifier = Modifier.size(76.dp),
                            strokeWidth = 8.dp,
                            indicatorColor = if (insights.todayTotalScheduled > 0 && insights.todayCompletionRate >= 1f) {
                                extended.success
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ) {
                            Text(
                                text = "${(insights.todayCompletionRate * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.insights_daily_rate_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (insights.todayTotalScheduled > 0) {
                                    stringResource(
                                        R.string.insights_daily_rate_subtitle,
                                        insights.todayCompletedScheduled,
                                        insights.todayTotalScheduled
                                    )
                                } else {
                                    stringResource(R.string.insights_no_scheduled_today)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            // Weekly / Monthly Trend Chart Card
            item(key = "trend_chart_card") {
                UdayaCard(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    UdayaSectionHeader(
                        title = stringResource(R.string.insights_trend_title),
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = trendRange == TrendRange.WEEKLY,
                                    onClick = { trendRange = TrendRange.WEEKLY },
                                    label = { Text(stringResource(R.string.insights_range_weekly)) },
                                    modifier = Modifier.testTag("insights_trend_weekly")
                                )
                                FilterChip(
                                    selected = trendRange == TrendRange.MONTHLY,
                                    onClick = { trendRange = TrendRange.MONTHLY },
                                    label = { Text(stringResource(R.string.insights_range_monthly)) },
                                    modifier = Modifier.testTag("insights_trend_monthly")
                                )
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    val points = if (trendRange == TrendRange.WEEKLY) insights.last7Days else insights.last30Days
                    TrendBarChart(
                        points = points,
                        isWeekly = trendRange == TrendRange.WEEKLY,
                        barColor = MaterialTheme.colorScheme.primary,
                        todayBarColor = extended.success,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        today = state.today
                    )
                }
            }

            // Focus Minutes & Habit Consistency Row
            item(key = "metrics_row_1") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        icon = Icons.Outlined.SelfImprovement,
                        label = stringResource(R.string.insights_habit_consistency),
                        value = "${insights.habitConsistencyPercent}%",
                        accentColor = extended.success,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        icon = Icons.Outlined.Timer,
                        label = stringResource(R.string.insights_focus_total_title),
                        value = "${insights.totalFocusMinutes}m",
                        subtitle = stringResource(R.string.insights_focus_last7, insights.last7DaysFocusMinutes),
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Tasks & Habits Completed Row
            item(key = "metrics_row_2") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        icon = Icons.Outlined.CheckCircle,
                        label = stringResource(R.string.insights_tasks_done_short),
                        value = "${insights.totalTasksCompleted}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        icon = Icons.Outlined.LocalFireDepartment,
                        label = stringResource(R.string.insights_best_streak),
                        value = "${insights.bestStreakDays}d",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Mood & Reflections Row
            item(key = "metrics_row_3") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        icon = Icons.Outlined.Mood,
                        label = stringResource(R.string.insights_avg_mood),
                        value = insights.averageMood?.let { String.format(Locale.getDefault(), "%.1f/5", it) } ?: "—",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        icon = Icons.Outlined.AutoStories,
                        label = stringResource(R.string.insights_reflections),
                        value = "${insights.totalReflections}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Goal Progress Summary Card
            item(key = "goal_summary_card") {
                val goalSummary = insights.goalSummary
                UdayaCard(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.insights_goal_summary_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${goalSummary.averageProgressPercent}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { goalSummary.averageProgressPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(MaterialTheme.shapes.small),
                        color = if (goalSummary.averageProgressPercent >= 100) extended.success else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (goalSummary.activeCount > 0 || goalSummary.completedCount > 0) {
                            stringResource(
                                R.string.insights_goal_summary_counts,
                                goalSummary.activeCount,
                                goalSummary.completedCount
                            )
                        } else {
                            stringResource(R.string.insights_goal_summary_empty)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Monthly Calendar Heatmap Card
            item(key = "calendar_heatmap_card") {
                MonthlyHeatmapCard(
                    month = insights.currentMonth,
                    cells = insights.currentMonthHeatmap,
                    today = state.today,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TrendBarChart(
    points: List<DayAnalyticsPoint>,
    isWeekly: Boolean,
    barColor: Color,
    todayBarColor: Color,
    trackColor: Color,
    today: LocalDate
) {
    val locale = Locale.getDefault()

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val slotWidth = size.width / points.size
            val barWidth = (slotWidth * (if (isWeekly) 0.48f else 0.65f))
                .coerceIn(4.dp.toPx(), 32.dp.toPx())
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            points.forEachIndexed { index, day ->
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = radius
                )
                if (day.scheduledCount > 0 && day.completedCount > 0) {
                    val ratio = day.completionRate.coerceIn(0.08f, 1f)
                    val barHeight = size.height * ratio
                    drawRoundRect(
                        color = if (day.date == today) todayBarColor else barColor,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = radius
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (isWeekly) {
            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEach { day ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (day.date == today) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (day.date == today) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = if (day.scheduledCount > 0) "${(day.completionRate * 100).toInt()}%" else "—",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val first = points.firstOrNull()?.date
            val last = points.lastOrNull()?.date
            val fmt = remember { DateTimeFormatter.ofPattern("d MMM", locale) }
            if (first != null && last != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = first.format(fmt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = last.format(fmt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyHeatmapCard(
    month: YearMonth,
    cells: List<HeatmapDayCell>,
    today: LocalDate,
    modifier: Modifier = Modifier
) {
    val locale = Locale.getDefault()
    val extended = UdayaThemeExtras.colors
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", locale) }
    val firstOfMonth = month.atDay(1)
    val leadingEmpty = firstOfMonth.dayOfWeek.value - 1
    val totalSlots = ((leadingEmpty + cells.size + 6) / 7) * 7
    val baseColor = extended.success
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

    UdayaCard(
        modifier = modifier,
        contentPadding = PaddingValues(18.dp)
    ) {
        UdayaSectionHeader(
            title = stringResource(R.string.insights_heatmap_title),
            trailing = {
                Text(
                    text = month.format(monthFormatter),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
        Spacer(modifier = Modifier.height(10.dp))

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

        Spacer(modifier = Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (week in 0 until (totalSlots / 7)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (dow in 0..6) {
                        val idx = week * 7 + dow - leadingEmpty
                        if (idx in cells.indices) {
                            val cell = cells[idx]
                            val cellColor = when {
                                cell.date.isAfter(today) -> Color.Transparent
                                cell.scheduledCount == 0 || cell.completedCount == 0 -> emptyColor
                                cell.intensity < 0.35f -> baseColor.copy(alpha = 0.30f)
                                cell.intensity < 0.70f -> baseColor.copy(alpha = 0.62f)
                                else -> baseColor
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = cellColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${cell.date.dayOfMonth}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (cell.date == today) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = when {
                                            cell.intensity >= 0.70f && cell.completedCount > 0 -> Color.White
                                            cell.date == today -> MaterialTheme.colorScheme.primary
                                            cell.date.isAfter(today) -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = stringResource(R.string.insights_heatmap_less),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(6.dp))
            listOf(emptyColor, baseColor.copy(alpha = 0.3f), baseColor.copy(alpha = 0.62f), baseColor).forEach { color ->
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(color)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = stringResource(R.string.insights_heatmap_more),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    UdayaCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
