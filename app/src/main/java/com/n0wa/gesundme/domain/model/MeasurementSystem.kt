package com.n0wa.gesundme.domain.model

/**
 * Display/input system for weight and height.
 * Canonical storage remains kilograms and centimetres regardless of this value.
 */
enum class MeasurementSystem {
    METRIC,
    IMPERIAL;

    fun toWeightUnit(): WeightUnit {
        return when (this) {
            METRIC -> WeightUnit.KG
            IMPERIAL -> WeightUnit.LBS
        }
    }
}

fun WeightUnit.toMeasurementSystem(): MeasurementSystem {
    return when (this) {
        WeightUnit.KG -> MeasurementSystem.METRIC
        WeightUnit.LBS -> MeasurementSystem.IMPERIAL
    }
}
