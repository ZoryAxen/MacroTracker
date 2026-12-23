package com.macrotracker.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.macrotracker.app.data.remote.GeminiModelFilter
import com.macrotracker.app.data.repository.MacroRepository
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.ThemeMode
import com.macrotracker.app.domain.UserSettings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val apiKeyDraft: String = "",
    val modelDraft: String = UserSettings.DEFAULT_GEMINI_MODEL,
    val caloriesDraft: String = "2000",
    val proteinDraft: String = "150",
    val goalModeDraft: GoalMode = GoalMode.CUT,
    val availableModels: List<String> = GeminiModelFilter.DEFAULT_MODELS,
    val isFetchingModels: Boolean = false,
    val isTestingConnection: Boolean = false,
    val connectionStatusMessage: String? = null,
    val photoStorageBytes: Long = 0L,
    val initialized: Boolean = false
)

class SettingsViewModel(private val repository: MacroRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                _uiState.update { current ->
                    if (!current.initialized) {
                        current.copy(
                            settings = settings,
                            apiKeyDraft = settings.apiKey,
                            modelDraft = settings.geminiModel,
                            caloriesDraft = settings.defaultCalorieTarget.toString(),
                            proteinDraft = settings.defaultProteinTarget.toString(),
                            goalModeDraft = settings.defaultGoalMode,
                            availableModels = GeminiModelFilter.mergeWithDefaults(settings.geminiModel),
                            initialized = true
                        )
                    } else {
                        current.copy(settings = settings)
                    }
                }
            }
        }
        refreshStorageSize()
    }

    fun refreshStorageSize() {
        viewModelScope.launch {
            val bytes = repository.getPhotoStorageBytes()
            _uiState.update { it.copy(photoStorageBytes = bytes) }
        }
    }

    fun updateApiKeyDraft(value: String) {
        _uiState.update { it.copy(apiKeyDraft = value, connectionStatusMessage = null) }
    }

    fun updateModelDraft(value: String) {
        _uiState.update { it.copy(modelDraft = value, connectionStatusMessage = null) }
    }

    fun updateCaloriesDraft(value: String) {
        _uiState.update { it.copy(caloriesDraft = value) }
    }

    fun updateProteinDraft(value: String) {
        _uiState.update { it.copy(proteinDraft = value) }
    }

    fun updateGoalModeDraft(mode: GoalMode) {
        _uiState.update { it.copy(goalModeDraft = mode) }
    }

    fun saveAiSettings() {
        val snapshot = _uiState.value
        viewModelScope.launch {
            repository.saveApiKey(snapshot.apiKeyDraft)
            repository.saveGeminiModel(snapshot.modelDraft)
            _messages.emit("Gemini AI settings saved securely.")
        }
    }

    fun fetchModels() {
        val snapshot = _uiState.value
        _uiState.update { it.copy(isFetchingModels = true, connectionStatusMessage = null) }
        viewModelScope.launch {
            repository.fetchAvailableGeminiModels(snapshot.apiKeyDraft)
                .onSuccess { models ->
                    _uiState.update { current ->
                        if (models.isEmpty()) {
                            current.copy(
                                isFetchingModels = false,
                                availableModels = GeminiModelFilter.mergeWithDefaults(current.modelDraft),
                                connectionStatusMessage = "API key works, but no supported Flash models were returned. Showing default Flash options."
                            )
                        } else {
                            val matchingCurrent = models.firstOrNull {
                                it.equals(current.modelDraft.trim(), ignoreCase = true)
                            }
                            val resolvedModel = matchingCurrent ?: models.first()
                            val message = if (matchingCurrent != null) {
                                "Found ${models.size} supported Flash model(s). Select one from the dropdown."
                            } else {
                                "Found ${models.size} supported Flash model(s). Switched selection to \"$resolvedModel\" — tap Save AI Settings to apply."
                            }
                            current.copy(
                                isFetchingModels = false,
                                availableModels = models,
                                modelDraft = resolvedModel,
                                connectionStatusMessage = message
                            )
                        }
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isFetchingModels = false,
                            connectionStatusMessage = error.message ?: "Failed to fetch models."
                        )
                    }
                }
        }
    }

    fun testConnection() {
        val snapshot = _uiState.value
        _uiState.update { it.copy(isTestingConnection = true, connectionStatusMessage = null) }
        viewModelScope.launch {
            repository.testGeminiConnection(snapshot.apiKeyDraft, snapshot.modelDraft)
                .onSuccess { status ->
                    _uiState.update {
                        it.copy(isTestingConnection = false, connectionStatusMessage = status)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionStatusMessage = error.message ?: "Connection test failed."
                        )
                    }
                }
        }
    }

    fun saveDefaultTargets(applyToActiveDay: Boolean) {
        val snapshot = _uiState.value
        val cal = snapshot.caloriesDraft.toIntOrNull() ?: snapshot.settings.defaultCalorieTarget
        val pro = snapshot.proteinDraft.toIntOrNull() ?: snapshot.settings.defaultProteinTarget
        val mode = snapshot.goalModeDraft
        viewModelScope.launch {
            repository.saveDefaultTargets(cal, pro, mode)
            if (applyToActiveDay) {
                repository.updateActiveDayTargets(cal, pro, mode)
                _messages.emit("Saved defaults and updated current active day.")
            } else {
                _messages.emit("Saved default targets for future days.")
            }
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            repository.saveThemeMode(themeMode)
        }
    }

    fun setPhotoRetentionDays(days: Int) {
        viewModelScope.launch {
            repository.savePhotoRetentionDays(days)
            if (days > 0) {
                repository.pruneOldPhotosIfEnabled()
                refreshStorageSize()
            }
            val label = if (days == 0) "Never" else "$days days"
            _messages.emit("Auto-prune policy set to: $label")
        }
    }

    fun clearAllPhotos() {
        viewModelScope.launch {
            repository.clearAllMealPhotos()
            refreshStorageSize()
            _messages.emit("Cleared all saved meal photos. Macro logs were kept.")
        }
    }

    fun exportJsonBackup(uri: Uri) {
        viewModelScope.launch {
            repository.exportJsonBackup(uri)
                .onSuccess { _messages.emit("JSON backup exported (API key excluded for safety).") }
                .onFailure { err -> _messages.emit("Backup failed: ${err.message}") }
        }
    }

    fun importJsonBackup(uri: Uri) {
        viewModelScope.launch {
            repository.importJsonBackup(uri)
                .onSuccess { doc ->
                    val settings = repository.getSettings()
                    _uiState.update {
                        it.copy(
                            modelDraft = settings.geminiModel,
                            caloriesDraft = settings.defaultCalorieTarget.toString(),
                            proteinDraft = settings.defaultProteinTarget.toString(),
                            goalModeDraft = settings.defaultGoalMode,
                            availableModels = GeminiModelFilter.mergeWithDefaults(settings.geminiModel)
                        )
                    }
                    refreshStorageSize()
                    _messages.emit(
                        "Restored ${doc.daySessions.size} day(s) and ${doc.favorites.size} favorite(s)."
                    )
                }
                .onFailure { err -> _messages.emit("Restore failed: ${err.message}") }
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            repository.exportCsv(uri)
                .onSuccess { _messages.emit("CSV exported successfully.") }
                .onFailure { err -> _messages.emit("CSV export failed: ${err.message}") }
        }
    }

    class Factory(private val repository: MacroRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository) as T
        }
    }
}
