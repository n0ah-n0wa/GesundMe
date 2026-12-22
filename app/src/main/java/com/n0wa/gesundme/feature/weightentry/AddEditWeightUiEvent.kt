package com.n0wa.gesundme.feature.weightentry

sealed interface AddEditWeightUiEvent {
    data object Saved : AddEditWeightUiEvent
}
