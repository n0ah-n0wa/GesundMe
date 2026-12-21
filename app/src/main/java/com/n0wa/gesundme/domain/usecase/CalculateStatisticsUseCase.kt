package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightStatistics

class CalculateStatisticsUseCase @javax.inject.Inject constructor() {
    operator fun invoke(
        entries: List<WeightEntry>,
        settings: UserSettings,
        previousPeriodEntries: List<WeightEntry>? = null,
    ): WeightStatistics {
        if (entries.isEmpty()) {
            return WeightStatistics(
                minWeight = null,
                maxWeight = null,
                averageWeight = null,
                bmi = null,
                weightChange = null,
                totalChange = null,
            )
        }

        val chronological = entries.sortedWith(
            compareBy<WeightEntry> { it.timestamp }.thenBy { it.id },
        )
        val weights = chronological.map { it.weightKg }
        val minWeight = weights.minOrNull()
        val maxWeight = weights.maxOrNull()
        val averageWeight = weights.average().toFloat()

        val latestWeight = chronological.last().weightKg
        val heightMeters = settings.heightCm / 100f
        val bmi = if (settings.heightCm > 0 && heightMeters > 0f) {
            latestWeight / (heightMeters * heightMeters)
        } else {
            null
        }

        val weightChange = if (!previousPeriodEntries.isNullOrEmpty()) {
            val previousAverage = previousPeriodEntries.map { it.weightKg }.average().toFloat()
            averageWeight - previousAverage
        } else {
            null
        }

        val totalChange = if (chronological.size > 1) {
            chronological.last().weightKg - chronological.first().weightKg
        } else {
            null
        }

        return WeightStatistics(
            minWeight = minWeight,
            maxWeight = maxWeight,
            averageWeight = averageWeight,
            bmi = bmi,
            weightChange = weightChange,
            totalChange = totalChange,
        )
    }
}
