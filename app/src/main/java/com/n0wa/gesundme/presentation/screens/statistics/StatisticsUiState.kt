package com.n0wa.gesundme.presentation.screens.statistics

import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightStatistics
import java.time.LocalDate

data class StatisticsUiState(
    val isLoading: Boolean = false,
    val selectedRange: StatisticsRangeSelection =
        StatisticsRangeSelection.Predefined(TimePeriod.MONTH),
    val selectedPeriod: TimePeriod = TimePeriod.MONTH,
    val entries: List<WeightEntry> = emptyList(),
    val previousPeriodEntries: List<WeightEntry> = emptyList(),
    val statistics: WeightStatistics? = null,
    val userSettings: UserSettings? = null,
    val errorMessage: String? = null,
    val today: LocalDate = LocalDate.now()
) {
    val isEmpty: Boolean
        get() = !isLoading && errorMessage == null && entries.isEmpty()
}
