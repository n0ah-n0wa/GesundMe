package com.n0wa.gesundme.presentation.screens.add_edit_weight

sealed interface AddEditWeightUiEvent {
    data object Saved : AddEditWeightUiEvent
}
