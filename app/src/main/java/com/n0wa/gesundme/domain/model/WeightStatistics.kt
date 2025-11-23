package com.n0wa.gesundme.domain.model

data class WeightStatistics(
    val minWeight: Float,
    val maxWeight: Float,
    val averageWeight: Float,
    val bmi: Float,
    val weightChange: Float?,          // vs previous period (null if no previous period data)
    val averageWeightChange: Float?   // change from first to last entry (null if less than 2 entries)
)

