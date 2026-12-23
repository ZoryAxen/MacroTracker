package com.macrotracker.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.DaySummary
import com.macrotracker.app.domain.TrendCalculator
import com.macrotracker.app.domain.TrendStats
import com.macrotracker.app.domain.epochToLocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

enum class HistoryViewMode {
    LIST,
    CALENDAR
}

data class HistoryUiState(
    val allSummaries: List<DaySummary> = emptyList(),
    val trendWindowDays: Int = 7,
    val trends: TrendStats = TrendCalculator.computeTrends(emptyList(), 7),
    val viewMode: HistoryViewMode = HistoryViewMode.LIST,
    val displayedMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now()
) {
    val sessionsByDate: Map<LocalDate, List<DaySummary>>
        get() = allSummaries.groupBy { epochToLocalDate(it.startedAt) }

    val selectedDateSessions: List<DaySummary>
        get() = sessionsByDate[selectedDate].orEmpty().sortedByDescending { it.startedAt }
}

class HistoryViewModel(private val repository: MacroRepository) : ViewModel() {

    private val _trendWindow = MutableStateFlow(7)
    private val _viewMode = MutableStateFlow(HistoryViewMode.LIST)
    private val _displayedMonth = MutableStateFlow(YearMonth.now())
    private val _selectedDate = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.allSessionsFlow,
        _trendWindow,
        _viewMode,
        _displayedMonth,
        _selectedDate
    ) { sessions, window, mode, month, date ->
        val summaries = sessions.map { it.toSummary() }
        HistoryUiState(
            allSummaries = summaries,
            trendWindowDays = window,
            trends = TrendCalculator.computeTrends(summaries, window),
            viewMode = mode,
            displayedMonth = month,
            selectedDate = date
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState()
    )

    fun setTrendWindow(days: Int) {
        _trendWindow.value = days
    }

    fun setViewMode(mode: HistoryViewMode) {
        _viewMode.value = mode
    }

    fun previousMonth() {
        _displayedMonth.value = _displayedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _displayedMonth.value = _displayedMonth.value.plusMonths(1)
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    class Factory(private val repository: MacroRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HistoryViewModel(repository) as T
        }
    }
}
