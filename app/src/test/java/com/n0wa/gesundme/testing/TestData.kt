package com.n0wa.gesundme.testing

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.domain.model.toMeasurementSystem

/**
 * Stable domain fixtures. Weight values are kilograms; height values are centimetres;
 * timestamps are Unix epoch milliseconds.
 */
object TestData {
    const val DEFAULT_HEIGHT_CM: Int = 170
    const val SAMPLE_WEIGHT_KG: Float = 70.0f

    fun weightEntry(
        id: Long = 1L,
        timestamp: Long = TestTime.FIXED_EPOCH_MILLIS,
        weightKg: Float = SAMPLE_WEIGHT_KG
    ): WeightEntry {
        return WeightEntry(
            id = id,
            timestamp = timestamp,
            weightKg = weightKg
        )
    }

    fun userSettings(
        weightUnit: WeightUnit = WeightUnit.KG,
        heightCm: Int = DEFAULT_HEIGHT_CM,
        reminderEnabled: Boolean = false,
        reminderHour: Int = 9,
        reminderMinute: Int = 0,
        privacyEnabled: Boolean = false,
        measurementSystem: MeasurementSystem = weightUnit.toMeasurementSystem()
    ): UserSettings {
        return UserSettings(
            weightUnit = weightUnit,
            heightCm = heightCm,
            reminderEnabled = reminderEnabled,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            privacyEnabled = privacyEnabled,
            measurementSystem = measurementSystem
        )
    }
}
