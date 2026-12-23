package com.macrotracker.app

import com.macrotracker.app.data.backup.BackupDaySession
import com.macrotracker.app.data.backup.BackupDocument
import com.macrotracker.app.data.backup.BackupFavorite
import com.macrotracker.app.data.backup.BackupManager
import com.macrotracker.app.data.backup.BackupMeal
import com.macrotracker.app.data.backup.BackupMealItem
import com.macrotracker.app.data.local.DaySessionEntity
import com.macrotracker.app.data.local.DaySessionWithMeals
import com.macrotracker.app.data.local.MealEntity
import com.macrotracker.app.data.local.MealItemEntity
import com.macrotracker.app.data.local.MealWithItems
import com.macrotracker.app.domain.EditableMealItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class BackupSerializationTest {

    @Test
    fun jsonRoundTrip_preservesSessionsMealsAndFavorites_andNeverContainsApiKey() {
        val original = BackupDocument(
            exportedAt = 1_700_000_000_000L,
            daySessions = listOf(
                BackupDaySession(
                    startedAt = 1_700_000_000_000L,
                    endedAt = 1_700_050_000_000L,
                    calorieTarget = 2100,
                    proteinTarget = 160,
                    goalMode = "CUT",
                    meals = listOf(
                        BackupMeal(
                            title = "Eggs & Toast",
                            mealTag = "BREAKFAST",
                            loggedAt = 1_700_001_000_000L,
                            items = listOf(
                                BackupMealItem("Eggs", "3 large", 215.0, 18.6, 1.1, 14.5, 0)
                            )
                        )
                    )
                )
            ),
            favorites = listOf(
                BackupFavorite(
                    title = "Daily Shake",
                    mealTag = "SNACK",
                    items = listOf(
                        EditableMealItem("id-1", "Whey", "1 scoop", 120.0, 25.0, 2.0, 1.0)
                    ),
                    createdAt = 1_700_000_000_000L
                )
            )
        )

        val json = BackupManager.serializeToJson(original)
        assertFalse(json.contains("apiKey", ignoreCase = true))

        val decoded = BackupManager.deserializeFromJson(json)
        assertEquals(1, decoded.daySessions.size)
        assertEquals("Eggs & Toast", decoded.daySessions[0].meals[0].title)
        assertEquals(1, decoded.favorites.size)
        assertEquals("Daily Shake", decoded.favorites[0].title)
    }

    @Test
    fun csvGeneration_escapesCommasAndQuotes() {
        val session = DaySessionWithMeals(
            session = DaySessionEntity(
                id = 1L,
                startedAt = 1_700_000_000_000L,
                endedAt = null,
                calorieTarget = 2000,
                proteinTarget = 150,
                goalMode = "CUT"
            ),
            meals = listOf(
                MealWithItems(
                    meal = MealEntity(
                        id = 10L,
                        daySessionId = 1L,
                        title = "Steak, \"Medium\"",
                        mealTag = "DINNER",
                        loggedAt = 1_700_002_000_000L
                    ),
                    items = listOf(
                        MealItemEntity(
                            id = 100L,
                            mealId = 10L,
                            name = "Ribeye, trimmed",
                            quantityLabel = "200g",
                            calories = 450.0,
                            proteinGrams = 48.0,
                            carbsGrams = 0.0,
                            fatGrams = 28.0
                        )
                    )
                )
            )
        )

        val csv = BackupManager.generateCsv(listOf(session), ZoneOffset.UTC)
        assertTrue(csv.startsWith("DayStart,DayEnd,GoalMode,CalorieTarget,ProteinTarget"))
        assertTrue(csv.contains("\"Steak, \"\"Medium\"\"\""))
        assertTrue(csv.contains("\"Ribeye, trimmed\""))
        assertTrue(csv.contains("ACTIVE"))
    }
}
