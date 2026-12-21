package com.n0wa.gesundme.feature.weightentry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.domain.measurement.MeasurementConversions
import com.n0wa.gesundme.domain.measurement.MeasurementInput
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.usecase.AddWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.GetWeightsForPeriodUseCase
import com.n0wa.gesundme.domain.usecase.UpdateWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.ValidateWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.ValidationResult
import com.n0wa.gesundme.feature.weightentry.AddEditWeightUiEvent
import com.n0wa.gesundme.feature.weightentry.AddEditWeightUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class AddEditWeightViewModel @Inject constructor(
    private val getUserSettings: GetUserSettingsUseCase,
    private val getWeightsForPeriod: GetWeightsForPeriodUseCase,
    private val validateWeightEntry: ValidateWeightEntryUseCase,
    private val addWeightEntry: AddWeightEntryUseCase,
    private val updateWeightEntry: UpdateWeightEntryUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AddEditWeightUiState(
            timeString = formatTimeFromMillis(System.currentTimeMillis()),
        ),
    )
    val uiState: StateFlow<AddEditWeightUiState> = _uiState.asStateFlow()

    private val _events = Channel<AddEditWeightUiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var saveInProgress = false
    private var editingCanonicalWeightKg: Float? = null
    private var userHasEditedWeight = false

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
            getUserSettings()
                .catch { e ->
                    _uiState.update { it.copy(errorMessage = "Failed to load settings: ${e.message}") }
                }
                .collect { settings ->
                    _uiState.update { it.copy(userSettings = settings) }
                    refreshUneditedDisplayWeight()
                }
        }
    }

    fun loadEntryForEdit(entryId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isEditMode = true, entryId = entryId) }

            // Get all entries and find the one to edit
            getWeightsForPeriod(0L, Long.MAX_VALUE)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load entry: ${e.message}",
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
                        editingCanonicalWeightKg = entry.weightKg
                        userHasEditedWeight = false
                        val displayWeight = formatWeightForForm(entry.weightKg, currentMeasurementSystem())
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                weight = displayWeight,
                                selectedDateMillis = calendar.apply {
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }.timeInMillis,
                                selectedTimeMillis = entry.timestamp,
                                timeString = timeString,
                                isSaveEnabled = validateWeightEntry.parseWeight(displayWeight) != null,
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Entry not found",
                            )
                        }
                    }
                }
        }
    }

    fun updateWeight(weight: String) {
        userHasEditedWeight = true
        val normalizedWeight = MeasurementInput.normalizeDecimalSeparator(weight)
        val isValid = validateWeightEntry.parseWeight(normalizedWeight) != null
        _uiState.update {
            it.copy(
                weight = normalizedWeight,
                isSaveEnabled = isValid,
            )
        }
    }

    fun updateDate(dateMillis: Long) {
        _uiState.update {
            it.copy(
                selectedDateMillis = dateMillis,
                showDatePicker = false,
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
                selectedTimeMillis = timeMillis ?: currentState.selectedTimeMillis,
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
        if (saveInProgress) {
            return
        }
        saveInProgress = true

        viewModelScope.launch {
            var saveSucceeded = false
            try {
                val currentState = _uiState.value

                // Validate time string first
                val timeValidationError = validateTimeString(currentState.timeString)
                if (timeValidationError != null) {
                    _uiState.update {
                        it.copy(
                            timeValidationError = timeValidationError,
                            errorMessage = timeValidationError,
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
                val validationResult = validateWeightEntry(
                    weight = currentState.weight,
                    dateMillis = currentState.selectedDateMillis,
                    timeMillis = timeMillis,
                )

                if (validationResult is ValidationResult.Invalid) {
                    _uiState.update { it.copy(errorMessage = validationResult.message) }
                    return@launch
                }

                // Parse the displayed weight, then convert to canonical kilograms exactly once
                val displayWeight = validateWeightEntry.parseWeight(currentState.weight)
                    ?: run {
                        _uiState.update { it.copy(errorMessage = "Invalid weight value") }
                        return@launch
                    }

                val canonicalWeightKg = canonicalKilogramsForSave(
                    displayWeight = displayWeight,
                    displayRaw = currentState.weight,
                    isEditMode = currentState.isEditMode,
                    system = currentMeasurementSystem(),
                ) ?: run {
                    _uiState.update { it.copy(errorMessage = "Invalid weight value") }
                    return@launch
                }

                val timestamp = validateWeightEntry.combineDateTime(
                    currentState.selectedDateMillis,
                    timeMillis,
                )

                _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }

                val entry = WeightEntry(
                    id = currentState.entryId ?: 0L,
                    timestamp = timestamp,
                    weightKg = canonicalWeightKg,
                )

                if (currentState.isEditMode && currentState.entryId != null) {
                    updateWeightEntry(entry)
                } else {
                    addWeightEntry(entry)
                }

                _uiState.update { it.copy(isLoading = false) }
                saveSucceeded = true
                _events.send(AddEditWeightUiEvent.Saved)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Failed to save entry: ${e.message}",
                    )
                }
            } finally {
                if (!saveSucceeded) {
                    saveInProgress = false
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun currentMeasurementSystem(): MeasurementSystem = _uiState.value.userSettings?.measurementSystem ?: MeasurementSystem.METRIC

    private fun formatWeightForForm(weightKg: Float, system: MeasurementSystem): String {
        val display = MeasurementConversions.kilogramsToDisplayWeight(weightKg.toDouble(), system)
            ?: return ""
        return MeasurementInput.formatDecimalForLocale(
            value = display,
            fractionDigits = MeasurementConversions.DISPLAY_FRACTION_DIGITS,
        ).orEmpty()
    }

    private fun refreshUneditedDisplayWeight() {
        val canonical = editingCanonicalWeightKg ?: return
        if (userHasEditedWeight) return
        val displayWeight = formatWeightForForm(canonical, currentMeasurementSystem())
        _uiState.update {
            it.copy(
                weight = displayWeight,
                isSaveEnabled = validateWeightEntry.parseWeight(displayWeight) != null,
            )
        }
    }

    private fun canonicalKilogramsForSave(
        displayWeight: Float,
        displayRaw: String,
        isEditMode: Boolean,
        system: MeasurementSystem,
    ): Float? {
        val original = editingCanonicalWeightKg
        if (isEditMode && original != null && isUnchangedDisplayedValue(displayRaw, original, system)) {
            return original
        }
        val kilograms = MeasurementConversions.displayWeightToKilograms(displayWeight.toDouble(), system)
            ?: return null
        return kilograms.toFloat().takeIf { it.isFinite() && it > 0f }
    }

    private fun isUnchangedDisplayedValue(raw: String, originalKg: Float, system: MeasurementSystem): Boolean {
        val entered = MeasurementInput.parsePositiveWeight(raw) ?: return false
        val formatted = formatWeightForForm(originalKg, system)
        val originalDisplayed = MeasurementInput.parsePositiveWeight(formatted) ?: return false
        return entered == originalDisplayed
    }
}
