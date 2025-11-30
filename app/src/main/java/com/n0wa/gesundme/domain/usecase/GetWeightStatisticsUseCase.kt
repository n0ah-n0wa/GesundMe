package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.domain.model.UserSettings

class CalculateStatisticsUseCase {
    operator fun invoke(
        entries: List<WeightEntry>,
        settings: UserSettings,
        previousPeriodEntries: List<WeightEntry>? = null
    ): WeightStatistics {
        if (entries.isEmpty()) {
            return WeightStatistics(
                minWeight = 0f,
                maxWeight = 0f,
                averageWeight = 0f,
                bmi = 0f,
                weightChange = null,
                averageWeightChange = null
            )
        }

        val weights = entries.map { it.weightKg }
        val minWeight = weights.minOrNull() ?: 0f
        val maxWeight = weights.maxOrNull() ?: 0f
        val averageWeight = weights.average().toFloat()

        // Calculate BMI: weight (kg) / (height (m))^2
        // Use the latest weight entry (most recent timestamp) instead of average
        val sortedEntries = entries.sortedBy { it.timestamp }
        val latestWeight = sortedEntries.last().weightKg
        val heightMeters = settings.heightCm / 100f
        val bmi = if (heightMeters > 0) latestWeight / (heightMeters * heightMeters) else 0f

        // Calculate weight change vs previous period (null if no previous period data)
        val weightChange = if (previousPeriodEntries?.isNotEmpty() == true) {
            val previousAverage = previousPeriodEntries.map { it.weightKg }.average().toFloat()
            averageWeight - previousAverage
        } else {
            null
        }

        // Calculate average weight change (difference between first and last entry)
        // Returns null if less than 2 entries (requires at least 2 entries to calculate change)
        val averageWeightChange = if (entries.size > 1) {
            val sortedEntries = entries.sortedBy { it.timestamp }
            sortedEntries.last().weightKg - sortedEntries.first().weightKg
        } else {
            null
        }

        return WeightStatistics(
            minWeight = minWeight,
            maxWeight = maxWeight,
            averageWeight = averageWeight,
            bmi = bmi,
            weightChange = weightChange,
            averageWeightChange = averageWeightChange
        )
    }
}

