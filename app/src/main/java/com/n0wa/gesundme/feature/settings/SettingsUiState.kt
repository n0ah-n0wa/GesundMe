package com.n0wa.gesundme.feature.settings

import com.n0wa.gesundme.domain.backup.BackupImportSummary
import com.n0wa.gesundme.domain.backup.BackupRestorePreview
import com.n0wa.gesundme.domain.backup.CsvDateFormat
import com.n0wa.gesundme.domain.backup.CsvDecimalFormat
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvImportSummary
import com.n0wa.gesundme.domain.backup.CsvParsedMeasurement
import com.n0wa.gesundme.domain.backup.CsvValueRowError
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.WeightUnit

data class SettingsUiState(
    val isLoading: Boolean = false,
    val measurementSystem: MeasurementSystem = MeasurementSystem.METRIC,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val heightCm: Int = 170,
    val heightInput: String = "170",
    val heightFeetInput: String = "5",
    val heightInchesInput: String = "6.9",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val remindersUnavailable: Boolean = false,
    val reminderStatusMessage: String? = null,
    val privacyEnabled: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isSaveEnabled: Boolean = true,
    val backupExportStatus: BackupExportUiStatus = BackupExportUiStatus.Idle,
    val backupExportSuccessMessage: String? = null,
    val backupExportErrorMessage: String? = null,
    val backupRestoreStatus: BackupRestoreUiStatus = BackupRestoreUiStatus.Idle,
    val backupRestorePreview: BackupRestorePreview? = null,
    val backupRestoreErrorMessage: String? = null,
    val backupRestoreMode: ImportMode = ImportMode.Merge,
    val backupRestoreSettings: Boolean = false,
    val backupRestoreReplaceDialogVisible: Boolean = false,
    val backupRestoreImportConfirmed: Boolean = false,
    val backupRestoreSummary: BackupImportSummary? = null,
    val csvImportStatus: CsvImportUiStatus = CsvImportUiStatus.Idle,
    val csvMapping: CsvMappingUiState? = null,
    val csvPreview: CsvPreviewUiState? = null,
    val csvImportErrorMessage: String? = null,
    val csvImportMode: ImportMode = ImportMode.Merge,
    val csvValidOnly: Boolean = false,
    val csvReplaceDialogVisible: Boolean = false,
    val csvImportConfirmed: Boolean = false,
    val csvImportSummary: CsvImportSummary? = null,
)

data class CsvMappingUiState(
    val columns: List<String>,
    val dateColumn: Int?,
    val weightColumn: Int?,
    val unitColumn: Int?,
    val timeColumn: Int?,
    val defaultUnit: CsvWeightUnit?,
    val unitHint: CsvWeightUnit?,
    val unitRequired: Boolean,
    val delimiter: CsvDelimiter?,
    val delimiterCandidates: List<CsvDelimiter>,
    val dateFormat: CsvDateFormat?,
    val decimalFormat: CsvDecimalFormat?,
    val dateFormatRequired: Boolean,
    val decimalFormatRequired: Boolean,
    val dateFormatCandidates: List<CsvDateFormat>,
    val decimalFormatCandidates: List<CsvDecimalFormat>,
    val mappingConfirmed: Boolean,
    val canConfirmMapping: Boolean,
)

data class CsvPreviewUiState(
    val totalSourceRows: Int,
    val validCount: Int,
    val invalidCount: Int,
    val duplicateCount: Int,
    val earliestTimestampEpochMillis: Long?,
    val latestTimestampEpochMillis: Long?,
    val columns: List<String>,
    val dateColumn: Int,
    val weightColumn: Int,
    val unitColumn: Int?,
    val timeColumn: Int?,
    val defaultUnit: CsvWeightUnit?,
    val delimiter: CsvDelimiter,
    val dateFormat: CsvDateFormat?,
    val decimalFormat: CsvDecimalFormat?,
    val invalidRows: List<CsvValueRowError>,
    val duplicateRows: List<CsvParsedMeasurement>,
    val validOnly: Boolean,
    val validOnlyAvailable: Boolean,
    val canImport: Boolean,
    val mergeDuplicatesSkipped: Int,
    val replaceDuplicatesSkipped: Int,
) {
    fun duplicatesSkipped(mode: ImportMode): Int = when (mode) {
        ImportMode.Merge -> mergeDuplicatesSkipped
        ImportMode.Replace -> replaceDuplicatesSkipped
    }
}

enum class BackupExportUiStatus {
    Idle,
    Selecting,
    Exporting,
    Success,
    Error,
}

enum class BackupRestoreUiStatus {
    Idle,
    Selecting,
    Reading,
    PreviewReady,
    Importing,
    ImportComplete,
    PartialSettingsFailure,
    Error,
}

enum class CsvImportUiStatus {
    Idle,
    Selecting,
    Reading,
    Mapping,
    PreviewReady,
    Importing,
    ImportComplete,
    Error,
}
