package com.macrotracker.app.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.formatCalories
import com.macrotracker.app.domain.formatMacro
import com.macrotracker.app.domain.formatSessionRange
import com.macrotracker.app.ui.components.EditTargetsDialog
import com.macrotracker.app.ui.components.MealCard
import com.macrotracker.app.ui.components.SecondaryMacrosRow
import com.macrotracker.app.ui.theme.AmberAccent
import com.macrotracker.app.ui.theme.StatusGreen
import com.macrotracker.app.ui.theme.TealPrimary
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

    var showEditTargets by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (dayWithMeals?.session?.endedAt == null) "Current Day" else "Past Day",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        dayWithMeals?.let {
                            Text(
                                text = formatSessionRange(it.session.startedAt, it.session.endedAt),
                                style = MaterialTheme.typography.bodySmall,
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
            FloatingActionButton(onClick = onAddMeal) {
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
                Text("Loading day...")
            }
            return@Scaffold
        }

        val summary = day.toSummary()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${formatCalories(summary.totals.calories)} / ${summary.calorieTarget} kcal",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberAccent
                                )
                                Text(
                                    text = "${formatMacro(summary.totals.proteinGrams)} / ${summary.proteinTarget}g protein",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (summary.proteinHit) StatusGreen else TealPrimary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = summary.goalMode.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        SecondaryMacrosRow(
                            carbsGrams = summary.totals.carbsGrams,
                            fatGrams = summary.totals.fatGrams
                        )
                    }
                }
            }

            if (day.sortedMeals.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No meals logged in this day. Tap + to add a forgotten meal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(day.sortedMeals, key = { it.meal.id }) { mealWithItems ->
                    MealCard(
                        mealWithItems = mealWithItems,
                        photoStorage = repository.photoStorage,
                        onEditMeal = { onEditMeal(mealWithItems.meal.id) },
                        onSaveFavorite = {
                            scope.launch {
                                repository.saveMealAsFavorite(mealWithItems.meal.id)
                                snackbarHostState.showSnackbar("Saved \"${mealWithItems.meal.title}\" to Favorites.")
                            }
                        },
                        onLogAgain = {
                            scope.launch {
                                repository.logMealAgainToActiveDay(mealWithItems.meal.id)
                                snackbarHostState.showSnackbar("Logged \"${mealWithItems.meal.title}\" to today.")
                            }
                        },
                        onDeleteMeal = {
                            scope.launch {
                                repository.deleteMeal(mealWithItems.meal.id)
                                snackbarHostState.showSnackbar("Meal deleted.")
                            }
                        },
                        onUpdateItem = { item ->
                            scope.launch { repository.updateMealItem(item) }
                        },
                        onScaleItem = { item, factor ->
                            scope.launch { repository.scaleMealItem(item, factor) }
                        },
                        onDeleteItem = { itemId ->
                            scope.launch { repository.deleteMealItem(itemId) }
                        }
                    )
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
            title = { Text("Delete this log day?") },
            text = { Text("All meals and photos saved inside this day will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            repository.deleteSession(daySessionId)
                            onBack()
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
