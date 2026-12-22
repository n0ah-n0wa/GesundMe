package com.n0wa.gesundme.domain.model

data class UserSettings(
    val weightUnit: WeightUnit,
    val heightCm: Int,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val privacyEnabled: Boolean = false,
    val measurementSystem: MeasurementSystem = weightUnit.toMeasurementSystem(),
)
