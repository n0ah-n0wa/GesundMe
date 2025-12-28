package com.n0wa.gesundme.presentation.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.presentation.screens.settings.SettingsUiState
import com.n0wa.gesundme.presentation.util.PermissionHelper
import com.n0wa.gesundme.presentation.util.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val useCases: UseCases,
    private val application: Application
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            useCases.getUserSettings()
                .catch { e ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load settings: ${e.message}"
                        )
                    }
                }
                .collect { settings ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            weightUnit = settings.weightUnit,
                            heightCm = settings.heightCm,
                            heightInput = settings.heightCm.toString(),
                            reminderEnabled = settings.reminderEnabled,
                            reminderHour = settings.reminderHour,
                            reminderMinute = settings.reminderMinute,
                            privacyEnabled = settings.privacyEnabled,
                            errorMessage = null
                        )
                    }
                }
        }
    }

    fun updateWeightUnit(unit: WeightUnit) {
        _uiState.update { 
            it.copy(
                weightUnit = unit,
                successMessage = null // Clear success message when settings change
            )
        }
    }

    fun updateHeightInput(height: String) {
        val heightValue = height.toIntOrNull()
        val isValid = heightValue != null && heightValue > 0 && heightValue <= 300
        
        _uiState.update {
            it.copy(
                heightInput = height,
                heightCm = heightValue ?: it.heightCm,
                isSaveEnabled = isValid,
                errorMessage = if (height.isNotEmpty() && !isValid) {
                    "Height must be between 1 and 300 cm"
                } else null,
                successMessage = null // Clear success message when settings change
            )
        }
    }

    fun saveSettings() {
        viewModelScope.launch {
            val currentState = _uiState.value
            
            val heightValue = currentState.heightInput.toIntOrNull()
            if (heightValue == null || heightValue <= 0 || heightValue > 300) {
                _uiState.update {
                    it.copy(errorMessage = "Please enter a valid height (1-300 cm)")
                }
                return@launch
            }

            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val settings = UserSettings(
                    weightUnit = currentState.weightUnit,
                    heightCm = heightValue,
                    reminderEnabled = currentState.reminderEnabled,
                    reminderHour = currentState.reminderHour,
                    reminderMinute = currentState.reminderMinute,
                    privacyEnabled = currentState.privacyEnabled
                )
                
                useCases.updateUserSettings(settings)
                
                // Schedule or cancel reminder based on settings
                if (settings.reminderEnabled) {
                    // Check if notification permission is granted
                    if (!PermissionHelper.hasNotificationPermission(application)) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Notification permission is required for reminders. Please grant permission in settings."
                            )
                        }
                        return@launch
                    }
                    
                    ReminderScheduler.scheduleDailyReminder(
                        application,
                        settings.reminderHour,
                        settings.reminderMinute
                    )
                } else {
                    ReminderScheduler.cancelReminder(application)
                }
                
                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        heightCm = heightValue,
                        successMessage = "Settings successfully saved"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Failed to save settings: ${e.message}"
                    )
                }
            }
        }
    }

    fun updateReminderEnabled(enabled: Boolean) {
        _uiState.update { 
            it.copy(
                reminderEnabled = enabled,
                successMessage = null
            )
        }
    }

    fun updateReminderTime(hour: Int, minute: Int) {
        _uiState.update { 
            it.copy(
                reminderHour = hour,
                reminderMinute = minute,
                successMessage = null
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
    
    fun checkNotificationPermission(): Boolean {
        return PermissionHelper.hasNotificationPermission(application)
    }
    
    fun updatePrivacyEnabled(enabled: Boolean) {
        _uiState.update { 
            it.copy(
                privacyEnabled = enabled,
                successMessage = null
            )
        }
    }
}

