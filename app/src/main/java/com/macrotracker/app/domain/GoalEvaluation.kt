package com.macrotracker.app.domain

enum class CalorieStatus {
    UNDER,
    ON_TRACK,
    OVER
}

object GoalEvaluation {
    const val MAINTAIN_TOLERANCE = 0.10

    fun evaluateCalories(consumed: Double, target: Int, mode: GoalMode): CalorieStatus {
        val safeTarget = target.coerceAtLeast(1).toDouble()
        val safeConsumed = consumed.coerceAtLeast(0.0)
        return when (mode) {
            GoalMode.CUT -> if (safeConsumed <= safeTarget) CalorieStatus.ON_TRACK else CalorieStatus.OVER
            GoalMode.MAINTAIN -> {
                val low = safeTarget * (1.0 - MAINTAIN_TOLERANCE)
                val high = safeTarget * (1.0 + MAINTAIN_TOLERANCE)
                when {
                    safeConsumed < low -> CalorieStatus.UNDER
                    safeConsumed > high -> CalorieStatus.OVER
                    else -> CalorieStatus.ON_TRACK
                }
            }
            GoalMode.BULK -> if (safeConsumed >= safeTarget) CalorieStatus.ON_TRACK else CalorieStatus.UNDER
        }
    }

    fun isProteinHit(consumed: Double, target: Int): Boolean {
        return consumed >= target.coerceAtLeast(0).toDouble()
    }

    fun isCalorieGoalHit(consumed: Double, target: Int, mode: GoalMode): Boolean {
        return evaluateCalories(consumed, target, mode) == CalorieStatus.ON_TRACK
    }

    fun calorieDeltaLabel(consumed: Double, target: Int, mode: GoalMode): String {
        val diff = target - consumed
        val absDiff = kotlin.math.abs(diff)
        val rounded = kotlin.math.round(absDiff).toInt()
        return when (mode) {
            GoalMode.CUT -> if (diff >= 0) "$rounded kcal left" else "$rounded kcal over"
            GoalMode.MAINTAIN -> when {
                consumed < target * (1.0 - MAINTAIN_TOLERANCE) -> "$rounded kcal below"
                consumed > target * (1.0 + MAINTAIN_TOLERANCE) -> "$rounded kcal above"
                else -> "On target"
            }
            GoalMode.BULK -> if (diff > 0) "$rounded kcal to go" else "+$rounded kcal over min"
        }
    }

    fun proteinDeltaLabel(consumed: Double, target: Int): String {
        val diff = target - consumed
        return if (diff > 0.05) {
            "${formatMacro(diff)}g to go"
        } else {
            "Goal hit!"
        }
    }
}
