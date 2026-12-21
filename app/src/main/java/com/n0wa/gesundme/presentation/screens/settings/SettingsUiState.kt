package com.n0wa.gesundme.presentation.screens.settings

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.WeightUnit

data class SettingsUiState(
    val isLoading: Boolean = false,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val heightCm: Int = 170,
    val heightInput: String = "170",
    val heightFeetInput: String = "5",
    val heightInchesInput: String = "6.9",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val remindersUnavailable: Boolean = false,
    val reminderStatusMessage: String? = null,
    val privacyEnabled: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isSaveEnabled: Boolean = true
)
