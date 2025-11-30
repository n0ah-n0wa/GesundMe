package com.n0wa.gesundme.presentation.screens.weight_entries_list

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.UserSettings

data class WeightEntriesListUiState(
    val isLoading: Boolean = false,
    val isDeleting: Boolean = false,
    val entries: List<WeightEntry> = emptyList(),
    val userSettings: UserSettings? = null,
    val errorMessage: String? = null,
    val entryToDelete: Long? = null
)

