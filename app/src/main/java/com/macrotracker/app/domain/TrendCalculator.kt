package com.macrotracker.app.domain

object TrendCalculator {
    fun computeTrends(sessions: List<DaySummary>, windowSize: Int): TrendStats {
        val safeWindow = windowSize.coerceAtLeast(1)
        // Include closed days or active days that already have at least one meal.
        val eligible = sessions
            .filter { !it.isActive || it.mealCount > 0 }
            .sortedByDescending { it.startedAt }

        val windowed = eligible.take(safeWindow)
        val count = windowed.size

        if (count == 0) {
            return TrendStats(
                windowSize = safeWindow,
                daysCount = 0,
                avgCalories = 0.0,
                avgProtein = 0.0,
                avgCarbs = 0.0,
                avgFat = 0.0,
                proteinHitCount = 0,
                calorieHitCount = 0,
                currentProteinStreak = 0,
                chartPoints = emptyList()
            )
        }

        val totalCal = windowed.sumOf { it.totals.calories }
        val totalPro = windowed.sumOf { it.totals.proteinGrams }
        val totalCarb = windowed.sumOf { it.totals.carbsGrams }
        val totalFat = windowed.sumOf { it.totals.fatGrams }

        val proteinHits = windowed.count { it.proteinHit }
        val calorieHits = windowed.count { it.calorieHit }

        // Current streak checks newest-first. If the active day hasn't hit protein yet,
        // start checking from the most recent closed day so an in-progress day doesn't falsely break a streak.
        val streakCandidates = if (eligible.firstOrNull()?.isActive == true && eligible.first().proteinHit.not()) {
            eligible.drop(1)
        } else {
            eligible
        }
        val streak = streakCandidates.takeWhile { it.proteinHit }.count()

        return TrendStats(
            windowSize = safeWindow,
            daysCount = count,
            avgCalories = totalCal / count,
            avgProtein = totalPro / count,
            avgCarbs = totalCarb / count,
            avgFat = totalFat / count,
            proteinHitCount = proteinHits,
            calorieHitCount = calorieHits,
            currentProteinStreak = streak,
            chartPoints = windowed.reversed()
        )
    }
}
