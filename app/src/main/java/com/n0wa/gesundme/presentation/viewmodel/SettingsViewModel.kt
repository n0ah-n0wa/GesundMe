package com.n0wa.gesundme.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.presentation.screens.settings.SettingsUiState
import com.n0wa.gesundme.presentation.util.ReminderGateway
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
    private val reminderGateway: ReminderGateway
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var heightForm = HeightSettingsForm.fromCanonical(
        heightCm = 170,
        system = MeasurementSystem.METRIC
    )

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
                    heightForm = HeightSettingsForm.fromCanonical(
                        heightCm = settings.heightCm,
                        system = settings.measurementSystem
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            reminderEnabled = settings.reminderEnabled,
                            reminderHour = settings.reminderHour,
                            reminderMinute = settings.reminderMinute,
                            privacyEnabled = settings.privacyEnabled,
                            errorMessage = null
                        ).withHeightForm(heightForm)
                    }
                }
        }
    }

    fun updateMeasurementSystem(system: MeasurementSystem) {
        heightForm = heightForm.switchSystem(system)
        _uiState.update {
            it.copy(successMessage = null).withHeightForm(heightForm)
        }
    }

    fun updateHeightInput(height: String) {
        heightForm = heightForm.updateMetricInput(height)
        publishHeightForm()
    }

    fun updateHeightFeetInput(feet: String) {
        heightForm = heightForm.updateFeetInput(feet)
        publishHeightForm()
    }

    fun updateHeightInchesInput(inches: String) {
        heightForm = heightForm.updateInchesInput(inches)
        publishHeightForm()
    }

    fun saveSettings() {
        viewModelScope.launch {
            val currentState = _uiState.value
            val heightValue = heightForm.canonicalHeightForSave()
            if (heightValue == null) {
                _uiState.update {
                    it.copy(errorMessage = heightForm.saveErrorMessage())
                }
                return@launch
            }

            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                val settings = UserSettings(
                    weightUnit = currentState.measurementSystem.toWeightUnit(),
                    heightCm = heightValue,
                    reminderEnabled = currentState.reminderEnabled,
                    reminderHour = currentState.reminderHour,
                    reminderMinute = currentState.reminderMinute,
                    privacyEnabled = currentState.privacyEnabled,
                    measurementSystem = currentState.measurementSystem
                )

                useCases.updateUserSettings(settings)

                if (settings.reminderEnabled) {
                    if (!reminderGateway.hasNotificationPermission()) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Notification permission is required for reminders. Please grant permission in settings."
                            )
                        }
                        return@launch
                    }

                    reminderGateway.scheduleDailyReminder(
                        settings.reminderHour,
                        settings.reminderMinute
                    )
                } else {
                    reminderGateway.cancelReminder()
                }

                heightForm = HeightSettingsForm.fromCanonical(
                    heightCm = heightValue,
                    system = settings.measurementSystem
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        successMessage = "Settings successfully saved"
                    ).withHeightForm(heightForm)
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
        return reminderGateway.hasNotificationPermission()
    }

    fun updatePrivacyEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(
                privacyEnabled = enabled,
                successMessage = null
            )
        }
    }

    private fun publishHeightForm() {
        _uiState.update {
            it.copy(
                errorMessage = heightForm.liveErrorMessage(),
                successMessage = null
            ).withHeightForm(heightForm)
        }
    }
}

private fun SettingsUiState.withHeightForm(form: HeightSettingsForm): SettingsUiState {
    return copy(
        measurementSystem = form.measurementSystem,
        weightUnit = form.measurementSystem.toWeightUnit(),
        heightCm = form.canonicalHeightCm,
        heightInput = form.metricInput,
        heightFeetInput = form.feetInput,
        heightInchesInput = form.inchesInput,
        isSaveEnabled = form.isSaveEnabled()
    )
}
