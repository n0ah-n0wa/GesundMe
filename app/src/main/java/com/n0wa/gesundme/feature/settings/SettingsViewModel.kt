package com.n0wa.gesundme.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.core.notification.ReminderGateway
import com.n0wa.gesundme.domain.backup.BackupExportFailure
import com.n0wa.gesundme.domain.backup.BackupExportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportFailure
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.BackupPreviewFailure
import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDateFormat
import com.n0wa.gesundme.domain.backup.CsvDecimalFormat
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvFilePreviewFailure
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvImportFailure
import com.n0wa.gesundme.domain.backup.CsvImportOutcome
import com.n0wa.gesundme.domain.backup.CsvPreviewFileError
import com.n0wa.gesundme.domain.backup.CsvPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.repository.BackupExportRepository
import com.n0wa.gesundme.domain.repository.BackupImportRepository
import com.n0wa.gesundme.domain.repository.BackupPreviewRepository
import com.n0wa.gesundme.domain.repository.CsvImportRepository
import com.n0wa.gesundme.domain.repository.CsvPreviewRepository
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.UpdateUserSettingsUseCase
import com.n0wa.gesundme.feature.settings.SettingsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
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
    private val backupExportRepository: BackupExportRepository,
    private val backupPreviewRepository: BackupPreviewRepository,
    private val backupImportRepository: BackupImportRepository,
    private val csvPreviewRepository: CsvPreviewRepository,
    private val csvImportRepository: CsvImportRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var heightForm = HeightSettingsForm.fromCanonical(
        heightCm = 170,
        system = MeasurementSystem.METRIC,
    )
    private var persistedSettings: UserSettings? = null
    private var restoreSource: String? = null
    private var csvSource: String? = null
    private var csvDelimiter: CsvDelimiter? = null
    private var csvColumnSelection = CsvColumnSelection()
    private var csvValueSelection = CsvValueParseSelection()
    private var csvValidOnly: Boolean = false
    private var csvMappingConfirmed: Boolean = false
    private var lastCsvParsed: CsvFilePreviewOutcome.Parsed? = null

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

    fun suggestedBackupFileName(): String = backupExportRepository.suggestedFileName()

    fun onBackupExportPickerOpened() {
        val status = _uiState.value.backupExportStatus
        if (status == BackupExportUiStatus.Selecting || status == BackupExportUiStatus.Exporting) {
            return
        }
        _uiState.update {
            it.copy(
                backupExportStatus = BackupExportUiStatus.Selecting,
                backupExportSuccessMessage = null,
                backupExportErrorMessage = null,
            )
        }
    }

    fun onBackupExportCancelled() {
        _uiState.update {
            it.copy(
                backupExportStatus = BackupExportUiStatus.Idle,
                backupExportSuccessMessage = null,
                backupExportErrorMessage = null,
            )
        }
    }

    fun exportBackup(destinationUri: String) {
        if (_uiState.value.backupExportStatus == BackupExportUiStatus.Exporting) {
            return
        }
        _uiState.update {
            it.copy(
                backupExportStatus = BackupExportUiStatus.Exporting,
                backupExportSuccessMessage = null,
                backupExportErrorMessage = null,
            )
        }
        viewModelScope.launch {
            try {
                when (val outcome = backupExportRepository.export(destinationUri)) {
                    is BackupExportOutcome.Success -> _uiState.update {
                        it.copy(
                            backupExportStatus = BackupExportUiStatus.Success,
                            backupExportSuccessMessage = BACKUP_EXPORTED_MESSAGE,
                            backupExportErrorMessage = null,
                        )
                    }
                    is BackupExportOutcome.Failed -> _uiState.update {
                        it.copy(
                            backupExportStatus = BackupExportUiStatus.Error,
                            backupExportSuccessMessage = null,
                            backupExportErrorMessage = outcome.reason.toUserMessage(),
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                onBackupExportCancelled()
                throw cancelled
            }
        }
    }

    fun onBackupRestorePickerOpened() {
        val status = _uiState.value.backupRestoreStatus
        if (status == BackupRestoreUiStatus.Selecting ||
            status == BackupRestoreUiStatus.Reading ||
            status == BackupRestoreUiStatus.Importing
        ) {
            return
        }
        restoreSource = null
        _uiState.update {
            it.copy(
                backupRestoreStatus = BackupRestoreUiStatus.Selecting,
                backupRestorePreview = null,
                backupRestoreErrorMessage = null,
                backupRestoreMode = ImportMode.Merge,
                backupRestoreSettings = false,
                backupRestoreReplaceDialogVisible = false,
                backupRestoreImportConfirmed = false,
                backupRestoreSummary = null,
            )
        }
    }

    fun onBackupRestoreCancelled() {
        restoreSource = null
        _uiState.update {
            it.copy(
                backupRestoreStatus = BackupRestoreUiStatus.Idle,
                backupRestorePreview = null,
                backupRestoreErrorMessage = null,
                backupRestoreMode = ImportMode.Merge,
                backupRestoreSettings = false,
                backupRestoreReplaceDialogVisible = false,
                backupRestoreImportConfirmed = false,
                backupRestoreSummary = null,
            )
        }
    }

    fun previewBackup(sourceUri: String) {
        val status = _uiState.value.backupRestoreStatus
        if (status == BackupRestoreUiStatus.Reading || status == BackupRestoreUiStatus.Importing) {
            return
        }
        restoreSource = sourceUri
        _uiState.update {
            it.copy(
                backupRestoreStatus = BackupRestoreUiStatus.Reading,
                backupRestorePreview = null,
                backupRestoreErrorMessage = null,
                backupRestoreMode = ImportMode.Merge,
                backupRestoreSettings = false,
                backupRestoreReplaceDialogVisible = false,
                backupRestoreImportConfirmed = false,
                backupRestoreSummary = null,
            )
        }
        viewModelScope.launch {
            try {
                when (val outcome = backupPreviewRepository.preview(sourceUri)) {
                    is BackupPreviewOutcome.Ready -> _uiState.update {
                        it.copy(
                            backupRestoreStatus = BackupRestoreUiStatus.PreviewReady,
                            backupRestorePreview = outcome.preview,
                            backupRestoreErrorMessage = null,
                            backupRestoreMode = ImportMode.Merge,
                            backupRestoreSettings = false,
                            backupRestoreReplaceDialogVisible = false,
                            backupRestoreImportConfirmed = false,
                            backupRestoreSummary = null,
                        )
                    }
                    is BackupPreviewOutcome.Failed -> {
                        restoreSource = null
                        _uiState.update {
                            it.copy(
                                backupRestoreStatus = BackupRestoreUiStatus.Error,
                                backupRestorePreview = null,
                                backupRestoreErrorMessage = outcome.reason.toUserMessage(),
                                backupRestoreSummary = null,
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                onBackupRestoreCancelled()
                throw cancelled
            }
        }
    }

    fun selectBackupRestoreMode(mode: ImportMode) {
        if (_uiState.value.backupRestoreStatus != BackupRestoreUiStatus.PreviewReady) {
            return
        }
        _uiState.update {
            it.copy(
                backupRestoreMode = mode,
                backupRestoreReplaceDialogVisible = false,
                backupRestoreImportConfirmed = false,
            )
        }
    }

    fun setBackupRestoreSettings(enabled: Boolean) {
        val preview = _uiState.value.backupRestorePreview ?: return
        if (!preview.settingsPresent) {
            return
        }
        _uiState.update { it.copy(backupRestoreSettings = enabled) }
    }

    fun requestBackupRestoreImport() {
        val state = _uiState.value
        if (state.backupRestoreStatus != BackupRestoreUiStatus.PreviewReady) {
            return
        }
        if (state.backupRestoreMode == ImportMode.Replace) {
            _uiState.update {
                it.copy(
                    backupRestoreReplaceDialogVisible = true,
                    backupRestoreImportConfirmed = false,
                )
            }
            return
        }
        executeConfirmedBackupImport()
    }

    fun confirmBackupRestoreReplace() {
        if (!_uiState.value.backupRestoreReplaceDialogVisible) {
            return
        }
        _uiState.update {
            it.copy(
                backupRestoreReplaceDialogVisible = false,
                backupRestoreImportConfirmed = true,
            )
        }
        executeConfirmedBackupImport()
    }

    fun dismissBackupRestoreReplaceDialog() {
        _uiState.update {
            it.copy(
                backupRestoreReplaceDialogVisible = false,
                backupRestoreImportConfirmed = false,
            )
        }
    }

    fun retryBackupSettingsRestore() {
        val source = restoreSource ?: return
        if (_uiState.value.backupRestoreStatus != BackupRestoreUiStatus.PartialSettingsFailure) {
            return
        }
        _uiState.update {
            it.copy(
                backupRestoreStatus = BackupRestoreUiStatus.Importing,
                backupRestoreErrorMessage = null,
            )
        }
        viewModelScope.launch {
            try {
                applyImportOutcome(backupImportRepository.retrySettingsRestore(source), preserveCounts = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            }
        }
    }

    private fun executeConfirmedBackupImport() {
        val state = _uiState.value
        val source = restoreSource ?: return
        if (state.backupRestoreStatus != BackupRestoreUiStatus.PreviewReady) {
            return
        }
        _uiState.update {
            it.copy(
                backupRestoreStatus = BackupRestoreUiStatus.Importing,
                backupRestoreErrorMessage = null,
                backupRestoreReplaceDialogVisible = false,
                backupRestoreImportConfirmed = true,
            )
        }
        viewModelScope.launch {
            try {
                applyImportOutcome(
                    backupImportRepository.importBackup(
                        sourceUri = source,
                        mode = state.backupRestoreMode,
                        restoreSettings = state.backupRestoreSettings,
                    ),
                    preserveCounts = false,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            }
        }
    }

    private fun applyImportOutcome(outcome: BackupImportOutcome, preserveCounts: Boolean) {
        when (outcome) {
            is BackupImportOutcome.Completed -> {
                restoreSource = null
                val summary = if (preserveCounts) {
                    _uiState.value.backupRestoreSummary?.copy(
                        settingsRestoreAttempted = true,
                        settingsRestored = true,
                    ) ?: outcome.summary
                } else {
                    outcome.summary
                }
                _uiState.update {
                    it.copy(
                        backupRestoreStatus = BackupRestoreUiStatus.ImportComplete,
                        backupRestorePreview = null,
                        backupRestoreSummary = summary,
                        backupRestoreErrorMessage = null,
                        backupRestoreReplaceDialogVisible = false,
                    )
                }
            }
            is BackupImportOutcome.PartialSettingsFailure -> {
                val summary = if (preserveCounts) {
                    _uiState.value.backupRestoreSummary?.copy(
                        settingsRestoreAttempted = true,
                        settingsRestored = false,
                    ) ?: outcome.summary
                } else {
                    outcome.summary
                }
                _uiState.update {
                    it.copy(
                        backupRestoreStatus = BackupRestoreUiStatus.PartialSettingsFailure,
                        backupRestorePreview = null,
                        backupRestoreSummary = summary,
                        backupRestoreErrorMessage = outcome.message,
                        backupRestoreReplaceDialogVisible = false,
                    )
                }
            }
            is BackupImportOutcome.Failed -> _uiState.update {
                it.copy(
                    backupRestoreStatus = BackupRestoreUiStatus.Error,
                    backupRestorePreview = null,
                    backupRestoreSummary = null,
                    backupRestoreErrorMessage = outcome.reason.toUserMessage(),
                    backupRestoreReplaceDialogVisible = false,
                    backupRestoreImportConfirmed = false,
                )
            }
        }
    }

    fun onCsvImportPickerOpened() {
        val status = _uiState.value.csvImportStatus
        if (status == CsvImportUiStatus.Selecting ||
            status == CsvImportUiStatus.Reading ||
            status == CsvImportUiStatus.Importing
        ) {
            return
        }
        resetCsvMappingState()
        _uiState.update {
            it.copy(
                csvImportStatus = CsvImportUiStatus.Selecting,
                csvMapping = null,
                csvPreview = null,
                csvImportErrorMessage = null,
                csvImportMode = ImportMode.Merge,
                csvValidOnly = false,
                csvReplaceDialogVisible = false,
                csvImportConfirmed = false,
                csvImportSummary = null,
            )
        }
    }

    fun onCsvImportCancelled() {
        resetCsvMappingState()
        _uiState.update {
            it.copy(
                csvImportStatus = CsvImportUiStatus.Idle,
                csvMapping = null,
                csvPreview = null,
                csvImportErrorMessage = null,
                csvImportMode = ImportMode.Merge,
                csvValidOnly = false,
                csvReplaceDialogVisible = false,
                csvImportConfirmed = false,
                csvImportSummary = null,
            )
        }
    }

    fun previewCsv(source: String) {
        val status = _uiState.value.csvImportStatus
        if (status == CsvImportUiStatus.Reading || status == CsvImportUiStatus.Importing) {
            return
        }
        csvSource = source
        csvDelimiter = null
        csvColumnSelection = CsvColumnSelection()
        csvValueSelection = CsvValueParseSelection()
        csvValidOnly = false
        csvMappingConfirmed = false
        lastCsvParsed = null
        loadCsvPreview()
    }

    fun selectCsvDelimiter(delimiter: CsvDelimiter) {
        if (isCsvBusy()) {
            return
        }
        csvDelimiter = delimiter
        csvMappingConfirmed = false
        reloadCsvPreview()
    }

    fun selectCsvDateColumn(column: Int) {
        if (isCsvBusy()) {
            return
        }
        csvColumnSelection = csvColumnSelection.copy(dateColumn = column)
        csvMappingConfirmed = false
        reloadCsvPreview()
    }

    fun selectCsvWeightColumn(column: Int) {
        if (isCsvBusy()) {
            return
        }
        csvColumnSelection = csvColumnSelection.copy(weightColumn = column)
        csvMappingConfirmed = false
        reloadCsvPreview()
    }

    fun selectCsvUnitColumn(column: Int?) {
        if (isCsvBusy()) {
            return
        }
        csvColumnSelection = csvColumnSelection.copy(unitColumn = column, defaultUnit = null)
        csvMappingConfirmed = false
        reloadCsvPreview()
    }

    fun selectCsvTimeColumn(column: Int?) {
        if (isCsvBusy()) {
            return
        }
        csvColumnSelection = csvColumnSelection.copy(timeColumn = column)
        csvMappingConfirmed = false
        reloadCsvPreview()
    }

    fun selectCsvDefaultUnit(unit: CsvWeightUnit) {
        if (isCsvBusy()) {
            return
        }
        csvColumnSelection = csvColumnSelection.copy(defaultUnit = unit)
        csvMappingConfirmed = false
        reloadCsvPreview()
    }

    fun selectCsvDateFormat(format: CsvDateFormat) {
        if (isCsvBusy()) {
            return
        }
        csvValueSelection = csvValueSelection.copy(dateFormat = format)
        csvMappingConfirmed = false
        reloadCsvPreview()
    }

    fun selectCsvDecimalFormat(format: CsvDecimalFormat) {
        if (isCsvBusy()) {
            return
        }
        csvValueSelection = csvValueSelection.copy(decimalFormat = format)
        csvMappingConfirmed = false
        reloadCsvPreview()
    }

    fun confirmCsvMapping() {
        if (isCsvBusy()) {
            return
        }
        val mapping = _uiState.value.csvMapping ?: return
        if (!mapping.canConfirmMapping) {
            return
        }
        csvMappingConfirmed = true
        val parsed = lastCsvParsed
        if (parsed?.result is CsvPreviewOutcome.Ready) {
            showCsvPreview(parsed)
            return
        }
        _uiState.update {
            it.copy(csvMapping = mapping.copy(mappingConfirmed = true))
        }
    }

    fun setCsvValidOnly(enabled: Boolean) {
        if (_uiState.value.csvImportStatus != CsvImportUiStatus.PreviewReady) {
            return
        }
        val preview = _uiState.value.csvPreview ?: return
        if (enabled && !preview.validOnlyAvailable) {
            return
        }
        csvValidOnly = enabled
        csvMappingConfirmed = true
        loadCsvPreview()
    }

    fun selectCsvImportMode(mode: ImportMode) {
        if (_uiState.value.csvImportStatus != CsvImportUiStatus.PreviewReady) {
            return
        }
        _uiState.update {
            it.copy(
                csvImportMode = mode,
                csvReplaceDialogVisible = false,
                csvImportConfirmed = false,
            )
        }
    }

    fun requestCsvImport() {
        val state = _uiState.value
        if (state.csvImportStatus != CsvImportUiStatus.PreviewReady) {
            return
        }
        if (state.csvPreview?.canImport != true) {
            return
        }
        if (state.csvImportMode == ImportMode.Replace) {
            _uiState.update {
                it.copy(
                    csvReplaceDialogVisible = true,
                    csvImportConfirmed = false,
                )
            }
            return
        }
        executeConfirmedCsvImport()
    }

    fun confirmCsvReplace() {
        if (!_uiState.value.csvReplaceDialogVisible) {
            return
        }
        if (_uiState.value.csvPreview?.canImport != true) {
            return
        }
        _uiState.update {
            it.copy(
                csvReplaceDialogVisible = false,
                csvImportConfirmed = true,
            )
        }
        executeConfirmedCsvImport()
    }

    private fun executeConfirmedCsvImport() {
        val state = _uiState.value
        val source = csvSource ?: return
        if (state.csvImportStatus != CsvImportUiStatus.PreviewReady) {
            return
        }
        if (state.csvPreview?.canImport != true) {
            return
        }
        _uiState.update {
            it.copy(
                csvImportStatus = CsvImportUiStatus.Importing,
                csvImportConfirmed = true,
                csvImportErrorMessage = null,
                csvReplaceDialogVisible = false,
            )
        }
        viewModelScope.launch {
            try {
                when (
                    val outcome = csvImportRepository.importCsv(
                        sourceUri = source,
                        mode = state.csvImportMode,
                        delimiter = csvDelimiter,
                        columnSelection = csvColumnSelection,
                        valueSelection = csvValueSelection,
                        validOnly = csvValidOnly,
                    )
                ) {
                    is CsvImportOutcome.Completed -> {
                        csvSource = null
                        _uiState.update {
                            it.copy(
                                csvImportStatus = CsvImportUiStatus.ImportComplete,
                                csvPreview = null,
                                csvMapping = null,
                                csvImportSummary = outcome.summary,
                                csvImportErrorMessage = null,
                            )
                        }
                    }
                    is CsvImportOutcome.Failed -> _uiState.update {
                        it.copy(
                            csvImportStatus = CsvImportUiStatus.Error,
                            csvImportSummary = null,
                            csvImportErrorMessage = outcome.reason.toUserMessage(),
                            csvImportConfirmed = false,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            }
        }
    }

    fun dismissCsvReplaceDialog() {
        _uiState.update {
            it.copy(
                csvReplaceDialogVisible = false,
                csvImportConfirmed = false,
            )
        }
    }

    private fun reloadCsvPreview() {
        if (csvSource == null) {
            return
        }
        loadCsvPreview()
    }

    private fun loadCsvPreview() {
        val source = csvSource ?: return
        _uiState.update {
            it.copy(
                csvImportStatus = CsvImportUiStatus.Reading,
                csvImportErrorMessage = null,
            )
        }
        viewModelScope.launch {
            try {
                when (
                    val outcome = csvPreviewRepository.preview(
                        sourceUri = source,
                        delimiter = csvDelimiter,
                        columnSelection = csvColumnSelection,
                        valueSelection = csvValueSelection,
                        validOnly = csvValidOnly,
                    )
                ) {
                    is CsvFilePreviewOutcome.Parsed -> applyCsvPreview(outcome)
                    is CsvFilePreviewOutcome.Failed -> {
                        csvSource = null
                        lastCsvParsed = null
                        _uiState.update {
                            it.copy(
                                csvImportStatus = CsvImportUiStatus.Error,
                                csvMapping = null,
                                csvPreview = null,
                                csvImportErrorMessage = outcome.reason.toUserMessage(),
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                onCsvImportCancelled()
                throw cancelled
            }
        }
    }

    private fun applyCsvPreview(parsed: CsvFilePreviewOutcome.Parsed) {
        lastCsvParsed = parsed
        val outcome = parsed.result
        val mapping = outcome.toMappingUiState(
            selectedDelimiter = csvDelimiter,
            columnSelection = csvColumnSelection,
            valueSelection = csvValueSelection,
        )
        if (mapping == null) {
            csvSource = null
            lastCsvParsed = null
            _uiState.update {
                it.copy(
                    csvImportStatus = CsvImportUiStatus.Error,
                    csvMapping = null,
                    csvPreview = null,
                    csvImportErrorMessage = (outcome as CsvPreviewOutcome.Failed).error.toUserMessage(),
                )
            }
            return
        }
        if (csvMappingConfirmed && parsed.result is CsvPreviewOutcome.Ready) {
            showCsvPreview(parsed)
            return
        }
        _uiState.update {
            it.copy(
                csvImportStatus = CsvImportUiStatus.Mapping,
                csvMapping = mapping,
                csvPreview = null,
                csvImportErrorMessage = null,
                csvReplaceDialogVisible = false,
                csvImportConfirmed = false,
            )
        }
    }

    private fun showCsvPreview(parsed: CsvFilePreviewOutcome.Parsed) {
        val ready = parsed.result as? CsvPreviewOutcome.Ready ?: return
        val preview = ready.preview
        _uiState.update {
            it.copy(
                csvImportStatus = CsvImportUiStatus.PreviewReady,
                csvMapping = it.csvMapping?.copy(mappingConfirmed = true),
                csvPreview = CsvPreviewUiState(
                    totalSourceRows = preview.totalSourceRows,
                    validCount = preview.validCount,
                    invalidCount = preview.invalidCount,
                    duplicateCount = preview.duplicateCount,
                    earliestTimestampEpochMillis = preview.earliestTimestampEpochMillis,
                    latestTimestampEpochMillis = preview.latestTimestampEpochMillis,
                    columns = preview.columns,
                    dateColumn = preview.mapping.dateColumn,
                    weightColumn = preview.mapping.weightColumn,
                    unitColumn = preview.mapping.unitColumn,
                    timeColumn = preview.mapping.timeColumn,
                    defaultUnit = preview.mapping.defaultUnit,
                    delimiter = preview.delimiter,
                    dateFormat = preview.dateFormat,
                    decimalFormat = preview.decimalFormat,
                    invalidRows = preview.invalidRows,
                    duplicateRows = preview.duplicateRows,
                    validOnly = preview.validOnly,
                    validOnlyAvailable = preview.validOnlyAvailable,
                    canImport = preview.canImport,
                    mergeDuplicatesSkipped = parsed.mergeDuplicatesSkipped,
                    replaceDuplicatesSkipped = parsed.replaceDuplicatesSkipped,
                ),
                csvValidOnly = preview.validOnly,
                csvImportErrorMessage = null,
                csvReplaceDialogVisible = false,
                csvImportConfirmed = false,
            )
        }
    }

    private fun resetCsvMappingState() {
        csvSource = null
        csvDelimiter = null
        csvColumnSelection = CsvColumnSelection()
        csvValueSelection = CsvValueParseSelection()
        csvValidOnly = false
        csvMappingConfirmed = false
        lastCsvParsed = null
    }

    private fun isCsvBusy(): Boolean {
        val status = _uiState.value.csvImportStatus
        return status == CsvImportUiStatus.Reading || status == CsvImportUiStatus.Importing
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
        const val BACKUP_EXPORTED_MESSAGE = "Backup exported"
    }
}

private fun BackupExportFailure.toUserMessage(): String = when (this) {
    BackupExportFailure.SnapshotFailed -> "Could not read local data for backup."
    BackupExportFailure.SerializationFailed -> "Could not create the backup file."
    BackupExportFailure.WriteFailed -> "Could not write the backup file."
}

private fun BackupPreviewFailure.toUserMessage(): String = when (this) {
    BackupPreviewFailure.FileTooLarge -> "This backup file is larger than 10 MiB."
    BackupPreviewFailure.WrongFormat -> "This file is not a GesundMe backup."
    BackupPreviewFailure.UnsupportedVersion -> "This backup version is not supported."
    BackupPreviewFailure.InvalidFields -> "This backup file contains invalid data."
    BackupPreviewFailure.Unreadable -> "Could not read the selected backup file."
}

private fun CsvFilePreviewFailure.toUserMessage(): String = when (this) {
    CsvFilePreviewFailure.FileTooLarge -> "This CSV file is larger than 10 MiB. Choose a smaller file."
    CsvFilePreviewFailure.Unreadable -> "Could not read the selected CSV file. Choose the file again."
}

private fun CsvImportFailure.toUserMessage(): String = when (this) {
    CsvImportFailure.FileTooLarge -> "This CSV file is larger than 10 MiB."
    CsvImportFailure.Unreadable -> "Could not read the selected CSV file."
    CsvImportFailure.InvalidFields -> "This CSV file could not be imported."
    CsvImportFailure.InvalidRows -> "Invalid rows must be resolved or imported with valid-only."
    CsvImportFailure.DatabaseFailed -> "Could not import the CSV file. Local data was not changed."
}

private fun CsvPreviewFileError.toUserMessage(): String = when (this) {
    CsvPreviewFileError.EmptyFile ->
        "This CSV file is empty. Choose a CSV with a header row and at least one measurement."
    CsvPreviewFileError.HeaderOnly ->
        "This CSV file has a header but no measurements. Add rows or choose another file."
    CsvPreviewFileError.MalformedUtf8 -> "This CSV file is not valid UTF-8. Save it as UTF-8 and try again."
    CsvPreviewFileError.MalformedQuoting -> "This CSV file has malformed quoting. Fix the quotes or choose another file."
    CsvPreviewFileError.MissingRequiredColumns ->
        "This CSV file is missing a date or weight column. Choose a file with date and weight columns, or pick the correct delimiter."
}

private fun CsvPreviewOutcome.toMappingUiState(
    selectedDelimiter: CsvDelimiter?,
    columnSelection: CsvColumnSelection,
    valueSelection: CsvValueParseSelection,
): CsvMappingUiState? = when (this) {
    is CsvPreviewOutcome.Failed -> null
    is CsvPreviewOutcome.NeedsDelimiterSelection -> CsvMappingUiState(
        columns = emptyList(),
        dateColumn = columnSelection.dateColumn,
        weightColumn = columnSelection.weightColumn,
        unitColumn = columnSelection.unitColumn,
        timeColumn = columnSelection.timeColumn,
        defaultUnit = columnSelection.defaultUnit,
        unitHint = null,
        unitRequired = false,
        delimiter = selectedDelimiter,
        delimiterCandidates = candidates,
        dateFormat = valueSelection.dateFormat,
        decimalFormat = valueSelection.decimalFormat,
        dateFormatRequired = false,
        decimalFormatRequired = false,
        dateFormatCandidates = emptyList(),
        decimalFormatCandidates = emptyList(),
        mappingConfirmed = false,
        canConfirmMapping = false,
    )
    is CsvPreviewOutcome.NeedsColumnSelection -> CsvMappingUiState(
        columns = columns,
        dateColumn = columnSelection.dateColumn,
        weightColumn = columnSelection.weightColumn,
        unitColumn = columnSelection.unitColumn,
        timeColumn = columnSelection.timeColumn,
        defaultUnit = columnSelection.defaultUnit,
        unitHint = suggestions.unitHint,
        unitRequired = columnSelection.unitColumn == null && columnSelection.defaultUnit == null,
        delimiter = selectedDelimiter,
        delimiterCandidates = emptyList(),
        dateFormat = valueSelection.dateFormat,
        decimalFormat = valueSelection.decimalFormat,
        dateFormatRequired = false,
        decimalFormatRequired = false,
        dateFormatCandidates = emptyList(),
        decimalFormatCandidates = emptyList(),
        mappingConfirmed = false,
        canConfirmMapping = false,
    )
    is CsvPreviewOutcome.NeedsUnitSelection -> CsvMappingUiState(
        columns = columns,
        dateColumn = mapping.dateColumn,
        weightColumn = mapping.weightColumn,
        unitColumn = mapping.unitColumn,
        timeColumn = mapping.timeColumn,
        defaultUnit = columnSelection.defaultUnit,
        unitHint = unitHint,
        unitRequired = true,
        delimiter = selectedDelimiter,
        delimiterCandidates = emptyList(),
        dateFormat = valueSelection.dateFormat,
        decimalFormat = valueSelection.decimalFormat,
        dateFormatRequired = false,
        decimalFormatRequired = false,
        dateFormatCandidates = emptyList(),
        decimalFormatCandidates = emptyList(),
        mappingConfirmed = false,
        canConfirmMapping = false,
    )
    is CsvPreviewOutcome.NeedsFormatSelection -> CsvMappingUiState(
        columns = columns,
        dateColumn = mapping.dateColumn,
        weightColumn = mapping.weightColumn,
        unitColumn = mapping.unitColumn,
        timeColumn = mapping.timeColumn,
        defaultUnit = mapping.defaultUnit,
        unitHint = null,
        unitRequired = false,
        delimiter = selectedDelimiter,
        delimiterCandidates = emptyList(),
        dateFormat = valueSelection.dateFormat,
        decimalFormat = valueSelection.decimalFormat,
        dateFormatRequired = dateFormatRequired,
        decimalFormatRequired = decimalFormatRequired,
        dateFormatCandidates = dateFormatCandidates,
        decimalFormatCandidates = decimalFormatCandidates,
        mappingConfirmed = false,
        canConfirmMapping = false,
    )
    is CsvPreviewOutcome.Ready -> CsvMappingUiState(
        columns = preview.columns,
        dateColumn = preview.mapping.dateColumn,
        weightColumn = preview.mapping.weightColumn,
        unitColumn = preview.mapping.unitColumn,
        timeColumn = preview.mapping.timeColumn,
        defaultUnit = preview.mapping.defaultUnit,
        unitHint = null,
        unitRequired = false,
        delimiter = preview.delimiter,
        delimiterCandidates = emptyList(),
        dateFormat = preview.dateFormat,
        decimalFormat = preview.decimalFormat,
        dateFormatRequired = false,
        decimalFormatRequired = false,
        dateFormatCandidates = emptyList(),
        decimalFormatCandidates = emptyList(),
        mappingConfirmed = false,
        canConfirmMapping = true,
    )
}

private fun BackupImportFailure.toUserMessage(): String = when (this) {
    BackupImportFailure.FileTooLarge -> "This backup file is larger than 10 MiB."
    BackupImportFailure.WrongFormat -> "This file is not a GesundMe backup."
    BackupImportFailure.UnsupportedVersion -> "This backup version is not supported."
    BackupImportFailure.InvalidFields -> "This backup file contains invalid data."
    BackupImportFailure.Unreadable -> "Could not read the selected backup file."
    BackupImportFailure.DatabaseFailed -> "Could not import the backup. Local data was not changed."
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
