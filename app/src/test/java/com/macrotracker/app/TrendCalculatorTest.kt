package com.macrotracker.app

import com.macrotracker.app.domain.DaySummary
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.MacroTotals
import com.macrotracker.app.domain.TrendCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class TrendCalculatorTest {

    private fun makeDay(
        id: Long,
        startedAt: Long,
        endedAt: Long?,
        calories: Double,
        protein: Double,
        mealCount: Int = 2,
        calTarget: Int = 2000,
        proTarget: Int = 150,
        mode: GoalMode = GoalMode.CUT
    ) = DaySummary(
        id = id,
        startedAt = startedAt,
        endedAt = endedAt,
        calorieTarget = calTarget,
        proteinTarget = proTarget,
        goalMode = mode,
        mealCount = mealCount,
        totals = MacroTotals(calories = calories, proteinGrams = protein, carbsGrams = 180.0, fatGrams = 60.0)
    )

    @Test
    fun emptyActiveDay_isExcludedFromAverages() {
        val sessions = listOf(
            makeDay(id = 1, startedAt = 1000L, endedAt = 2000L, calories = 1800.0, protein = 160.0),
            makeDay(id = 2, startedAt = 2000L, endedAt = 3000L, calories = 2000.0, protein = 140.0),
            makeDay(id = 3, startedAt = 3000L, endedAt = null, calories = 0.0, protein = 0.0, mealCount = 0)
        )

        val stats = TrendCalculator.computeTrends(sessions, 7)
        assertEquals(2, stats.daysCount)
        assertEquals(1900.0, stats.avgCalories, 0.01)
        assertEquals(150.0, stats.avgProtein, 0.01)
        assertEquals(1, stats.proteinHitCount)
        assertEquals(2, stats.calorieHitCount)
        assertEquals(listOf(1L, 2L), stats.chartPoints.map { it.id })
    }

    @Test
    fun streak_ignoresInProgressActiveDayNotYetHit() {
        val sessions = listOf(
            makeDay(id = 1, startedAt = 1000L, endedAt = 2000L, calories = 1900.0, protein = 155.0),
            makeDay(id = 2, startedAt = 2000L, endedAt = 3000L, calories = 1950.0, protein = 165.0),
            makeDay(id = 3, startedAt = 3000L, endedAt = null, calories = 600.0, protein = 50.0, mealCount = 1)
        )

        val stats = TrendCalculator.computeTrends(sessions, 7)
        assertEquals(2, stats.currentProteinStreak)
    }

    @Test
    fun windowLimit_takesMostRecentSessionsOnly() {
        val sessions = (1L..10L).map { idx ->
            makeDay(id = idx, startedAt = idx * 1000L, endedAt = idx * 1000L + 500L, calories = 2000.0, protein = 150.0)
        }

        val stats = TrendCalculator.computeTrends(sessions, 7)
        assertEquals(7, stats.daysCount)
        assertEquals(4L, stats.chartPoints.first().id)
        assertEquals(10L, stats.chartPoints.last().id)
    }
}
