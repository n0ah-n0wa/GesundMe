package com.n0wa.gesundme.domain.model

/**
 * Canonical statistics for one selected range.
 *
 * Empty current-range behavior:
 * - [minWeight], [maxWeight], [averageWeight], [bmi] and [totalChange] are null.
 * - [weightChange] is null.
 * Null means "unavailable", never a real 0 kg or BMI 0 measurement.
 *
 * Invalid or non-positive [UserSettings.heightCm] yields a null [bmi].
 */
data class WeightStatistics(
    val minWeight: Float?,
    val maxWeight: Float?,
    val averageWeight: Float?,
    val bmi: Float?,
    val weightChange: Float?,
    val totalChange: Float?,
)
