package com.macrotracker.app.ui.logger

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.ChatTurn
import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.MacroTotals
import com.macrotracker.app.domain.MealTag
import com.macrotracker.app.domain.UserSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class MealLoggerUiState(
    val isEditingExisting: Boolean = false,
    val existingMealId: Long? = null,
    val targetDaySessionId: Long? = null,
    val title: String = "",
    val mealTag: MealTag? = null,
    val photoPaths: List<String> = emptyList(),
    val chatHistory: List<ChatTurn> = emptyList(),
    val items: List<EditableMealItem> = emptyList(),
    val promptInput: String = "",
    val userPromptSummary: String = "",
    val aiSummary: String = "",
    val isAnalyzing: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val showMissingKeyBanner: Boolean = false,
    val alsoSaveAsFavorite: Boolean = false,
    val isManualMode: Boolean = false,
    val hasSentPhotosToAi: Boolean = false,
    val settings: UserSettings = UserSettings()
) {
    val totals: MacroTotals
        get() = items.fold(MacroTotals()) { acc, item ->
            acc + MacroTotals(
                calories = item.calories,
                proteinGrams = item.proteinGrams,
                carbsGrams = item.carbsGrams,
                fatGrams = item.fatGrams
            )
        }
}

class MealLoggerViewModel(
    private val repository: MacroRepository,
    private val daySessionId: Long?,
    private val mealId: Long?,
    private val startManual: Boolean
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MealLoggerUiState(
            targetDaySessionId = daySessionId,
            existingMealId = mealId,
            isEditingExisting = mealId != null,
            isManualMode = startManual
        )
    )
    val uiState: StateFlow<MealLoggerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<LoggerEvent>()
    val events: SharedFlow<LoggerEvent> = _events

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        showMissingKeyBanner = !settings.hasApiKey && !it.isManualMode
                    )
                }
            }
        }

        if (mealId != null) {
            viewModelScope.launch {
                val existing = repository.getMealWithItems(mealId) ?: return@launch
                _uiState.update { state ->
                    state.copy(
                        isEditingExisting = true,
                        existingMealId = existing.meal.id,
                        targetDaySessionId = existing.meal.daySessionId,
                        title = existing.meal.title,
                        mealTag = MealTag.fromStored(existing.meal.mealTag),
                        photoPaths = existing.meal.decodePhotoPaths(),
                        chatHistory = existing.meal.decodeChatHistory(),
                        userPromptSummary = existing.meal.userPrompt,
                        aiSummary = existing.meal.aiSummary,
                        hasSentPhotosToAi = existing.meal.decodePhotoPaths().isNotEmpty(),
                        items = existing.sortedItems.map { item ->
                            EditableMealItem(
                                localId = UUID.randomUUID().toString(),
                                name = item.name,
                                quantityLabel = item.quantityLabel,
                                calories = item.calories,
                                proteinGrams = item.proteinGrams,
                                carbsGrams = item.carbsGrams,
                                fatGrams = item.fatGrams
                            )
                        }
                    )
                }
            }
        }
    }

    fun updatePrompt(value: String) {
        _uiState.update { it.copy(promptInput = value, errorMessage = null) }
    }

    fun updateTitle(value: String) {
        _uiState.update { it.copy(title = value) }
    }

    fun toggleTag(tag: MealTag) {
        _uiState.update { it.copy(mealTag = if (it.mealTag == tag) null else tag) }
    }

    fun toggleSaveAsFavorite(value: Boolean) {
        _uiState.update { it.copy(alsoSaveAsFavorite = value) }
    }

    fun toggleManualMode(manual: Boolean) {
        _uiState.update {
            it.copy(
                isManualMode = manual,
                showMissingKeyBanner = !it.settings.hasApiKey && !manual
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun createTempCameraUri(): Uri = repository.photoStorage.createTempCameraUri()

    fun addPhotoUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val savedNames = mutableListOf<String>()
            uris.forEach { uri ->
                runCatching { repository.photoStorage.saveImageFromUri(uri) }
                    .onSuccess { savedNames.add(it) }
                    .onFailure { err ->
                        _uiState.update { it.copy(errorMessage = "Could not load photo: ${err.message}") }
                    }
            }
            if (savedNames.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        photoPaths = it.photoPaths + savedNames,
                        hasSentPhotosToAi = false,
                        errorMessage = null
                    )
                }
            }
        }
    }

    fun removePhoto(fileName: String) {
        _uiState.update { state ->
            state.copy(photoPaths = state.photoPaths.filterNot { it == fileName })
        }
        viewModelScope.launch {
            repository.photoStorage.deletePhotoFiles(listOf(fileName))
        }
    }

    fun analyzeWithGemini() {
        val snapshot = _uiState.value
        if (snapshot.isAnalyzing) return
        if (!snapshot.settings.hasApiKey) {
            _uiState.update {
                it.copy(
                    showMissingKeyBanner = true,
                    errorMessage = "Add your free Google AI Studio API key in Settings to use AI analysis, or add items manually below."
                )
            }
            return
        }
        if (snapshot.promptInput.isBlank() && snapshot.photoPaths.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Take/pick a photo or describe your meal first.")
            }
            return
        }

        val userMsg = snapshot.promptInput.trim()
        val displayUserTurn = if (userMsg.isNotBlank()) {
            userMsg
        } else {
            "Analyzed ${snapshot.photoPaths.size} photo(s)"
        }
        val includePhotos = snapshot.photoPaths.isNotEmpty() && !snapshot.hasSentPhotosToAi

        _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }

        viewModelScope.launch {
            val result = repository.analyzeMealWithGemini(
                userMessage = userMsg,
                photoFileNames = snapshot.photoPaths,
                priorChatHistory = snapshot.chatHistory,
                currentItems = snapshot.items,
                includePhotos = includePhotos
            )

            result.onSuccess { analysis ->
                _uiState.update { current ->
                    val updatedHistory = current.chatHistory +
                        ChatTurn(role = "user", text = displayUserTurn) +
                        ChatTurn(role = "model", text = analysis.assistantReply)

                    current.copy(
                        isAnalyzing = false,
                        title = if (current.title.isBlank() || current.items.isEmpty()) analysis.mealTitle else current.title,
                        mealTag = current.mealTag ?: analysis.suggestedTag,
                        items = analysis.items,
                        chatHistory = updatedHistory,
                        userPromptSummary = if (current.userPromptSummary.isBlank()) displayUserTurn else current.userPromptSummary,
                        aiSummary = analysis.assistantReply,
                        promptInput = "",
                        hasSentPhotosToAi = current.hasSentPhotosToAi || includePhotos,
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = error.message ?: "Failed to analyze meal with Gemini."
                    )
                }
            }
        }
    }

    fun addManualItem(
        name: String,
        quantityLabel: String,
        calories: Double,
        protein: Double,
        carbs: Double,
        fat: Double
    ) {
        val newItem = EditableMealItem(
            localId = UUID.randomUUID().toString(),
            name = name,
            quantityLabel = quantityLabel,
            calories = calories,
            proteinGrams = protein,
            carbsGrams = carbs,
            fatGrams = fat
        )
        _uiState.update { it.copy(items = it.items + newItem) }
    }

    fun updateItem(updated: EditableMealItem) {
        _uiState.update { state ->
            state.copy(items = state.items.map { if (it.localId == updated.localId) updated else it })
        }
    }

    fun scaleItem(localId: String, factor: Double) {
        _uiState.update { state ->
            state.copy(
                items = state.items.map { if (it.localId == localId) it.scale(factor) else it }
            )
        }
    }

    fun deleteItem(localId: String) {
        _uiState.update { state ->
            state.copy(items = state.items.filterNot { it.localId == localId })
        }
    }

    fun saveMeal() {
        val snapshot = _uiState.value
        if (snapshot.isSaving) return
        if (snapshot.items.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Add at least one food item before saving.") }
            return
        }

        val resolvedTitle = snapshot.title.trim().ifBlank {
            snapshot.items.firstOrNull()?.name ?: "Meal"
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            runCatching {
                if (snapshot.isEditingExisting && snapshot.existingMealId != null) {
                    repository.updateExistingMeal(
                        mealId = snapshot.existingMealId,
                        title = resolvedTitle,
                        mealTag = snapshot.mealTag,
                        userPrompt = snapshot.userPromptSummary,
                        aiSummary = snapshot.aiSummary,
                        photoPaths = snapshot.photoPaths,
                        chatHistory = snapshot.chatHistory,
                        items = snapshot.items,
                        alsoSaveAsFavorite = snapshot.alsoSaveAsFavorite
                    )
                } else {
                    repository.saveNewMeal(
                        daySessionId = snapshot.targetDaySessionId,
                        title = resolvedTitle,
                        mealTag = snapshot.mealTag,
                        userPrompt = snapshot.userPromptSummary,
                        aiSummary = snapshot.aiSummary,
                        photoPaths = snapshot.photoPaths,
                        chatHistory = snapshot.chatHistory,
                        items = snapshot.items,
                        alsoSaveAsFavorite = snapshot.alsoSaveAsFavorite
                    )
                }
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false) }
                _events.emit(LoggerEvent.Saved)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = "Failed to save meal: ${err.message}")
                }
            }
        }
    }

    sealed interface LoggerEvent {
        data object Saved : LoggerEvent
    }

    class Factory(
        private val repository: MacroRepository,
        private val daySessionId: Long?,
        private val mealId: Long?,
        private val startManual: Boolean
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MealLoggerViewModel(repository, daySessionId, mealId, startManual) as T
        }
    }
}
