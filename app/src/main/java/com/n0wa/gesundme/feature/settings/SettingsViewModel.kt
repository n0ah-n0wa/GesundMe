package com.n0wa.gesundme.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.core.notification.ReminderGateway
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.UpdateUserSettingsUseCase
import com.n0wa.gesundme.feature.settings.SettingsUiState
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
    private val getUserSettings: GetUserSettingsUseCase,
    private val updateUserSettings: UpdateUserSettingsUseCase,
    private val reminderGateway: ReminderGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var heightForm = HeightSettingsForm.fromCanonical(
        heightCm = 170,
        system = MeasurementSystem.METRIC,
    )
    private var persistedSettings: UserSettings? = null

    init {
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            getUserSettings()
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load settings: ${e.message}",
                        )
                    }
                }
                .collect { settings ->
                    persistedSettings = settings
                    heightForm = HeightSettingsForm.fromCanonical(
                        heightCm = settings.heightCm,
                        system = settings.measurementSystem,
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            reminderEnabled = settings.reminderEnabled,
                            reminderHour = settings.reminderHour,
                            reminderMinute = settings.reminderMinute,
                            privacyEnabled = settings.privacyEnabled,
                            errorMessage = null,
                        ).withHeightForm(heightForm)
                            .withReminderAvailability(reminderGateway.hasNotificationPermission())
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
                val previous = persistedSettings
                val permissionGranted = reminderGateway.hasNotificationPermission()
                val enablingWithoutPermission =
                    currentState.reminderEnabled &&
                        !permissionGranted &&
                        previous?.reminderEnabled != true

                val settings = UserSettings(
                    weightUnit = currentState.measurementSystem.toWeightUnit(),
                    heightCm = heightValue,
                    reminderEnabled = if (enablingWithoutPermission) {
                        false
                    } else {
                        currentState.reminderEnabled
                    },
                    reminderHour = currentState.reminderHour,
                    reminderMinute = currentState.reminderMinute,
                    privacyEnabled = currentState.privacyEnabled,
                    measurementSystem = currentState.measurementSystem,
                )

                updateUserSettings(settings)
                persistedSettings = settings

                val reminderChanged = previous == null ||
                    previous.reminderEnabled != settings.reminderEnabled ||
                    previous.reminderHour != settings.reminderHour ||
                    previous.reminderMinute != settings.reminderMinute

                if (enablingWithoutPermission) {
                    reminderGateway.cancelReminder()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            reminderEnabled = false,
                            errorMessage = REMINDERS_UNAVAILABLE_MESSAGE,
                        ).withReminderAvailability(permissionGranted = false)
                    }
                    return@launch
                }

                if (reminderChanged) {
                    if (settings.reminderEnabled && permissionGranted) {
                        reminderGateway.scheduleDailyReminder(
                            settings.reminderHour,
                            settings.reminderMinute,
                        )
                    } else {
                        reminderGateway.cancelReminder()
                    }
                }

                heightForm = HeightSettingsForm.fromCanonical(
                    heightCm = heightValue,
                    system = settings.measurementSystem,
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        reminderEnabled = settings.reminderEnabled,
                        successMessage = "Settings successfully saved",
                        errorMessage = null,
                    ).withHeightForm(heightForm)
                        .withReminderAvailability(permissionGranted)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Failed to save settings: ${e.message}",
                    )
                }
            }
        }
    }

    fun updateReminderEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(
                reminderEnabled = enabled,
                successMessage = null,
            ).withReminderAvailability(reminderGateway.hasNotificationPermission())
        }
    }

    fun updateReminderTime(hour: Int, minute: Int) {
        _uiState.update {
            it.copy(
                reminderHour = hour,
                reminderMinute = minute,
                successMessage = null,
            )
        }
    }

    fun refreshReminderAvailability() {
        _uiState.update {
            it.withReminderAvailability(reminderGateway.hasNotificationPermission())
        }
    }

    fun reportReminderPermissionDenied() {
        _uiState.update {
            it.copy(
                reminderEnabled = persistedSettings?.reminderEnabled == true,
                errorMessage = REMINDERS_UNAVAILABLE_MESSAGE,
            ).withReminderAvailability(permissionGranted = false)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun checkNotificationPermission(): Boolean = reminderGateway.hasNotificationPermission()

    fun updatePrivacyEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(
                privacyEnabled = enabled,
                successMessage = null,
            )
        }
    }

    private fun publishHeightForm() {
        _uiState.update {
            it.copy(
                errorMessage = heightForm.liveErrorMessage(),
                successMessage = null,
            ).withHeightForm(heightForm)
        }
    }

    companion object {
        const val REMINDERS_UNAVAILABLE_MESSAGE =
            "Reminders are unavailable until notification permission is granted. Enable notifications for GesundMe in system settings."
    }
}

private fun SettingsUiState.withHeightForm(form: HeightSettingsForm): SettingsUiState = copy(
    measurementSystem = form.measurementSystem,
    weightUnit = form.measurementSystem.toWeightUnit(),
    heightCm = form.canonicalHeightCm,
    heightInput = form.metricInput,
    heightFeetInput = form.feetInput,
    heightInchesInput = form.inchesInput,
    isSaveEnabled = form.isSaveEnabled(),
)

private fun SettingsUiState.withReminderAvailability(permissionGranted: Boolean): SettingsUiState {
    val unavailable = reminderEnabled && !permissionGranted
    return copy(
        remindersUnavailable = unavailable,
        reminderStatusMessage = if (unavailable) {
            SettingsViewModel.REMINDERS_UNAVAILABLE_MESSAGE
        } else {
            null
        },
    )
}
