package com.n0wa.gesundme.feature.home

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry

data class HomeUiState(
    val isLoading: Boolean = false,
    val lastWeightEntry: WeightEntry? = null,
    val recentEntries: List<WeightEntry> = emptyList(), // Last 7 days for mini-chart
    val userSettings: UserSettings? = null,
    val errorMessage: String? = null,
)
