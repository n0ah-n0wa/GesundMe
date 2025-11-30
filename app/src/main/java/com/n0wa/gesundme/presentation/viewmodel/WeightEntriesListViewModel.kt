package com.n0wa.gesundme.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.presentation.screens.weight_entries_list.WeightEntriesListUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WeightEntriesListViewModel @Inject constructor(
    private val useCases: UseCases
) : ViewModel() {

    private val _uiState = MutableStateFlow(WeightEntriesListUiState())
    val uiState: StateFlow<WeightEntriesListUiState> = _uiState.asStateFlow()

    init {
        loadEntries()
        loadUserSettings()
    }

    private fun loadEntries() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            useCases.getWeightsForPeriod(0L, Long.MAX_VALUE)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load entries: ${e.message}"
                        )
                    }
                }
                .collect { entries ->
                    val sortedEntries = entries.sortedByDescending { it.timestamp }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            entries = sortedEntries
                        )
                    }
                }
        }
    }

    private fun loadUserSettings() {
        viewModelScope.launch {
            useCases.getUserSettings()
                .catch { e ->
                    _uiState.update { it.copy(errorMessage = "Failed to load settings: ${e.message}") }
                }
                .collect { settings ->
                    _uiState.update { it.copy(userSettings = settings) }
                }
        }
    }

    fun deleteEntry(entryId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, errorMessage = null) }
            try {
                useCases.deleteWeightEntry(entryId)
                _uiState.update { it.copy(isDeleting = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        errorMessage = "Failed to delete entry: ${e.message}"
                    )
                }
            }
        }
    }

    fun showDeleteConfirmation(entryId: Long) {
        _uiState.update { it.copy(entryToDelete = entryId) }
    }

    fun hideDeleteConfirmation() {
        _uiState.update { it.copy(entryToDelete = null) }
    }

    fun refresh() {
        loadEntries()
    }
}

