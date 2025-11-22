package com.n0wa.gesundme.presentation.screens.main

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.UserSettings

data class MainUiState(
    val isLoading: Boolean = false,
    val lastWeightEntry: WeightEntry? = null,
    val recentEntries: List<WeightEntry> = emptyList(), // Last 7 days for mini-chart
    val userSettings: UserSettings? = null,
    val errorMessage: String? = null
)

