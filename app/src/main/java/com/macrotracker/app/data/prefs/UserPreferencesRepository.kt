package com.macrotracker.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.ThemeMode
import com.macrotracker.app.domain.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "macro_tracker_prefs")

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ENCRYPTED_API_KEY = stringPreferencesKey("encrypted_gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val DEFAULT_CALORIES = intPreferencesKey("default_calorie_target")
        val DEFAULT_PROTEIN = intPreferencesKey("default_protein_target")
        val DEFAULT_GOAL_MODE = stringPreferencesKey("default_goal_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PHOTO_RETENTION_DAYS = intPreferencesKey("photo_retention_days")
    }

    val settingsFlow: Flow<UserSettings> = context.userPrefsDataStore.data.map { prefs ->
        val encryptedKey = prefs[Keys.ENCRYPTED_API_KEY].orEmpty()
        UserSettings(
            apiKey = ApiKeyCipher.decrypt(encryptedKey),
            geminiModel = prefs[Keys.GEMINI_MODEL]?.takeIf { it.isNotBlank() }
                ?: UserSettings.DEFAULT_GEMINI_MODEL,
            defaultCalorieTarget = prefs[Keys.DEFAULT_CALORIES] ?: 2000,
            defaultProteinTarget = prefs[Keys.DEFAULT_PROTEIN] ?: 150,
            defaultGoalMode = GoalMode.fromStored(prefs[Keys.DEFAULT_GOAL_MODE]),
            themeMode = ThemeMode.fromStored(prefs[Keys.THEME_MODE]),
            photoRetentionDays = prefs[Keys.PHOTO_RETENTION_DAYS] ?: 0
        )
    }

    suspend fun getSettings(): UserSettings = settingsFlow.first()

    suspend fun saveApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        val encrypted = if (trimmed.isEmpty()) "" else ApiKeyCipher.encrypt(trimmed)
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_API_KEY] = encrypted
        }
    }

    suspend fun saveGeminiModel(model: String) {
        val cleaned = model.trim().removePrefix("models/")
            .ifBlank { UserSettings.DEFAULT_GEMINI_MODEL }
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.GEMINI_MODEL] = cleaned
        }
    }

    suspend fun saveDefaultTargets(calories: Int, protein: Int, goalMode: GoalMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_CALORIES] = calories.coerceIn(500, 10000)
            prefs[Keys.DEFAULT_PROTEIN] = protein.coerceIn(20, 600)
            prefs[Keys.DEFAULT_GOAL_MODE] = goalMode.name
        }
    }

    suspend fun saveThemeMode(themeMode: ThemeMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun savePhotoRetentionDays(days: Int) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.PHOTO_RETENTION_DAYS] = days.coerceAtLeast(0)
        }
    }
}
