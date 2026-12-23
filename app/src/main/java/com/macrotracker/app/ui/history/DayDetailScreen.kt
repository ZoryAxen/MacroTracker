package com.macrotracker.app.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macrotracker.app.data.local.DaySessionWithMeals
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.formatCalories
import com.macrotracker.app.domain.formatMacro
import com.macrotracker.app.domain.formatSessionRange
import com.macrotracker.app.ui.components.EditTargetsDialog
import com.macrotracker.app.ui.components.MealCard
import com.macrotracker.app.ui.components.ModernCard
import com.macrotracker.app.ui.components.ModernSectionHeader
import com.macrotracker.app.ui.components.SecondaryMacrosRow
import com.macrotracker.app.ui.components.adaptiveHorizontalPadding
import com.macrotracker.app.ui.components.windowWidthBucket
import com.macrotracker.app.ui.theme.AmberAccent
import com.macrotracker.app.ui.theme.StatusGreen
import com.macrotracker.app.ui.theme.TealPrimary
import com.macrotracker.app.ui.theme.tabular
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailScreen(
    repository: MacroRepository,
    daySessionId: Long,
    onBack: () -> Unit,
    onAddMeal: () -> Unit,
    onEditMeal: (Long) -> Unit
) {
    val sessionFlow = remember(daySessionId) { repository.observeSession(daySessionId) }
    val dayWithMeals by sessionFlow.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showEditTargets by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Column {
                        Text(
                            text = if (dayWithMeals?.session?.endedAt == null) "Current Day" else "Past Day",
                            style = MaterialTheme.typography.titleLarge
                        )
                        dayWithMeals?.let {
                            Text(
                                text = formatSessionRange(it.session.startedAt, it.session.endedAt),
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showEditTargets = true }) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Edit targets")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete day",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddMeal,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add meal to this day")
            }
        }
    ) { padding ->
        val day = dayWithMeals
        if (day == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Loading day...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        val onSaveFavorite: (Long, String) -> Unit = { mealId, title ->
            scope.launch {
                repository.saveMealAsFavorite(mealId)
                snackbarHostState.showSnackbar("Saved \"$title\" to Favorites.")
            }
        }
        val onLogAgain: (Long, String) -> Unit = { mealId, title ->
            scope.launch {
                repository.logMealAgainToActiveDay(mealId)
                snackbarHostState.showSnackbar("Logged \"$title\" to today.")
            }
        }
        val onDeleteMeal: (Long) -> Unit = { mealId ->
            scope.launch {
                repository.deleteMeal(mealId)
                snackbarHostState.showSnackbar("Meal deleted.")
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val horizontalPadding = adaptiveHorizontalPadding(windowWidthBucket(maxWidth))
            val isTwoPane = maxWidth >= 720.dp

            if (isTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        DayDetailSummaryCard(day = day)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            ModernSectionHeader(
                                title = "Meals",
                                countBadge = day.sortedMeals.size.toString()
                            )
                        }
                        if (day.sortedMeals.isEmpty()) {
                            item { EmptyDayMealsHint() }
                        } else {
                            items(day.sortedMeals, key = { it.meal.id }) { mealWithItems ->
                                MealCard(
                                    mealWithItems = mealWithItems,
                                    photoStorage = repository.photoStorage,
                                    onEditMeal = { onEditMeal(mealWithItems.meal.id) },
                                    onSaveFavorite = { onSaveFavorite(mealWithItems.meal.id, mealWithItems.meal.title) },
                                    onLogAgain = { onLogAgain(mealWithItems.meal.id, mealWithItems.meal.title) },
                                    onDeleteMeal = { onDeleteMeal(mealWithItems.meal.id) },
                                    onUpdateItem = { item -> scope.launch { repository.updateMealItem(item) } },
                                    onScaleItem = { item, factor -> scope.launch { repository.scaleMealItem(item, factor) } },
                                    onDeleteItem = { itemId -> scope.launch { repository.deleteMealItem(itemId) } }
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = 8.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            DayDetailSummaryCard(day = day)
                        }

                        item {
                            ModernSectionHeader(
                                title = "Meals",
                                countBadge = day.sortedMeals.size.toString(),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        if (day.sortedMeals.isEmpty()) {
                            item { EmptyDayMealsHint() }
                        } else {
                            items(day.sortedMeals, key = { it.meal.id }) { mealWithItems ->
                                MealCard(
                                    mealWithItems = mealWithItems,
                                    photoStorage = repository.photoStorage,
                                    onEditMeal = { onEditMeal(mealWithItems.meal.id) },
                                    onSaveFavorite = { onSaveFavorite(mealWithItems.meal.id, mealWithItems.meal.title) },
                                    onLogAgain = { onLogAgain(mealWithItems.meal.id, mealWithItems.meal.title) },
                                    onDeleteMeal = { onDeleteMeal(mealWithItems.meal.id) },
                                    onUpdateItem = { item -> scope.launch { repository.updateMealItem(item) } },
                                    onScaleItem = { item, factor -> scope.launch { repository.scaleMealItem(item, factor) } },
                                    onDeleteItem = { itemId -> scope.launch { repository.deleteMealItem(itemId) } }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val currentDay = dayWithMeals
    if (showEditTargets && currentDay != null) {
        EditTargetsDialog(
            title = "Edit Day Targets",
            initialCalories = currentDay.session.calorieTarget,
            initialProtein = currentDay.session.proteinTarget,
            initialMode = GoalMode.fromStored(currentDay.session.goalMode),
            onDismiss = { showEditTargets = false },
            onSave = { cal, pro, mode ->
                showEditTargets = false
                scope.launch {
                    repository.updateSessionTargets(daySessionId, cal, pro, mode)
                    snackbarHostState.showSnackbar("Day targets updated.")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Delete this log day?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = { Text("All meals and photos saved inside this day will be permanently deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            repository.deleteSession(daySessionId)
                            onBack()
                        }
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DayDetailSummaryCard(day: DaySessionWithMeals) {
    val summary = day.toSummary()
    ModernCard(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${formatCalories(summary.totals.calories)} / ${summary.calorieTarget} kcal",
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        color = AmberAccent
                    )
                    Text(
                        text = "${formatMacro(summary.totals.proteinGrams)} / ${summary.proteinTarget}g protein",
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = if (summary.proteinHit) StatusGreen else TealPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = summary.goalMode.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            SecondaryMacrosRow(
                carbsGrams = summary.totals.carbsGrams,
                fatGrams = summary.totals.fatGrams
            )
        }
    }
}

@Composable
private fun EmptyDayMealsHint() {
    ModernCard(
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "No meals logged in this day. Tap + to add a forgotten meal.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        )
    }
}
