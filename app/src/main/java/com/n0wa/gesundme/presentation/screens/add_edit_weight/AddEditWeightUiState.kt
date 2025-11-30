package com.n0wa.gesundme.presentation.screens.add_edit_weight

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.UserSettings

data class AddEditWeightUiState(
    val isLoading: Boolean = false,
    val weight: String = "",
    val selectedDateMillis: Long = System.currentTimeMillis(),
    val selectedTimeMillis: Long = System.currentTimeMillis(),
    val timeString: String = "",
    val showDatePicker: Boolean = false,
    val timeValidationError: String? = null,
    val isEditMode: Boolean = false,
    val entryId: Long? = null,
    val userSettings: UserSettings? = null,
    val errorMessage: String? = null,
    val isSaveEnabled: Boolean = false,
    val successMessage: String? = null
)

