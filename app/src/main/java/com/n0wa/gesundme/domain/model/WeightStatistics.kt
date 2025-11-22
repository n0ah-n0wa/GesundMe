package com.n0wa.gesundme.domain.model

data class WeightStatistics(
    val minWeight: Float,
    val maxWeight: Float,
    val averageWeight: Float,
    val bmi: Float,
    val weightChange: Float,           // vs previous period
    val averageWeightChange: Float     // change from first to last entry
)

