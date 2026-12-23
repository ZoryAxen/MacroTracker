package com.macrotracker.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.macrotracker.app.data.local.DaySessionWithMeals
import com.macrotracker.app.data.local.FavoriteMealEntity
import com.macrotracker.app.data.local.MealItemEntity
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.UserSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodayUiState(
    val activeDay: DaySessionWithMeals? = null,
    val favorites: List<FavoriteMealEntity> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val canReopenPreviousDay: Boolean = false
)

class TodayViewModel(private val repository: MacroRepository) : ViewModel() {

    private val _canReopenPrevious = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    val uiState: StateFlow<TodayUiState> = combine(
        repository.activeDayFlow,
        repository.favoritesFlow,
        repository.settingsFlow,
        _canReopenPrevious
    ) { activeDay, favorites, settings, canReopen ->
        TodayUiState(
            activeDay = activeDay,
            favorites = favorites,
            settings = settings,
            canReopenPreviousDay = canReopen
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureActiveDaySession()
            refreshCanReopen()
        }
        viewModelScope.launch {
            repository.activeDayFlow.collect {
                refreshCanReopen()
            }
        }
    }

    private suspend fun refreshCanReopen() {
        _canReopenPrevious.value = repository.canReopenPreviousDay()
    }

    fun startNewDay() {
        viewModelScope.launch {
            repository.startNewDay()
            refreshCanReopen()
            _messages.emit("Previous day closed. Started a fresh log day!")
        }
    }

    fun reopenPreviousDay() {
        viewModelScope.launch {
            val reopened = repository.reopenPreviousDayIfEmpty()
            refreshCanReopen()
            if (reopened) {
                _messages.emit("Reopened your previous day.")
            } else {
                _messages.emit("Could not reopen previous day (current day already has meals).")
            }
        }
    }

    fun updateActiveDayTargets(calories: Int, protein: Int, mode: GoalMode) {
        viewModelScope.launch {
            repository.updateActiveDayTargets(calories, protein, mode)
            _messages.emit("Updated targets for this day.")
        }
    }

    fun quickLogFavorite(favorite: FavoriteMealEntity) {
        viewModelScope.launch {
            repository.logFavoriteToActiveDay(favorite.id)
            _messages.emit("Logged \"${favorite.title}\" to today.")
        }
    }

    fun saveMealAsFavorite(mealId: Long, title: String) {
        viewModelScope.launch {
            repository.saveMealAsFavorite(mealId)
            _messages.emit("Saved \"$title\" to Favorites.")
        }
    }

    fun logMealAgain(mealId: Long, title: String) {
        viewModelScope.launch {
            repository.logMealAgainToActiveDay(mealId)
            _messages.emit("Logged \"$title\" again.")
        }
    }

    fun deleteMeal(mealId: Long) {
        viewModelScope.launch {
            repository.deleteMeal(mealId)
            _messages.emit("Meal deleted.")
        }
    }

    fun updateMealItem(item: MealItemEntity) {
        viewModelScope.launch {
            repository.updateMealItem(item)
        }
    }

    fun scaleMealItem(item: MealItemEntity, factor: Double) {
        viewModelScope.launch {
            repository.scaleMealItem(item, factor)
        }
    }

    fun deleteMealItem(itemId: Long) {
        viewModelScope.launch {
            repository.deleteMealItem(itemId)
        }
    }

    class Factory(private val repository: MacroRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TodayViewModel(repository) as T
        }
    }
}
