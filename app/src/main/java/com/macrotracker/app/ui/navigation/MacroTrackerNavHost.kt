package com.macrotracker.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalDining
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.ui.components.WindowWidthBucket
import com.macrotracker.app.ui.components.windowWidthBucket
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

    val showTopLevelNav = TopLevelTab.entries.any { tab ->
        currentDestination?.route == tab.route
    }

    val navigateToTab: (TopLevelTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val bucket = windowWidthBucket(maxWidth)

        if (!showTopLevelNav) {
            MacroNavHost(
                navController = navController,
                repository = repository,
                onNavigateToSettings = { navigateToTab(TopLevelTab.SETTINGS) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            when (bucket) {
                WindowWidthBucket.COMPACT -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
                            MacroNavHost(
                                navController = navController,
                                repository = repository,
                                onNavigateToSettings = { navigateToTab(TopLevelTab.SETTINGS) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            TopLevelTab.entries.forEach { tab ->
                                val selected = currentDestination.isOnTab(tab)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab) },
                                    alwaysShowLabel = true,
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }

                WindowWidthBucket.MEDIUM -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .padding(top = 12.dp, bottom = 12.dp)
                                        .size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalDining,
                                            contentDescription = "MacroTracker",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxHeight()
                                .navigationBarsPadding()
                        ) {
                            TopLevelTab.entries.forEach { tab ->
                                val selected = currentDestination.isOnTab(tab)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .navigationBarsPadding()
                        ) {
                            MacroNavHost(
                                navController = navController,
                                repository = repository,
                                onNavigateToSettings = { navigateToTab(TopLevelTab.SETTINGS) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                WindowWidthBucket.EXPANDED -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .width(224.dp)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocalDining,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "MacroTracker",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                TopLevelTab.entries.forEach { tab ->
                                    val selected = currentDestination.isOnTab(tab)
                                    NavigationDrawerItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab) },
                                        shape = RoundedCornerShape(14.dp),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        },
                                        colors = NavigationDrawerItemDefaults.colors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            unselectedContainerColor = Color.Transparent,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .navigationBarsPadding()
                        ) {
                            MacroNavHost(
                                navController = navController,
                                repository = repository,
                                onNavigateToSettings = { navigateToTab(TopLevelTab.SETTINGS) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun NavDestination?.isOnTab(tab: TopLevelTab): Boolean =
    this?.hierarchy?.any { it.route == tab.route } == true

@Composable
private fun MacroNavHost(
    navController: NavHostController,
    repository: MacroRepository,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = TopLevelTab.TODAY.route,
        enterTransition = { fadeIn(animationSpec = tween(180)) },
        exitTransition = { fadeOut(animationSpec = tween(150)) },
        popEnterTransition = { fadeIn(animationSpec = tween(180)) },
        popExitTransition = { fadeOut(animationSpec = tween(150)) },
        modifier = modifier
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
                onGoToSettings = onNavigateToSettings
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
                onGoToSettings = onNavigateToSettings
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
