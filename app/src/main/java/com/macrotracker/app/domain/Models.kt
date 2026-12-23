package com.macrotracker.app.domain

import kotlinx.serialization.Serializable

enum class GoalMode(val displayName: String, val shortDescription: String) {
    CUT("Cut", "Stay at or under calorie target"),
    MAINTAIN("Maintain", "Stay within ±10% of calorie target"),
    BULK("Bulk", "Hit at least calorie target");

    companion object {
        fun fromStored(value: String?): GoalMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CUT
    }
}

enum class MealTag(val displayName: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack");

    companion object {
        fun fromStored(value: String?): MealTag? =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

@Serializable
data class ChatTurn(
    val role: String, // "user" or "model"
    val text: String
)

@Serializable
data class EditableMealItem(
    val localId: String,
    val name: String,
    val quantityLabel: String = "1 serving",
    val calories: Double = 0.0,
    val proteinGrams: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0
) {
    fun scale(factor: Double): EditableMealItem {
        val safeFactor = if (factor.isFinite() && factor > 0.0) factor else 1.0
        val newLabel = when {
            safeFactor == 1.0 -> quantityLabel
            quantityLabel.isBlank() -> "${formatCompactNumber(safeFactor)}x serving"
            else -> "$quantityLabel × ${formatCompactNumber(safeFactor)}"
        }
        return copy(
            quantityLabel = newLabel,
            calories = (calories * safeFactor).coerceAtLeast(0.0),
            proteinGrams = (proteinGrams * safeFactor).coerceAtLeast(0.0),
            carbsGrams = (carbsGrams * safeFactor).coerceAtLeast(0.0),
            fatGrams = (fatGrams * safeFactor).coerceAtLeast(0.0)
        )
    }
}

data class MacroTotals(
    val calories: Double = 0.0,
    val proteinGrams: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0
) {
    operator fun plus(other: MacroTotals): MacroTotals = MacroTotals(
        calories = calories + other.calories,
        proteinGrams = proteinGrams + other.proteinGrams,
        carbsGrams = carbsGrams + other.carbsGrams,
        fatGrams = fatGrams + other.fatGrams
    )
}

data class MealDraft(
    val title: String = "",
    val mealTag: MealTag? = null,
    val userPrompt: String = "",
    val aiSummary: String = "",
    val photoPaths: List<String> = emptyList(),
    val chatHistory: List<ChatTurn> = emptyList(),
    val items: List<EditableMealItem> = emptyList()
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

data class DaySummary(
    val id: Long,
    val startedAt: Long,
    val endedAt: Long?,
    val calorieTarget: Int,
    val proteinTarget: Int,
    val goalMode: GoalMode,
    val mealCount: Int,
    val totals: MacroTotals
) {
    val isActive: Boolean get() = endedAt == null
    val proteinHit: Boolean get() = GoalEvaluation.isProteinHit(totals.proteinGrams, proteinTarget)
    val calorieHit: Boolean get() = GoalEvaluation.isCalorieGoalHit(totals.calories, calorieTarget, goalMode)
    val calorieStatus: CalorieStatus get() = GoalEvaluation.evaluateCalories(totals.calories, calorieTarget, goalMode)
}

data class TrendStats(
    val windowSize: Int,
    val daysCount: Int,
    val avgCalories: Double,
    val avgProtein: Double,
    val avgCarbs: Double,
    val avgFat: Double,
    val proteinHitCount: Int,
    val calorieHitCount: Int,
    val currentProteinStreak: Int,
    val chartPoints: List<DaySummary> // oldest -> newest
) {
    val proteinHitRate: Float
        get() = if (daysCount > 0) proteinHitCount.toFloat() / daysCount.toFloat() else 0f
    val calorieHitRate: Float
        get() = if (daysCount > 0) calorieHitCount.toFloat() / daysCount.toFloat() else 0f
}

data class UserSettings(
    val apiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val defaultCalorieTarget: Int = 2000,
    val defaultProteinTarget: Int = 150,
    val defaultGoalMode: GoalMode = GoalMode.CUT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val photoRetentionDays: Int = 0 // 0 = Never auto-prune
) {
    val hasApiKey: Boolean get() = apiKey.isNotBlank()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
    }
}
