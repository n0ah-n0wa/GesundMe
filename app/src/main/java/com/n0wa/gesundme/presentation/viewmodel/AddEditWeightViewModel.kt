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

    private val _uiState = MutableStateFlow(
        AddEditWeightUiState(
            timeString = formatTimeFromMillis(System.currentTimeMillis())
        )
    )
    val uiState: StateFlow<AddEditWeightUiState> = _uiState.asStateFlow()

    init {
        loadUserSettings()
    }
    
    companion object {
        fun formatTimeFromMillis(millis: Long): String {
            val calendar = Calendar.getInstance().apply {
                timeInMillis = millis
            }
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)
            return String.format("%02d:%02d", hour, minute)
        }
    }
    
    private fun validateTimeString(timeString: String): String? {
        if (timeString.isEmpty()) {
            return "Please enter a time"
        }
        
        // Check format HH:mm
        val parts = timeString.split(":")
        if (parts.size != 2) {
            return "Please enter time in format HH:mm (e.g., 14:30)"
        }
        
        val hourStr = parts[0]
        val minuteStr = parts[1]
        
        if (hourStr.length != 2 || minuteStr.length != 2) {
            return "Please enter time in format HH:mm (e.g., 14:30)"
        }
        
        val hour = hourStr.toIntOrNull()
        val minute = minuteStr.toIntOrNull()
        
        if (hour == null || minute == null) {
            return "Please enter valid numbers for time"
        }
        
        if (hour < 0 || hour > 23) {
            return "Hour must be between 00 and 23"
        }
        
        if (minute < 0 || minute > 59) {
            return "Minute must be between 00 and 59"
        }
        
        return null // Valid
    }
    
    private fun parseTimeString(timeString: String, dateMillis: Long): Long? {
        val validationError = validateTimeString(timeString)
        if (validationError != null) {
            return null
        }
        
        val parts = timeString.split(":")
        val hour = parts[0].toInt()
        val minute = parts[1].toInt()
        
        val calendar = Calendar.getInstance().apply {
            timeInMillis = dateMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        
        return calendar.timeInMillis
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
                        val timeString = formatTimeFromMillis(entry.timestamp)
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
                                timeString = timeString,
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
        // Normalize comma to period for decimal separator
        val normalizedWeight = weight.replace(',', '.')
        val isValid = useCases.validateWeightEntry.parseWeight(normalizedWeight) != null
        _uiState.update { 
            it.copy(
                weight = normalizedWeight,
                isSaveEnabled = isValid
            )
        }
    }

    fun updateDate(dateMillis: Long) {
        _uiState.update { 
            it.copy(
                selectedDateMillis = dateMillis,
                showDatePicker = false
            ) 
        }
    }

    fun updateTimeString(timeString: String) {
        val validationError = validateTimeString(timeString)
        val currentState = _uiState.value
        
        // Try to parse time if valid
        val timeMillis = if (validationError == null) {
            parseTimeString(timeString, currentState.selectedDateMillis)
        } else {
            null
        }
        
        _uiState.update { 
            it.copy(
                timeString = timeString,
                timeValidationError = validationError,
                selectedTimeMillis = timeMillis ?: currentState.selectedTimeMillis
            ) 
        }
    }
    
    fun showDatePicker() {
        _uiState.update { it.copy(showDatePicker = true) }
    }
    
    fun hideDatePicker() {
        _uiState.update { it.copy(showDatePicker = false) }
    }

    fun saveEntry() {
        viewModelScope.launch {
            val currentState = _uiState.value
            
            // Validate time string first
            val timeValidationError = validateTimeString(currentState.timeString)
            if (timeValidationError != null) {
                _uiState.update { 
                    it.copy(
                        timeValidationError = timeValidationError,
                        errorMessage = timeValidationError
                    ) 
                }
                return@launch
            }
            
            // Parse time string to milliseconds
            val timeMillis = parseTimeString(currentState.timeString, currentState.selectedDateMillis)
                ?: run {
                    _uiState.update { it.copy(errorMessage = "Invalid time format") }
                    return@launch
                }
            
            // Validate using use case
            val validationResult = useCases.validateWeightEntry(
                weight = currentState.weight,
                dateMillis = currentState.selectedDateMillis,
                timeMillis = timeMillis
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
                timeMillis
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
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            successMessage = "Changes successfully saved"
                        )
                    }
                } else {
                    useCases.addWeightEntry(entry)
                    _uiState.update { it.copy(isLoading = false) }
                }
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

