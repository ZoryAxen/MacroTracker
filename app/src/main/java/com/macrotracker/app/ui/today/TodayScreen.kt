package com.macrotracker.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.macrotracker.app.data.local.FavoriteMealEntity
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.CalorieStatus
import com.macrotracker.app.domain.GoalEvaluation
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.formatCalories
import com.macrotracker.app.domain.formatMacro
import com.macrotracker.app.domain.formatSessionRange
import com.macrotracker.app.ui.components.EditTargetsDialog
import com.macrotracker.app.ui.components.MacroProgressRing
import com.macrotracker.app.ui.components.MealCard
import com.macrotracker.app.ui.components.ModernCard
import com.macrotracker.app.ui.components.ModernSectionHeader
import com.macrotracker.app.ui.components.SecondaryMacrosRow
import com.macrotracker.app.ui.components.adaptiveHorizontalPadding
import com.macrotracker.app.ui.components.windowWidthBucket
import com.macrotracker.app.ui.theme.AmberAccent
import com.macrotracker.app.ui.theme.StatusGreen
import com.macrotracker.app.ui.theme.StatusRed
import com.macrotracker.app.ui.theme.TealPrimary
import com.macrotracker.app.ui.theme.tabular
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    repository: MacroRepository,
    onOpenAiLogger: (Long?) -> Unit,
    onOpenManualLogger: (Long?) -> Unit,
    onEditMeal: (Long?, Long) -> Unit,
    onGoToSettings: () -> Unit
) {
    val vm: TodayViewModel = viewModel(factory = TodayViewModel.Factory(repository))
    val state by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val listState = rememberLazyListState()
    val isFabExpanded by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 80 }
    }

    var showEndDayConfirm by remember { mutableStateOf(false) }
    var showEditTargets by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val activeDay = state.activeDay
    val goalMode = GoalMode.fromStored(activeDay?.session?.goalMode)
    val calorieTarget = activeDay?.session?.calorieTarget ?: state.settings.defaultCalorieTarget
    val proteinTarget = activeDay?.session?.proteinTarget ?: state.settings.defaultProteinTarget
    val consumedCal = activeDay?.totalCalories ?: 0.0
    val consumedPro = activeDay?.totalProtein ?: 0.0
    val consumedCarbs = activeDay?.totalCarbs ?: 0.0
    val consumedFat = activeDay?.totalFat ?: 0.0

    val calStatus = GoalEvaluation.evaluateCalories(consumedCal, calorieTarget, goalMode)
    val calRingColor = when (calStatus) {
        CalorieStatus.ON_TRACK -> if (goalMode == GoalMode.CUT) AmberAccent else StatusGreen
        CalorieStatus.OVER -> StatusRed
        CalorieStatus.UNDER -> AmberAccent
    }
    val proHit = GoalEvaluation.isProteinHit(consumedPro, proteinTarget)
    val proRingColor = if (proHit) StatusGreen else TealPrimary

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                            text = "Current Day",
                            style = MaterialTheme.typography.titleLarge
                        )
                        activeDay?.let {
                            Text(
                                text = formatSessionRange(
                                    startedAt = it.session.startedAt,
                                    endedAt = null,
                                    nowMillis = nowMillis
                                ),
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { showEndDayConfirm = true },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Day", style = MaterialTheme.typography.labelLarge)
                    }
                    Box {
                        IconButton(onClick = { showTopMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Day options")
                        }
                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Today's Targets") },
                                leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                onClick = {
                                    showTopMenu = false
                                    showEditTargets = true
                                }
                            )
                            if (state.canReopenPreviousDay) {
                                DropdownMenuItem(
                                    text = { Text("Reopen Previous Day") },
                                    leadingIcon = { Icon(Icons.Outlined.Replay, contentDescription = null) },
                                    onClick = {
                                        showTopMenu = false
                                        vm.reopenPreviousDay()
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                expanded = isFabExpanded,
                onClick = { onOpenAiLogger(activeDay?.session?.id) },
                icon = { Icon(Icons.Rounded.Add, contentDescription = "Log Meal") },
                text = { Text("Log Meal", style = MaterialTheme.typography.labelLarge) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { padding ->
        val meals = activeDay?.sortedMeals.orEmpty()

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val horizontalPadding = adaptiveHorizontalPadding(windowWidthBucket(maxWidth))
            val isTwoPane = maxWidth >= 660.dp
            val ringSize = if (!isTwoPane && maxWidth < 360.dp) 112.dp else 134.dp

            if (isTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (!state.settings.hasApiKey) {
                            MissingApiKeyBanner(onGoToSettings = onGoToSettings)
                        }
                        HeroDashboardCard(
                            goalMode = goalMode,
                            consumedCal = consumedCal,
                            calorieTarget = calorieTarget,
                            consumedPro = consumedPro,
                            proteinTarget = proteinTarget,
                            consumedCarbs = consumedCarbs,
                            consumedFat = consumedFat,
                            calRingColor = calRingColor,
                            proRingColor = proRingColor,
                            calStatus = calStatus,
                            proHit = proHit,
                            ringSize = ringSize
                        )
                        QuickActionButtons(
                            onOpenAiLogger = { onOpenAiLogger(activeDay?.session?.id) },
                            onOpenManualLogger = { onOpenManualLogger(activeDay?.session?.id) }
                        )
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.favorites.isNotEmpty()) {
                            item {
                                QuickLogFavoritesStrip(
                                    favorites = state.favorites,
                                    onQuickLog = { vm.quickLogFavorite(it) }
                                )
                            }
                        }

                        item {
                            ModernSectionHeader(
                                title = "Meals",
                                countBadge = meals.size.toString(),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        if (meals.isEmpty()) {
                            item { EmptyMealsCard() }
                        } else {
                            items(meals, key = { it.meal.id }) { mealWithItems ->
                                MealCard(
                                    mealWithItems = mealWithItems,
                                    photoStorage = repository.photoStorage,
                                    onEditMeal = { onEditMeal(activeDay?.session?.id, mealWithItems.meal.id) },
                                    onSaveFavorite = { vm.saveMealAsFavorite(mealWithItems.meal.id, mealWithItems.meal.title) },
                                    onLogAgain = { vm.logMealAgain(mealWithItems.meal.id, mealWithItems.meal.title) },
                                    onDeleteMeal = { vm.deleteMeal(mealWithItems.meal.id) },
                                    onUpdateItem = { vm.updateMealItem(it) },
                                    onScaleItem = { item, factor -> vm.scaleMealItem(item, factor) },
                                    onDeleteItem = { vm.deleteMealItem(it) }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = 8.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!state.settings.hasApiKey) {
                        item {
                            MissingApiKeyBanner(onGoToSettings = onGoToSettings)
                        }
                    }

                    item {
                        HeroDashboardCard(
                            goalMode = goalMode,
                            consumedCal = consumedCal,
                            calorieTarget = calorieTarget,
                            consumedPro = consumedPro,
                            proteinTarget = proteinTarget,
                            consumedCarbs = consumedCarbs,
                            consumedFat = consumedFat,
                            calRingColor = calRingColor,
                            proRingColor = proRingColor,
                            calStatus = calStatus,
                            proHit = proHit,
                            ringSize = ringSize
                        )
                    }

                    item {
                        QuickActionButtons(
                            onOpenAiLogger = { onOpenAiLogger(activeDay?.session?.id) },
                            onOpenManualLogger = { onOpenManualLogger(activeDay?.session?.id) }
                        )
                    }

                    if (state.favorites.isNotEmpty()) {
                        item {
                            QuickLogFavoritesStrip(
                                favorites = state.favorites,
                                onQuickLog = { vm.quickLogFavorite(it) }
                            )
                        }
                    }

                    item {
                        ModernSectionHeader(
                            title = "Meals",
                            countBadge = meals.size.toString(),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    if (meals.isEmpty()) {
                        item { EmptyMealsCard() }
                    } else {
                        items(meals, key = { it.meal.id }) { mealWithItems ->
                            MealCard(
                                mealWithItems = mealWithItems,
                                photoStorage = repository.photoStorage,
                                onEditMeal = { onEditMeal(activeDay?.session?.id, mealWithItems.meal.id) },
                                onSaveFavorite = { vm.saveMealAsFavorite(mealWithItems.meal.id, mealWithItems.meal.title) },
                                onLogAgain = { vm.logMealAgain(mealWithItems.meal.id, mealWithItems.meal.title) },
                                onDeleteMeal = { vm.deleteMeal(mealWithItems.meal.id) },
                                onUpdateItem = { vm.updateMealItem(it) },
                                onScaleItem = { item, factor -> vm.scaleMealItem(item, factor) },
                                onDeleteItem = { vm.deleteMealItem(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEndDayConfirm) {
        AlertDialog(
            onDismissRequest = { showEndDayConfirm = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "End Day & Start New Day?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "This closes the current day (${formatCalories(consumedCal)} kcal · ${formatMacro(consumedPro)}g protein, " +
                        "${activeDay?.meals?.size ?: 0} meal(s)) and starts a fresh log day right now. " +
                        "You can still view or edit past days anytime in History.",
                    style = MaterialTheme.typography.bodyMedium.tabular()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEndDayConfirm = false
                        vm.startNewDay()
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Start New Day")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndDayConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEditTargets) {
        EditTargetsDialog(
            title = "Edit Current Day's Targets",
            initialCalories = calorieTarget,
            initialProtein = proteinTarget,
            initialMode = goalMode,
            onDismiss = { showEditTargets = false },
            onSave = { cal, pro, mode ->
                showEditTargets = false
                vm.updateActiveDayTargets(cal, pro, mode)
            }
        )
    }
}

@Composable
private fun MissingApiKeyBanner(onGoToSettings: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)),
        onClick = onGoToSettings,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Add your free Gemini API key",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Tap to open Settings and enable photo & chat meal tracking. Manual logging always works offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
private fun HeroDashboardCard(
    goalMode: GoalMode,
    consumedCal: Double,
    calorieTarget: Int,
    consumedPro: Double,
    proteinTarget: Int,
    consumedCarbs: Double,
    consumedFat: Double,
    calRingColor: Color,
    proRingColor: Color,
    calStatus: CalorieStatus,
    proHit: Boolean,
    ringSize: Dp
) {
    ModernCard(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Mode: ${goalMode.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (proHit && calStatus == CalorieStatus.ON_TRACK) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StatusGreen.copy(alpha = 0.12f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Both goals on track",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusGreen
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MacroProgressRing(
                    title = "Calories",
                    valueText = formatCalories(consumedCal),
                    targetText = "/ $calorieTarget kcal",
                    statusText = GoalEvaluation.calorieDeltaLabel(consumedCal, calorieTarget, goalMode),
                    progress = if (calorieTarget > 0) (consumedCal / calorieTarget).toFloat() else 0f,
                    ringColor = calRingColor,
                    size = ringSize,
                    strokeWidth = 11.dp
                )
                MacroProgressRing(
                    title = "Protein",
                    valueText = "${formatMacro(consumedPro)}g",
                    targetText = "/ ${proteinTarget}g",
                    statusText = GoalEvaluation.proteinDeltaLabel(consumedPro, proteinTarget),
                    progress = if (proteinTarget > 0) (consumedPro / proteinTarget).toFloat() else 0f,
                    ringColor = proRingColor,
                    size = ringSize,
                    strokeWidth = 11.dp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(12.dp))
            SecondaryMacrosRow(
                carbsGrams = consumedCarbs,
                fatGrams = consumedFat
            )
        }
    }
}

@Composable
private fun QuickActionButtons(
    onOpenAiLogger: () -> Unit,
    onOpenManualLogger: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onOpenAiLogger,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier.weight(1.3f)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("AI Photo / Chat", style = MaterialTheme.typography.labelLarge)
        }
        FilledTonalButton(
            onClick = onOpenManualLogger,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Outlined.EditNote,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Manual", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun QuickLogFavoritesStrip(
    favorites: List<FavoriteMealEntity>,
    onQuickLog: (FavoriteMealEntity) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Quick-Log Favorites (Offline)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(favorites.take(8), key = { it.id }) { fav ->
                val totals = fav.totals
                AssistChip(
                    onClick = { onQuickLog(fav) },
                    shape = RoundedCornerShape(999.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "${fav.title} · ${formatCalories(totals.calories)} kcal · ${formatMacro(totals.proteinGrams)}g P",
                            style = MaterialTheme.typography.labelMedium.tabular()
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyMealsCard() {
    ModernCard(
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No meals logged in this day yet",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Snap a meal photo, describe what you ate, or tap a favorite to start tracking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
