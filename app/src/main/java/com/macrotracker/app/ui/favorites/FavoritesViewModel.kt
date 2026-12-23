package com.macrotracker.app.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.macrotracker.app.data.local.FavoriteMealEntity
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.MealTag
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FavoritesUiState(
    val query: String = "",
    val favorites: List<FavoriteMealEntity> = emptyList()
) {
    val filtered: List<FavoriteMealEntity>
        get() = if (query.isBlank()) {
            favorites
        } else {
            val q = query.trim()
            favorites.filter { fav ->
                fav.title.contains(q, ignoreCase = true) ||
                    fav.decodeItems().any { it.name.contains(q, ignoreCase = true) }
            }
        }
}

class FavoritesViewModel(private val repository: MacroRepository) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    val uiState: StateFlow<FavoritesUiState> = combine(
        _query,
        repository.favoritesFlow
    ) { query, favorites ->
        FavoritesUiState(query = query, favorites = favorites)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FavoritesUiState()
    )

    fun updateQuery(value: String) {
        _query.value = value
    }

    fun logToday(favorite: FavoriteMealEntity) {
        viewModelScope.launch {
            repository.logFavoriteToActiveDay(favorite.id)
            _messages.emit("Logged \"${favorite.title}\" to today (offline).")
        }
    }

    fun upsertFavorite(
        id: Long?,
        title: String,
        mealTag: MealTag?,
        items: List<EditableMealItem>
    ) {
        viewModelScope.launch {
            repository.upsertFavorite(id, title, mealTag, items)
            _messages.emit(if (id == null) "Saved new favorite." else "Favorite updated.")
        }
    }

    fun deleteFavorite(favorite: FavoriteMealEntity) {
        viewModelScope.launch {
            repository.deleteFavorite(favorite.id)
            _messages.emit("Removed \"${favorite.title}\" from Favorites.")
        }
    }

    class Factory(private val repository: MacroRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FavoritesViewModel(repository) as T
        }
    }
}
