package com.n0wa.gesundme.feature.settings

import androidx.lifecycle.ViewModelStore
import com.n0wa.gesundme.domain.backup.BackupExportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvColumnMapping
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvColumnSuggestions
import com.n0wa.gesundme.domain.backup.CsvDateFormat
import com.n0wa.gesundme.domain.backup.CsvDecimalFormat
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvImportFailure
import com.n0wa.gesundme.domain.backup.CsvImportOutcome
import com.n0wa.gesundme.domain.backup.CsvImportPreview
import com.n0wa.gesundme.domain.backup.CsvImportSummary
import com.n0wa.gesundme.domain.backup.CsvParsedMeasurement
import com.n0wa.gesundme.domain.backup.CsvPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection
import com.n0wa.gesundme.domain.backup.CsvValueRowError
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.repository.BackupExportRepository
import com.n0wa.gesundme.domain.repository.BackupImportRepository
import com.n0wa.gesundme.domain.repository.BackupPreviewRepository
import com.n0wa.gesundme.domain.repository.CsvImportRepository
import com.n0wa.gesundme.domain.repository.CsvPreviewRepository
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.UpdateUserSettingsUseCase
import com.n0wa.gesundme.testing.FakeReminderGateway
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.MainDispatcherRule
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsCsvImportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModelStore = ViewModelStore()
    private lateinit var csvPreviewRepository: FakeCsvPreviewRepository
    private lateinit var csvImportRepository: FakeCsvImportRepository
    private lateinit var viewModel: SettingsViewModel
    private val settingsRepository = FakeSettingsRepository(TestData.userSettings(heightCm = 170, privacyEnabled = true))

    @Before
    fun setUp() {
        csvPreviewRepository = FakeCsvPreviewRepository()
        csvImportRepository = FakeCsvImportRepository()
        viewModel = SettingsViewModel(
            getUserSettings = GetUserSettingsUseCase(settingsRepository),
            updateUserSettings = UpdateUserSettingsUseCase(settingsRepository),
            reminderGateway = FakeReminderGateway(),
            backupExportRepository = UnusedExportRepository,
            backupPreviewRepository = UnusedPreviewRepository,
            backupImportRepository = UnusedJsonImportRepository,
            csvPreviewRepository = csvPreviewRepository,
            csvImportRepository = csvImportRepository,
        )
        viewModelStore.put("settings", viewModel)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `opening csv preview does not start an import`() = runTest {
        openReadyPreview()

        assertTrue(csvImportRepository.imports.isEmpty())
        assertEquals(CsvImportUiStatus.PreviewReady, viewModel.uiState.value.csvImportStatus)
        assertEquals(TestData.userSettings(heightCm = 170, privacyEnabled = true), settingsRepository.snapshot())
    }

    @Test
    fun `merge import uses the selected mapping and keeps settings unchanged`() = runTest {
        openReadyPreview()

        viewModel.requestCsvImport()

        val call = csvImportRepository.imports.single()
        assertEquals("content://csv/ready.csv", call.source)
        assertEquals(ImportMode.Merge, call.mode)
        assertEquals(CsvWeightUnit.KG, call.columnSelection.defaultUnit)
        assertFalse(call.validOnly)
        assertEquals(CsvImportUiStatus.ImportComplete, viewModel.uiState.value.csvImportStatus)
        assertEquals(2, viewModel.uiState.value.csvImportSummary?.added)
        assertEquals(1, viewModel.uiState.value.csvImportSummary?.inputDuplicatesSkipped)
        assertEquals(1, viewModel.uiState.value.csvImportSummary?.existingDuplicatesSkipped)
        assertEquals(0, viewModel.uiState.value.csvImportSummary?.skippedInvalidRows)
        assertEquals(TestData.userSettings(heightCm = 170, privacyEnabled = true), settingsRepository.snapshot())
    }

    @Test
    fun `replace import cannot start until the confirmation dialog is accepted`() = runTest {
        openReadyPreview()
        viewModel.selectCsvImportMode(ImportMode.Replace)

        viewModel.requestCsvImport()

        assertTrue(csvImportRepository.imports.isEmpty())
        assertTrue(viewModel.uiState.value.csvReplaceDialogVisible)

        viewModel.confirmCsvReplace()

        assertEquals(ImportMode.Replace, csvImportRepository.imports.single().mode)
        assertEquals(CsvImportUiStatus.ImportComplete, viewModel.uiState.value.csvImportStatus)
        assertEquals(4, viewModel.uiState.value.csvImportSummary?.replacedDeleted)
    }

    @Test
    fun `invalid rows stay blocked until valid only is selected`() = runTest {
        csvPreviewRepository.nextOutcome = FakeCsvPreviewRepository.mixedOutcome(validOnly = false)
        viewModel.previewCsv("content://csv/mixed.csv")
        viewModel.selectCsvDefaultUnit(CsvWeightUnit.KG)
        viewModel.confirmCsvMapping()

        viewModel.requestCsvImport()
        assertTrue(csvImportRepository.imports.isEmpty())

        csvPreviewRepository.nextOutcome = FakeCsvPreviewRepository.mixedOutcome(validOnly = true)
        csvImportRepository.nextOutcome = CsvImportOutcome.Completed(
            CsvImportSummary(
                mode = ImportMode.Merge,
                added = 1,
                inputDuplicatesSkipped = 0,
                existingDuplicatesSkipped = 0,
                skippedInvalidRows = 1,
                replacedDeleted = 0,
            ),
        )
        viewModel.setCsvValidOnly(true)
        viewModel.requestCsvImport()

        assertTrue(csvImportRepository.imports.single().validOnly)
        assertEquals(1, viewModel.uiState.value.csvImportSummary?.skippedInvalidRows)
        assertEquals(CsvImportUiStatus.ImportComplete, viewModel.uiState.value.csvImportStatus)
    }

    @Test
    fun `import in progress ignores duplicate taps`() = runTest {
        csvImportRepository.hold = CompletableDeferred()
        openReadyPreview()

        viewModel.requestCsvImport()
        viewModel.requestCsvImport()

        assertEquals(CsvImportUiStatus.Importing, viewModel.uiState.value.csvImportStatus)
        assertEquals(1, csvImportRepository.imports.size)

        csvImportRepository.hold?.complete(Unit)
        assertEquals(CsvImportUiStatus.ImportComplete, viewModel.uiState.value.csvImportStatus)
    }

    @Test
    fun `database failure is shown as an import error`() = runTest {
        csvImportRepository.nextOutcome = CsvImportOutcome.Failed(CsvImportFailure.DatabaseFailed)
        openReadyPreview()

        viewModel.requestCsvImport()

        assertEquals(CsvImportUiStatus.Error, viewModel.uiState.value.csvImportStatus)
        assertEquals("Could not import the CSV file. Local data was not changed.", viewModel.uiState.value.csvImportErrorMessage)
    }

    private fun openReadyPreview() {
        csvPreviewRepository.nextOutcome = FakeCsvPreviewRepository.readyOutcome()
        viewModel.previewCsv("content://csv/ready.csv")
        viewModel.selectCsvDefaultUnit(CsvWeightUnit.KG)
        viewModel.confirmCsvMapping()
    }

    private object UnusedExportRepository : BackupExportRepository {
        override fun suggestedFileName(): String = "gesundme-backup-2026-06-15.json"

        override suspend fun export(destinationUri: String): BackupExportOutcome =
            BackupExportOutcome.Success(suggestedFileName = suggestedFileName(), entryCount = 0)
    }

    private object UnusedPreviewRepository : BackupPreviewRepository {
        override suspend fun preview(sourceUri: String): BackupPreviewOutcome = error("JSON preview is unused in CSV import tests")
    }

    private object UnusedJsonImportRepository : BackupImportRepository {
        override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome =
            error("JSON import is unused in CSV import tests")

        override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome =
            error("Settings retry is unused in CSV import tests")
    }

    private class FakeCsvImportRepository : CsvImportRepository {
        data class ImportCall(
            val source: String,
            val mode: ImportMode,
            val delimiter: CsvDelimiter?,
            val columnSelection: CsvColumnSelection,
            val valueSelection: CsvValueParseSelection,
            val validOnly: Boolean,
        )

        val imports = mutableListOf<ImportCall>()
        var hold: CompletableDeferred<Unit>? = null
        var nextOutcome: CsvImportOutcome = CsvImportOutcome.Completed(
            CsvImportSummary(
                mode = ImportMode.Merge,
                added = 2,
                inputDuplicatesSkipped = 1,
                existingDuplicatesSkipped = 1,
                skippedInvalidRows = 0,
                replacedDeleted = 0,
            ),
        )

        override suspend fun importCsv(
            sourceUri: String,
            mode: ImportMode,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvImportOutcome {
            imports += ImportCall(sourceUri, mode, delimiter, columnSelection, valueSelection, validOnly)
            hold?.await()
            return if (mode == ImportMode.Replace && nextOutcome is CsvImportOutcome.Completed) {
                CsvImportOutcome.Completed(
                    (nextOutcome as CsvImportOutcome.Completed).summary.copy(
                        mode = ImportMode.Replace,
                        replacedDeleted = 4,
                    ),
                )
            } else {
                nextOutcome
            }
        }
    }

    private class FakeCsvPreviewRepository : CsvPreviewRepository {
        var nextOutcome: CsvFilePreviewOutcome = CsvFilePreviewOutcome.Parsed(needsUnitOutcome())

        override suspend fun preview(
            sourceUri: String,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvFilePreviewOutcome = nextOutcome

        companion object {
            fun needsUnitOutcome(): CsvPreviewOutcome.NeedsUnitSelection = CsvPreviewOutcome.NeedsUnitSelection(
                mapping = CsvColumnMapping(0, 1, null, null, null),
                suggestions = CsvColumnSuggestions(
                    dateColumns = listOf(0),
                    weightColumns = listOf(1),
                    unitColumns = emptyList(),
                    timeColumns = emptyList(),
                    unitHint = null,
                ),
                unitHint = null,
                columns = listOf("date", "weight"),
            )

            fun readyOutcome(): CsvFilePreviewOutcome = CsvFilePreviewOutcome.Parsed(
                result = CsvPreviewOutcome.Ready(
                    CsvImportPreview(
                        delimiter = CsvDelimiter.COMMA,
                        dateFormat = CsvDateFormat.ISO,
                        decimalFormat = CsvDecimalFormat.DOT,
                        columns = listOf("date", "weight"),
                        mapping = CsvColumnMapping(0, 1, null, null, CsvWeightUnit.KG),
                        totalSourceRows = 3,
                        validCount = 2,
                        invalidCount = 0,
                        duplicateCount = 1,
                        earliestTimestampEpochMillis = 1_704_067_200_000L,
                        latestTimestampEpochMillis = 1_704_153_600_000L,
                        validRows = listOf(
                            CsvParsedMeasurement(2, 1_704_067_200_000L, 84.6),
                            CsvParsedMeasurement(4, 1_704_153_600_000L, 83.9),
                        ),
                        invalidRows = emptyList(),
                        duplicateRows = listOf(CsvParsedMeasurement(3, 1_704_067_200_000L, 84.6)),
                        validOnly = false,
                        validOnlyAvailable = false,
                        canImport = true,
                    ),
                ),
                mergeDuplicatesSkipped = 2,
                replaceDuplicatesSkipped = 1,
                existingEntryCount = 4,
            )

            fun mixedOutcome(validOnly: Boolean): CsvFilePreviewOutcome = CsvFilePreviewOutcome.Parsed(
                result = CsvPreviewOutcome.Ready(
                    CsvImportPreview(
                        delimiter = CsvDelimiter.COMMA,
                        dateFormat = CsvDateFormat.ISO,
                        decimalFormat = CsvDecimalFormat.DOT,
                        columns = listOf("date", "weight"),
                        mapping = CsvColumnMapping(0, 1, null, null, CsvWeightUnit.KG),
                        totalSourceRows = 2,
                        validCount = 1,
                        invalidCount = 1,
                        duplicateCount = 0,
                        earliestTimestampEpochMillis = 1_704_067_200_000L,
                        latestTimestampEpochMillis = 1_704_067_200_000L,
                        validRows = listOf(CsvParsedMeasurement(2, 1_704_067_200_000L, 84.6)),
                        invalidRows = listOf(CsvValueRowError(3, "Date could not be parsed.")),
                        duplicateRows = emptyList(),
                        validOnly = validOnly,
                        validOnlyAvailable = true,
                        canImport = validOnly,
                    ),
                ),
            )
        }
    }
}
