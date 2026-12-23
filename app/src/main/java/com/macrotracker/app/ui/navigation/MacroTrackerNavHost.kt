package com.macrotracker.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.ui.favorites.FavoritesScreen
import com.macrotracker.app.ui.history.DayDetailScreen
import com.macrotracker.app.ui.history.HistoryScreen
import com.macrotracker.app.ui.logger.MealLoggerScreen
import com.macrotracker.app.ui.settings.SettingsScreen
import com.macrotracker.app.ui.today.TodayScreen

enum class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("today", "Today", Icons.Rounded.Today, Icons.Outlined.Today),
    HISTORY("history", "History", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    FAVORITES("favorites", "Favorites", Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

object Routes {
    const val LOGGER_BASE = "logger"
    const val LOGGER_PATTERN = "logger?daySessionId={daySessionId}&mealId={mealId}&manual={manual}"
    const val DAY_DETAIL_BASE = "day_detail"
    const val DAY_DETAIL_PATTERN = "day_detail/{daySessionId}"

    fun logger(
        daySessionId: Long? = null,
        mealId: Long? = null,
        manual: Boolean = false
    ): String {
        val sessionArg = daySessionId ?: -1L
        val mealArg = mealId ?: -1L
        return "$LOGGER_BASE?daySessionId=$sessionArg&mealId=$mealArg&manual=$manual"
    }

    fun dayDetail(daySessionId: Long): String = "$DAY_DETAIL_BASE/$daySessionId"
}

@Composable
fun MacroTrackerAppRoot(repository: MacroRepository) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val showBottomBar = TopLevelTab.entries.any { tab ->
        currentDestination?.route == tab.route
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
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
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelTab.TODAY.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(TopLevelTab.TODAY.route) {
                TodayScreen(
                    repository = repository,
                    onOpenAiLogger = { sessionId ->
                        navController.navigate(Routes.logger(daySessionId = sessionId, manual = false))
                    },
                    onOpenManualLogger = { sessionId ->
                        navController.navigate(Routes.logger(daySessionId = sessionId, manual = true))
                    },
                    onEditMeal = { sessionId, mealId ->
                        navController.navigate(Routes.logger(daySessionId = sessionId, mealId = mealId, manual = false))
                    },
                    onGoToSettings = {
                        navController.navigate(TopLevelTab.SETTINGS.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(TopLevelTab.HISTORY.route) {
                HistoryScreen(
                    repository = repository,
                    onOpenDayDetail = { sessionId ->
                        navController.navigate(Routes.dayDetail(sessionId))
                    }
                )
            }

            composable(TopLevelTab.FAVORITES.route) {
                FavoritesScreen(repository = repository)
            }

            composable(TopLevelTab.SETTINGS.route) {
                SettingsScreen(repository = repository)
            }

            composable(
                route = Routes.LOGGER_PATTERN,
                arguments = listOf(
                    navArgument("daySessionId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("mealId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("manual") { type = NavType.BoolType; defaultValue = false }
                )
            ) { entry ->
                val sessionIdArg = entry.arguments?.getLong("daySessionId") ?: -1L
                val mealIdArg = entry.arguments?.getLong("mealId") ?: -1L
                val manual = entry.arguments?.getBoolean("manual") ?: false
                MealLoggerScreen(
                    repository = repository,
                    daySessionId = sessionIdArg.takeIf { it > 0L },
                    mealId = mealIdArg.takeIf { it > 0L },
                    startManual = manual,
                    onBack = { navController.popBackStack() },
                    onGoToSettings = {
                        navController.navigate(TopLevelTab.SETTINGS.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(
                route = Routes.DAY_DETAIL_PATTERN,
                arguments = listOf(
                    navArgument("daySessionId") { type = NavType.LongType }
                )
            ) { entry ->
                val sessionId = entry.arguments?.getLong("daySessionId") ?: return@composable
                DayDetailScreen(
                    repository = repository,
                    daySessionId = sessionId,
                    onBack = { navController.popBackStack() },
                    onAddMeal = {
                        navController.navigate(Routes.logger(daySessionId = sessionId, manual = false))
                    },
                    onEditMeal = { mealId ->
                        navController.navigate(Routes.logger(daySessionId = sessionId, mealId = mealId, manual = false))
                    }
                )
            }
        }
    }
}
