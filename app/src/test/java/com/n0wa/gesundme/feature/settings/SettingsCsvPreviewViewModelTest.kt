package com.n0wa.gesundme.feature.settings

import androidx.lifecycle.ViewModelStore
import com.n0wa.gesundme.domain.backup.BackupExportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvColumnMapping
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDateFormat
import com.n0wa.gesundme.domain.backup.CsvDecimalFormat
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsCsvPreviewViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModelStore = ViewModelStore()
    private lateinit var csvRepository: FakeCsvPreviewRepository
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        csvRepository = FakeCsvPreviewRepository()
        viewModel = SettingsViewModel(
            getUserSettings = GetUserSettingsUseCase(FakeSettingsRepository(TestData.userSettings())),
            updateUserSettings = UpdateUserSettingsUseCase(FakeSettingsRepository(TestData.userSettings())),
            reminderGateway = FakeReminderGateway(),
            backupExportRepository = UnusedExportRepository,
            backupPreviewRepository = UnusedPreviewRepository,
            backupImportRepository = UnusedImportRepository,
            csvPreviewRepository = csvRepository,
            csvImportRepository = CompletingCsvImportRepository,
        )
        viewModelStore.put("settings", viewModel)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `confirmed mapping shows preview with merge default and does not import`() = runTest {
        openReadyPreview()

        val state = viewModel.uiState.value
        assertEquals(CsvImportUiStatus.PreviewReady, state.csvImportStatus)
        assertEquals(ImportMode.Merge, state.csvImportMode)
        assertFalse(state.csvValidOnly)
        assertFalse(state.csvReplaceDialogVisible)
        assertFalse(state.csvImportConfirmed)
        assertEquals(2, state.csvPreview?.validCount)
        assertEquals(0, state.csvPreview?.invalidCount)
        assertEquals(1, state.csvPreview?.duplicateCount)
        assertEquals(1, state.csvPreview?.duplicatesSkipped(ImportMode.Merge))
        assertEquals(listOf("date", "weight"), state.csvPreview?.columns)
        assertTrue(state.csvPreview!!.canImport)
        assertEquals(0, csvRepository.importAttempts)
    }

    @Test
    fun `invalid rows block import until valid only is chosen`() = runTest {
        csvRepository.nextOutcome = FakeCsvPreviewRepository.mixedOutcome(validOnly = false)
        viewModel.previewCsv("content://csv/mixed.csv")
        viewModel.selectCsvDefaultUnit(CsvWeightUnit.KG)
        viewModel.confirmCsvMapping()

        assertEquals(CsvImportUiStatus.PreviewReady, viewModel.uiState.value.csvImportStatus)
        assertEquals(1, viewModel.uiState.value.csvPreview?.invalidCount)
        assertEquals(listOf(3), viewModel.uiState.value.csvPreview?.invalidRows?.map { it.sourceRowNumber })
        assertFalse(viewModel.uiState.value.csvPreview!!.canImport)
        viewModel.requestCsvImport()
        assertFalse(viewModel.uiState.value.csvImportConfirmed)

        csvRepository.nextOutcome = FakeCsvPreviewRepository.mixedOutcome(validOnly = true)
        viewModel.setCsvValidOnly(true)

        assertTrue(viewModel.uiState.value.csvValidOnly)
        assertTrue(viewModel.uiState.value.csvPreview!!.canImport)
        assertEquals(1, viewModel.uiState.value.csvPreview?.invalidCount)
        assertTrue(csvRepository.requests.last().validOnly)
    }

    @Test
    fun `all invalid rows keep import blocked even with valid only`() = runTest {
        csvRepository.nextOutcome = FakeCsvPreviewRepository.allInvalidOutcome()
        viewModel.previewCsv("content://csv/invalid.csv")
        viewModel.selectCsvDefaultUnit(CsvWeightUnit.KG)
        viewModel.confirmCsvMapping()
        viewModel.setCsvValidOnly(true)
        viewModel.requestCsvImport()

        assertFalse(viewModel.uiState.value.csvPreview!!.canImport)
        assertFalse(viewModel.uiState.value.csvPreview!!.validOnlyAvailable)
        assertFalse(viewModel.uiState.value.csvImportConfirmed)
    }

    @Test
    fun `replace import cannot proceed without confirmation dialog`() = runTest {
        openReadyPreview()
        viewModel.selectCsvImportMode(ImportMode.Replace)

        viewModel.requestCsvImport()

        assertTrue(viewModel.uiState.value.csvReplaceDialogVisible)
        assertFalse(viewModel.uiState.value.csvImportConfirmed)
        assertEquals(CsvImportUiStatus.PreviewReady, viewModel.uiState.value.csvImportStatus)

        viewModel.confirmCsvReplace()

        assertFalse(viewModel.uiState.value.csvReplaceDialogVisible)
        assertTrue(viewModel.uiState.value.csvImportConfirmed)
        assertEquals(CsvImportUiStatus.ImportComplete, viewModel.uiState.value.csvImportStatus)
    }

    @Test
    fun `cancelling replace confirmation leaves preview without confirming import`() = runTest {
        openReadyPreview()
        viewModel.selectCsvImportMode(ImportMode.Replace)
        viewModel.requestCsvImport()

        viewModel.dismissCsvReplaceDialog()

        assertFalse(viewModel.uiState.value.csvReplaceDialogVisible)
        assertFalse(viewModel.uiState.value.csvImportConfirmed)
        assertEquals(CsvImportUiStatus.PreviewReady, viewModel.uiState.value.csvImportStatus)
    }

    @Test
    fun `merge import starts only after preview confirmation`() = runTest {
        openReadyPreview()

        viewModel.requestCsvImport()

        assertTrue(viewModel.uiState.value.csvImportConfirmed)
        assertEquals(CsvImportUiStatus.ImportComplete, viewModel.uiState.value.csvImportStatus)
    }

    @Test
    fun `new file clears preview mapping and import choices`() = runTest {
        openReadyPreview()
        viewModel.selectCsvImportMode(ImportMode.Replace)
        viewModel.setCsvValidOnly(true)

        csvRepository.nextOutcome = CsvFilePreviewOutcome.Parsed(
            FakeCsvPreviewRepository.needsUnitOutcome(columns = listOf("datum", "gewicht")),
        )
        viewModel.onCsvImportPickerOpened()
        viewModel.previewCsv("content://csv/second.csv")

        val state = viewModel.uiState.value
        assertEquals(CsvImportUiStatus.Mapping, state.csvImportStatus)
        assertNull(state.csvPreview)
        assertEquals(ImportMode.Merge, state.csvImportMode)
        assertFalse(state.csvValidOnly)
        assertFalse(state.csvImportConfirmed)
        assertEquals(listOf("datum", "gewicht"), state.csvMapping?.columns)
    }

    @Test
    fun `view model does not persist the csv preview source uri`() {
        val fieldNames = SettingsViewModel::class.java.declaredFields.map { it.name.lowercase() }

        assertFalse(fieldNames.any { it.contains("uri") })
    }

    private fun openReadyPreview() {
        csvRepository.nextOutcome = FakeCsvPreviewRepository.readyOutcome()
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
        override suspend fun preview(sourceUri: String): BackupPreviewOutcome = error("JSON preview is unused in CSV preview tests")
    }

    private object UnusedImportRepository : BackupImportRepository {
        override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome =
            error("JSON import is unused in CSV preview tests")

        override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome =
            error("Settings retry is unused in CSV preview tests")
    }

    private object CompletingCsvImportRepository : CsvImportRepository {
        override suspend fun importCsv(
            sourceUri: String,
            mode: ImportMode,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvImportOutcome = CsvImportOutcome.Completed(
            CsvImportSummary(
                mode = mode,
                added = 2,
                inputDuplicatesSkipped = 1,
                existingDuplicatesSkipped = 0,
                skippedInvalidRows = 0,
                replacedDeleted = 0,
            ),
        )
    }

    private class FakeCsvPreviewRepository : CsvPreviewRepository {
        val requests = mutableListOf<PreviewCall>()
        var nextOutcome: CsvFilePreviewOutcome = CsvFilePreviewOutcome.Parsed(needsUnitOutcome())
        var importAttempts: Int = 0

        override suspend fun preview(
            sourceUri: String,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvFilePreviewOutcome {
            requests += PreviewCall(sourceUri, delimiter, columnSelection, valueSelection, validOnly)
            return nextOutcome
        }

        data class PreviewCall(
            val source: String,
            val delimiter: CsvDelimiter?,
            val columnSelection: CsvColumnSelection,
            val valueSelection: CsvValueParseSelection,
            val validOnly: Boolean,
        )

        companion object {
            fun needsUnitOutcome(columns: List<String> = listOf("date", "weight")): CsvPreviewOutcome.NeedsUnitSelection =
                CsvPreviewOutcome.NeedsUnitSelection(
                    mapping = CsvColumnMapping(0, 1, null, null, null),
                    suggestions = com.n0wa.gesundme.domain.backup.CsvColumnSuggestions(
                        dateColumns = listOf(0),
                        weightColumns = listOf(1),
                        unitColumns = emptyList(),
                        timeColumns = emptyList(),
                        unitHint = null,
                    ),
                    unitHint = null,
                    columns = columns,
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
                mergeDuplicatesSkipped = 1,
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

            fun allInvalidOutcome(): CsvFilePreviewOutcome = CsvFilePreviewOutcome.Parsed(
                result = CsvPreviewOutcome.Ready(
                    CsvImportPreview(
                        delimiter = CsvDelimiter.COMMA,
                        dateFormat = CsvDateFormat.ISO,
                        decimalFormat = CsvDecimalFormat.DOT,
                        columns = listOf("date", "weight"),
                        mapping = CsvColumnMapping(0, 1, null, null, CsvWeightUnit.KG),
                        totalSourceRows = 2,
                        validCount = 0,
                        invalidCount = 2,
                        duplicateCount = 0,
                        earliestTimestampEpochMillis = null,
                        latestTimestampEpochMillis = null,
                        validRows = emptyList(),
                        invalidRows = listOf(
                            CsvValueRowError(2, "Date could not be parsed."),
                            CsvValueRowError(3, "Weight must be greater than 0."),
                        ),
                        duplicateRows = emptyList(),
                        validOnly = true,
                        validOnlyAvailable = false,
                        canImport = false,
                    ),
                ),
            )
        }
    }
}
