package com.macrotracker.app.ui.history

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.DaySummary
import com.macrotracker.app.domain.TrendStats
import com.macrotracker.app.domain.formatCalories
import com.macrotracker.app.domain.formatDateShort
import com.macrotracker.app.domain.formatMacro
import com.macrotracker.app.domain.formatSessionRange
import com.macrotracker.app.ui.components.ModernCard
import com.macrotracker.app.ui.components.SecondaryMacrosRow
import com.macrotracker.app.ui.components.adaptiveHorizontalPadding
import com.macrotracker.app.ui.components.windowWidthBucket
import com.macrotracker.app.ui.theme.AmberAccent
import com.macrotracker.app.ui.theme.StatusAmber
import com.macrotracker.app.ui.theme.StatusGreen
import com.macrotracker.app.ui.theme.StatusRed
import com.macrotracker.app.ui.theme.TealPrimary
import com.macrotracker.app.ui.theme.tabular
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    repository: MacroRepository,
    onOpenDayDetail: (Long) -> Unit
) {
    val vm: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory(repository))
    val state by vm.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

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
                    Text(
                        text = "History & Trends",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        }
    ) { padding ->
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
                            .weight(0.46f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 8.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TrendsCard(
                            trends = state.trends,
                            windowDays = state.trendWindowDays,
                            onSelectWindow = { vm.setTrendWindow(it) }
                        )
                        if (state.viewMode == HistoryViewMode.CALENDAR) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                MonthCalendarCard(
                                    displayedMonth = state.displayedMonth,
                                    selectedDate = state.selectedDate,
                                    sessionsByDate = state.sessionsByDate,
                                    onPreviousMonth = { vm.previousMonth() },
                                    onNextMonth = { vm.nextMonth() },
                                    onSelectDate = { vm.selectDate(it) },
                                    modifier = Modifier.widthIn(max = 420.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            HistoryViewToggle(
                                viewMode = state.viewMode,
                                onSelectMode = { vm.setViewMode(it) }
                            )
                        }

                        if (state.viewMode == HistoryViewMode.LIST) {
                            if (state.allSummaries.isEmpty()) {
                                item { EmptyHistoryHint("No logged days yet.") }
                            } else {
                                items(state.allSummaries, key = { it.id }) { summary ->
                                    DaySummaryCard(
                                        summary = summary,
                                        onClick = { onOpenDayDetail(summary.id) }
                                    )
                                }
                            }
                        } else {
                            item {
                                val label = state.selectedDate.format(
                                    DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
                                )
                                Text(
                                    text = "Days starting on $label",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            val dateSessions = state.selectedDateSessions
                            if (dateSessions.isEmpty()) {
                                item { EmptyHistoryHint("No log day started on this date.") }
                            } else {
                                items(dateSessions, key = { it.id }) { summary ->
                                    DaySummaryCard(
                                        summary = summary,
                                        onClick = { onOpenDayDetail(summary.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = horizontalPadding,
                        end = horizontalPadding,
                        top = 8.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        TrendsCard(
                            trends = state.trends,
                            windowDays = state.trendWindowDays,
                            onSelectWindow = { vm.setTrendWindow(it) }
                        )
                    }

                    item {
                        HistoryViewToggle(
                            viewMode = state.viewMode,
                            onSelectMode = { vm.setViewMode(it) }
                        )
                    }

                    if (state.viewMode == HistoryViewMode.LIST) {
                        if (state.allSummaries.isEmpty()) {
                            item { EmptyHistoryHint("No logged days yet.") }
                        } else {
                            items(state.allSummaries, key = { it.id }) { summary ->
                                DaySummaryCard(
                                    summary = summary,
                                    onClick = { onOpenDayDetail(summary.id) }
                                )
                            }
                        }
                    } else {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                MonthCalendarCard(
                                    displayedMonth = state.displayedMonth,
                                    selectedDate = state.selectedDate,
                                    sessionsByDate = state.sessionsByDate,
                                    onPreviousMonth = { vm.previousMonth() },
                                    onNextMonth = { vm.nextMonth() },
                                    onSelectDate = { vm.selectDate(it) },
                                    modifier = Modifier.widthIn(max = 420.dp)
                                )
                            }
                        }

                        item {
                            val label = state.selectedDate.format(
                                DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
                            )
                            Text(
                                text = "Days starting on $label",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val dateSessions = state.selectedDateSessions
                        if (dateSessions.isEmpty()) {
                            item { EmptyHistoryHint("No log day started on this date.") }
                        } else {
                            items(dateSessions, key = { it.id }) { summary ->
                                DaySummaryCard(
                                    summary = summary,
                                    onClick = { onOpenDayDetail(summary.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryViewToggle(
    viewMode: HistoryViewMode,
    onSelectMode: (HistoryViewMode) -> Unit
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = viewMode == HistoryViewMode.LIST,
            onClick = { onSelectMode(HistoryViewMode.LIST) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
        ) {
            Text("List", style = MaterialTheme.typography.labelLarge)
        }
        SegmentedButton(
            selected = viewMode == HistoryViewMode.CALENDAR,
            onClick = { onSelectMode(HistoryViewMode.CALENDAR) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
        ) {
            Text("Calendar", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrendsCard(
    trends: TrendStats,
    windowDays: Int,
    onSelectWindow: (Int) -> Unit
) {
    ModernCard(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Rolling Averages",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Last ${trends.daysCount} logged day${if (trends.daysCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SingleChoiceSegmentedButtonRow {
                    SegmentedButton(
                        selected = windowDays == 7,
                        onClick = { onSelectWindow(7) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("7d", style = MaterialTheme.typography.labelMedium.tabular())
                    }
                    SegmentedButton(
                        selected = windowDays == 30,
                        onClick = { onSelectWindow(30) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("30d", style = MaterialTheme.typography.labelMedium.tabular())
                    }
                }
            }

            if (trends.daysCount == 0) {
                Text(
                    text = "Log at least one meal to unlock averages, goal hit-rates, and charts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Avg Calories",
                        value = formatCalories(trends.avgCalories),
                        sub = "${(trends.calorieHitRate * 100).roundToInt()}% on target",
                        accentColor = AmberAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Avg Protein",
                        value = "${formatMacro(trends.avgProtein)}g",
                        sub = "${(trends.proteinHitRate * 100).roundToInt()}% hit goal",
                        accentColor = TealPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SecondaryMacrosRow(
                        carbsGrams = trends.avgCarbs,
                        fatGrams = trends.avgFat
                    )
                    if (trends.currentProteinStreak > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = StatusGreen.copy(alpha = 0.12f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = StatusGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${trends.currentProteinStreak}-day streak",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = StatusGreen
                                )
                            }
                        }
                    }
                }

                if (trends.chartPoints.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    MacroBarChart(
                        points = trends.chartPoints,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    sub: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.tabular(),
                color = accentColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MacroBarChart(
    points: List<DaySummary>,
    modifier: Modifier = Modifier
) {
    val maxCalories = points.maxOf { maxOf(it.totals.calories, it.calorieTarget.toDouble()) }
        .coerceAtLeast(100.0)
    val maxProtein = points.maxOf { maxOf(it.totals.proteinGrams, it.proteinTarget.toDouble()) }
        .coerceAtLeast(20.0)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Days (Calories & Protein)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LegendDot(color = AmberAccent, label = "Kcal")
                LegendDot(color = TealPrimary, label = "Protein")
            }
        }

        val visiblePoints = points.takeLast(14)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            // Subtle horizontal reference grid lines
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (visiblePoints.size <= 7) 18.dp else 0.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                visiblePoints.forEach { day ->
                    val targetCalRatio = (day.totals.calories / maxCalories).toFloat().coerceIn(0.04f, 1f)
                    val targetProRatio = (day.totals.proteinGrams / maxProtein).toFloat().coerceIn(0.04f, 1f)
                    val calRatio by animateFloatAsState(
                        targetValue = targetCalRatio,
                        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                        label = "calBar"
                    )
                    val proRatio by animateFloatAsState(
                        targetValue = targetProRatio,
                        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                        label = "proBar"
                    )
                    val calColor = if (day.calorieHit) AmberAccent else StatusRed
                    val proColor = if (day.proteinHit) StatusGreen else TealPrimary

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(7.dp)
                                    .fillMaxHeight(calRatio)
                                    .clip(RoundedCornerShape(topStart = 999.dp, topEnd = 999.dp))
                                    .background(calColor)
                            )
                            Box(
                                modifier = Modifier
                                    .width(7.dp)
                                    .fillMaxHeight(proRatio)
                                    .clip(RoundedCornerShape(topStart = 999.dp, topEnd = 999.dp))
                                    .background(proColor)
                            )
                        }
                        if (visiblePoints.size <= 7) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatDateShort(day.startedAt).substringAfter(" "),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MonthCalendarCard(
    displayedMonth: YearMonth,
    selectedDate: LocalDate,
    sessionsByDate: Map<LocalDate, List<DaySummary>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    val firstOfMonth = displayedMonth.atDay(1)
    val daysInMonth = displayedMonth.lengthOfMonth()
    // Offset starting on Sunday = 0
    val leadingBlanks = firstOfMonth.dayOfWeek.value % 7
    val dayHeaders = listOf("S", "M", "T", "W", "T", "F", "S")

    ModernCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                }
                Text(
                    text = displayedMonth.format(monthFormatter),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            val totalCells = leadingBlanks + daysInMonth
            val rows = (totalCells + 6) / 7
            for (row in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - leadingBlanks + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = displayedMonth.atDay(dayNum)
                            val sessions = sessionsByDate[date].orEmpty()
                            val isSelected = date == selectedDate
                            val dotColor = when {
                                sessions.isEmpty() -> Color.Transparent
                                sessions.all { it.proteinHit && it.calorieHit } -> StatusGreen
                                sessions.any { it.proteinHit || it.calorieHit } -> StatusAmber
                                else -> StatusRed
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .then(
                                        if (date == LocalDate.now() && !isSelected) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onSelectDate(date) }
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        fontWeight = if (isSelected || sessions.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (sessions.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DaySummaryCard(
    summary: DaySummary,
    onClick: () -> Unit
) {
    ModernCard(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = formatSessionRange(summary.startedAt, summary.endedAt),
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (summary.isActive) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${summary.mealCount} meal${if (summary.mealCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${formatCalories(summary.totals.calories)} / ${summary.calorieTarget} kcal",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = if (summary.calorieHit) AmberAccent else StatusRed
                )
                Text(
                    text = "${formatMacro(summary.totals.proteinGrams)} / ${summary.proteinTarget}g P",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = if (summary.proteinHit) StatusGreen else TealPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SecondaryMacrosRow(
                    carbsGrams = summary.totals.carbsGrams,
                    fatGrams = summary.totals.fatGrams
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = summary.goalMode.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryHint(text: String) {
    ModernCard(
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            textAlign = TextAlign.Center
        )
    }
}
