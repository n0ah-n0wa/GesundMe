package com.n0wa.gesundme.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.usecase.ValidationResult
import com.n0wa.gesundme.presentation.screens.add_edit_weight.AddEditWeightUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class AddEditWeightViewModel @Inject constructor(
    private val useCases: UseCases
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddEditWeightUiState())
    val uiState: StateFlow<AddEditWeightUiState> = _uiState.asStateFlow()

    init {
        loadUserSettings()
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

    fun loadEntryForEdit(entryId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isEditMode = true, entryId = entryId) }
            
            // Get all entries and find the one to edit
            useCases.getWeightsForPeriod(0L, Long.MAX_VALUE)
                .catch { e ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load entry: ${e.message}"
                        )
                    }
                }
                .collect { entries ->
                    val entry = entries.find { it.id == entryId }
                    if (entry != null) {
                        val calendar = Calendar.getInstance().apply {
                            timeInMillis = entry.timestamp
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                weight = entry.weightKg.toString(),
                                selectedDateMillis = calendar.apply {
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }.timeInMillis,
                                selectedTimeMillis = entry.timestamp,
                                isSaveEnabled = useCases.validateWeightEntry.parseWeight(entry.weightKg.toString()) != null
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Entry not found"
                            )
                        }
                    }
                }
        }
    }

    fun updateWeight(weight: String) {
        val isValid = useCases.validateWeightEntry.parseWeight(weight) != null
        _uiState.update { 
            it.copy(
                weight = weight,
                isSaveEnabled = isValid
            )
        }
    }

    fun updateDate(dateMillis: Long) {
        _uiState.update { it.copy(selectedDateMillis = dateMillis) }
    }

    fun updateTime(timeMillis: Long) {
        _uiState.update { it.copy(selectedTimeMillis = timeMillis) }
    }

    fun saveEntry() {
        viewModelScope.launch {
            val currentState = _uiState.value
            
            // Validate using use case
            val validationResult = useCases.validateWeightEntry(
                weight = currentState.weight,
                dateMillis = currentState.selectedDateMillis,
                timeMillis = currentState.selectedTimeMillis
            )
            
            if (validationResult is ValidationResult.Invalid) {
                _uiState.update { it.copy(errorMessage = validationResult.message) }
                return@launch
            }

            // Parse weight and combine date/time using use case
            val weightValue = useCases.validateWeightEntry.parseWeight(currentState.weight)
                ?: run {
                    _uiState.update { it.copy(errorMessage = "Invalid weight value") }
                    return@launch
                }

            val timestamp = useCases.validateWeightEntry.combineDateTime(
                currentState.selectedDateMillis,
                currentState.selectedTimeMillis
            )

            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val entry = WeightEntry(
                    id = currentState.entryId ?: 0L,
                    timestamp = timestamp,
                    weightKg = weightValue
                )

                if (currentState.isEditMode && currentState.entryId != null) {
                    useCases.updateWeightEntry(entry)
                } else {
                    useCases.addWeightEntry(entry)
                }
                
                _uiState.update { it.copy(isLoading = false) }
            } catch (e: Exception) {
                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        errorMessage = "Failed to save entry: ${e.message}"
                    )
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}

