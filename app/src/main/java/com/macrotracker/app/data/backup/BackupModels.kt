package com.macrotracker.app.data.backup

import com.macrotracker.app.domain.ChatTurn
import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.ThemeMode
import kotlinx.serialization.Serializable

@Serializable
data class BackupDocument(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val settings: BackupSettings = BackupSettings(),
    val daySessions: List<BackupDaySession> = emptyList(),
    val favorites: List<BackupFavorite> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/**
 * Intentionally excludes the Gemini API key so backups are safe to store in cloud drives.
 */
@Serializable
data class BackupSettings(
    val geminiModel: String = "gemini-2.5-flash",
    val defaultCalorieTarget: Int = 2000,
    val defaultProteinTarget: Int = 150,
    val defaultGoalMode: String = GoalMode.CUT.name,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val photoRetentionDays: Int = 0
)

@Serializable
data class BackupDaySession(
    val startedAt: Long,
    val endedAt: Long? = null,
    val calorieTarget: Int,
    val proteinTarget: Int,
    val goalMode: String = GoalMode.CUT.name,
    val notes: String = "",
    val meals: List<BackupMeal> = emptyList()
)

@Serializable
data class BackupMeal(
    val title: String,
    val mealTag: String? = null,
    val loggedAt: Long,
    val userPrompt: String = "",
    val aiSummary: String = "",
    val photoPaths: List<String> = emptyList(),
    val chatHistory: List<ChatTurn> = emptyList(),
    val items: List<BackupMealItem> = emptyList()
)

@Serializable
data class BackupMealItem(
    val name: String,
    val quantityLabel: String = "1 serving",
    val calories: Double = 0.0,
    val proteinGrams: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0,
    val sortOrder: Int = 0
)

@Serializable
data class BackupFavorite(
    val title: String,
    val mealTag: String? = null,
    val items: List<EditableMealItem> = emptyList(),
    val createdAt: Long,
    val lastUsedAt: Long? = null,
    val useCount: Int = 0
)
