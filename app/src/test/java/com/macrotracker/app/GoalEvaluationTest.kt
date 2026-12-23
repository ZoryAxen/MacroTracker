package com.macrotracker.app

import com.macrotracker.app.domain.CalorieStatus
import com.macrotracker.app.domain.GoalEvaluation
import com.macrotracker.app.domain.GoalMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalEvaluationTest {

    @Test
    fun cutMode_underOrEqualIsOnTrack_overIsOver() {
        assertEquals(CalorieStatus.ON_TRACK, GoalEvaluation.evaluateCalories(1800.0, 2000, GoalMode.CUT))
        assertEquals(CalorieStatus.ON_TRACK, GoalEvaluation.evaluateCalories(2000.0, 2000, GoalMode.CUT))
        assertEquals(CalorieStatus.OVER, GoalEvaluation.evaluateCalories(2001.0, 2000, GoalMode.CUT))
        assertTrue(GoalEvaluation.isCalorieGoalHit(1950.0, 2000, GoalMode.CUT))
        assertFalse(GoalEvaluation.isCalorieGoalHit(2100.0, 2000, GoalMode.CUT))
    }

    @Test
    fun maintainMode_withinTenPercentIsOnTrack() {
        assertEquals(CalorieStatus.UNDER, GoalEvaluation.evaluateCalories(1799.0, 2000, GoalMode.MAINTAIN))
        assertEquals(CalorieStatus.ON_TRACK, GoalEvaluation.evaluateCalories(1800.0, 2000, GoalMode.MAINTAIN))
        assertEquals(CalorieStatus.ON_TRACK, GoalEvaluation.evaluateCalories(2000.0, 2000, GoalMode.MAINTAIN))
        assertEquals(CalorieStatus.ON_TRACK, GoalEvaluation.evaluateCalories(2200.0, 2000, GoalMode.MAINTAIN))
        assertEquals(CalorieStatus.OVER, GoalEvaluation.evaluateCalories(2201.0, 2000, GoalMode.MAINTAIN))
    }

    @Test
    fun bulkMode_atOrAboveTargetIsOnTrack() {
        assertEquals(CalorieStatus.UNDER, GoalEvaluation.evaluateCalories(2499.0, 2500, GoalMode.BULK))
        assertEquals(CalorieStatus.ON_TRACK, GoalEvaluation.evaluateCalories(2500.0, 2500, GoalMode.BULK))
        assertEquals(CalorieStatus.ON_TRACK, GoalEvaluation.evaluateCalories(2700.0, 2500, GoalMode.BULK))
    }

    @Test
    fun proteinGoal_checksMinimum() {
        assertFalse(GoalEvaluation.isProteinHit(149.9, 150))
        assertTrue(GoalEvaluation.isProteinHit(150.0, 150))
        assertTrue(GoalEvaluation.isProteinHit(175.0, 150))
    }
}
