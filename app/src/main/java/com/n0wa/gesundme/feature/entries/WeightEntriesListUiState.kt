package com.n0wa.gesundme.feature.entries

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry

data class WeightEntriesListUiState(
    val isLoading: Boolean = false,
    val isDeleting: Boolean = false,
    val entries: List<WeightEntry> = emptyList(),
    val userSettings: UserSettings? = null,
    val errorMessage: String? = null,
    val entryToDelete: Long? = null,
)
