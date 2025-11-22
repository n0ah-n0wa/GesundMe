package com.n0wa.gesundme.presentation.screens.statistics

import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.domain.model.UserSettings

data class StatisticsUiState(
    val isLoading: Boolean = false,
    val selectedPeriod: TimePeriod = TimePeriod.MONTH,
    val entries: List<WeightEntry> = emptyList(),
    val previousPeriodEntries: List<WeightEntry> = emptyList(),
    val statistics: WeightStatistics? = null,
    val userSettings: UserSettings? = null,
    val errorMessage: String? = null
)

