package com.example.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import kotlinx.serialization.Serializable

@Serializable
sealed interface UdayaRoute {
    @Serializable
    data object Today : UdayaRoute

    @Serializable
    data object Calendar : UdayaRoute

    @Serializable
    data object Habits : UdayaRoute

    @Serializable
    data object Goals : UdayaRoute

    @Serializable
    data object Insights : UdayaRoute

    @Serializable
    data object Settings : UdayaRoute

    @Serializable
    data object PrivacyInfo : UdayaRoute
}

data class TopLevelTab(
    val route: UdayaRoute,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val UDAYA_TOP_LEVEL_TABS = listOf(
    TopLevelTab(
        route = UdayaRoute.Today,
        labelRes = R.string.nav_today,
        selectedIcon = Icons.Rounded.WbSunny,
        unselectedIcon = Icons.Outlined.WbSunny,
        testTag = "nav_tab_today"
    ),
    TopLevelTab(
        route = UdayaRoute.Calendar,
        labelRes = R.string.nav_calendar,
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_tab_calendar"
    ),
    TopLevelTab(
        route = UdayaRoute.Habits,
        labelRes = R.string.nav_habits,
        selectedIcon = Icons.Rounded.SelfImprovement,
        unselectedIcon = Icons.Outlined.SelfImprovement,
        testTag = "nav_tab_habits"
    ),
    TopLevelTab(
        route = UdayaRoute.Goals,
        labelRes = R.string.nav_goals,
        selectedIcon = Icons.Rounded.Flag,
        unselectedIcon = Icons.Outlined.Flag,
        testTag = "nav_tab_goals"
    ),
    TopLevelTab(
        route = UdayaRoute.Insights,
        labelRes = R.string.nav_insights,
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_insights"
    )
)
