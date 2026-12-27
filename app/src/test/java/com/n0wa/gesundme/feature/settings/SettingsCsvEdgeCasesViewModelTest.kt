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
import com.n0wa.gesundme.domain.backup.CsvFilePreviewFailure
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvImportOutcome
import com.n0wa.gesundme.domain.backup.CsvImportPreview
import com.n0wa.gesundme.domain.backup.CsvImportSummary
import com.n0wa.gesundme.domain.backup.CsvParsedMeasurement
import com.n0wa.gesundme.domain.backup.CsvPreviewFileError
import com.n0wa.gesundme.domain.backup.CsvPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsCsvEdgeCasesViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModelStore = ViewModelStore()
    private lateinit var csvPreviewRepository: FakeCsvPreviewRepository
    private lateinit var csvImportRepository: FakeCsvImportRepository
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        csvPreviewRepository = FakeCsvPreviewRepository()
        csvImportRepository = FakeCsvImportRepository()
        viewModel = SettingsViewModel(
            getUserSettings = GetUserSettingsUseCase(FakeSettingsRepository(TestData.userSettings())),
            updateUserSettings = UpdateUserSettingsUseCase(FakeSettingsRepository(TestData.userSettings())),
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
    fun `empty csv shows an actionable error`() = runTest {
        csvPreviewRepository.nextOutcome = fileError(CsvPreviewFileError.EmptyFile)

        viewModel.previewCsv("content://csv/empty.csv")

        assertEquals(CsvImportUiStatus.Error, viewModel.uiState.value.csvImportStatus)
        assertEquals(
            "This CSV file is empty. Choose a CSV with a header row and at least one measurement.",
            viewModel.uiState.value.csvImportErrorMessage,
        )
        assertNull(viewModel.uiState.value.csvMapping)
        assertNull(viewModel.uiState.value.csvPreview)
        assertTrue(csvImportRepository.imports.isEmpty())
    }

    @Test
    fun `header only csv shows an actionable error`() = runTest {
        csvPreviewRepository.nextOutcome = fileError(CsvPreviewFileError.HeaderOnly)

        viewModel.previewCsv("content://csv/header-only.csv")

        assertEquals(CsvImportUiStatus.Error, viewModel.uiState.value.csvImportStatus)
        assertEquals(
            "This CSV file has a header but no measurements. Add rows or choose another file.",
            viewModel.uiState.value.csvImportErrorMessage,
        )
    }

    @Test
    fun `missing date or weight columns show an actionable error`() = runTest {
        csvPreviewRepository.nextOutcome = fileError(CsvPreviewFileError.MissingRequiredColumns)

        viewModel.previewCsv("content://csv/missing-headers.csv")

        assertEquals(CsvImportUiStatus.Error, viewModel.uiState.value.csvImportStatus)
        assertEquals(
            "This CSV file is missing a date or weight column. Choose a file with date and weight columns, or pick the correct delimiter.",
            viewModel.uiState.value.csvImportErrorMessage,
        )
    }

    @Test
    fun `unreadable csv including a provider mismatch shows an actionable error`() = runTest {
        csvPreviewRepository.nextOutcome = CsvFilePreviewOutcome.Failed(CsvFilePreviewFailure.Unreadable)

        viewModel.previewCsv("content://provider/not-csv")

        assertEquals(CsvImportUiStatus.Error, viewModel.uiState.value.csvImportStatus)
        assertEquals(
            "Could not read the selected CSV file. Choose the file again.",
            viewModel.uiState.value.csvImportErrorMessage,
        )
        assertTrue(csvImportRepository.imports.isEmpty())
    }

    @Test
    fun `too large csv asks the user to choose a smaller file`() = runTest {
        csvPreviewRepository.nextOutcome = CsvFilePreviewOutcome.Failed(CsvFilePreviewFailure.FileTooLarge)

        viewModel.previewCsv("content://csv/too-large.csv")

        assertEquals(
            "This CSV file is larger than 10 MiB. Choose a smaller file.",
            viewModel.uiState.value.csvImportErrorMessage,
        )
    }

    @Test
    fun `ambiguous delimiter keeps mapping open until the user chooses`() = runTest {
        csvPreviewRepository.nextOutcome = CsvFilePreviewOutcome.Parsed(
            CsvPreviewOutcome.NeedsDelimiterSelection(listOf(CsvDelimiter.COMMA, CsvDelimiter.SEMICOLON)),
        )

        viewModel.previewCsv("content://csv/ambiguous-delimiter.csv")

        val mapping = viewModel.uiState.value.csvMapping!!
        assertEquals(CsvImportUiStatus.Mapping, viewModel.uiState.value.csvImportStatus)
        assertEquals(listOf(CsvDelimiter.COMMA, CsvDelimiter.SEMICOLON), mapping.delimiterCandidates)
        assertFalse(mapping.canConfirmMapping)
        viewModel.confirmCsvMapping()
        assertFalse(viewModel.uiState.value.csvMapping!!.mappingConfirmed)
    }

    @Test
    fun `selecting a new file after an error clears preview mapping and errors`() = runTest {
        csvPreviewRepository.nextOutcome = fileError(CsvPreviewFileError.EmptyFile)
        viewModel.previewCsv("content://csv/empty.csv")
        assertEquals(CsvImportUiStatus.Error, viewModel.uiState.value.csvImportStatus)

        csvPreviewRepository.nextOutcome = CsvFilePreviewOutcome.Parsed(FakeCsvPreviewRepository.needsUnitOutcome())
        viewModel.onCsvImportPickerOpened()
        viewModel.previewCsv("content://csv/second.csv")

        val state = viewModel.uiState.value
        assertEquals(CsvImportUiStatus.Mapping, state.csvImportStatus)
        assertNull(state.csvImportErrorMessage)
        assertNull(state.csvPreview)
        assertNull(state.csvImportSummary)
        assertEquals(listOf("date", "weight"), state.csvMapping?.columns)
        assertFalse(state.csvImportConfirmed)
    }

    @Test
    fun `reading blocks a second preview and mapping changes`() = runTest {
        csvPreviewRepository.hold = CompletableDeferred()
        viewModel.previewCsv("content://csv/first.csv")

        assertEquals(CsvImportUiStatus.Reading, viewModel.uiState.value.csvImportStatus)
        viewModel.previewCsv("content://csv/second.csv")
        viewModel.selectCsvDefaultUnit(CsvWeightUnit.KG)
        viewModel.confirmCsvMapping()

        assertEquals(1, csvPreviewRepository.requests.size)
        assertEquals("content://csv/first.csv", csvPreviewRepository.requests.single().source)
        csvPreviewRepository.hold?.complete(Unit)
        assertEquals(CsvImportUiStatus.Mapping, viewModel.uiState.value.csvImportStatus)
        assertEquals(CsvColumnSelection(), csvPreviewRepository.requests.single().columnSelection)
    }

    @Test
    fun `importing blocks a new csv preview`() = runTest {
        csvImportRepository.hold = CompletableDeferred()
        csvPreviewRepository.nextOutcome = FakeCsvPreviewRepository.readyOutcome()
        viewModel.previewCsv("content://csv/ready.csv")
        viewModel.selectCsvDefaultUnit(CsvWeightUnit.KG)
        viewModel.confirmCsvMapping()
        viewModel.requestCsvImport()

        assertEquals(CsvImportUiStatus.Importing, viewModel.uiState.value.csvImportStatus)
        val previewRequests = csvPreviewRepository.requests.size
        viewModel.previewCsv("content://csv/other.csv")
        viewModel.onCsvImportPickerOpened()

        assertEquals(CsvImportUiStatus.Importing, viewModel.uiState.value.csvImportStatus)
        assertEquals(previewRequests, csvPreviewRepository.requests.size)
        assertEquals(1, csvImportRepository.imports.size)
        csvImportRepository.hold?.complete(Unit)
        assertEquals(CsvImportUiStatus.ImportComplete, viewModel.uiState.value.csvImportStatus)
    }

    private fun fileError(error: CsvPreviewFileError): CsvFilePreviewOutcome = CsvFilePreviewOutcome.Parsed(
        CsvPreviewOutcome.Failed(error),
    )

    private object UnusedExportRepository : BackupExportRepository {
        override fun suggestedFileName(): String = "gesundme-backup-2026-06-15.json"

        override suspend fun export(destinationUri: String): BackupExportOutcome =
            BackupExportOutcome.Success(suggestedFileName = suggestedFileName(), entryCount = 0)
    }

    private object UnusedPreviewRepository : BackupPreviewRepository {
        override suspend fun preview(sourceUri: String): BackupPreviewOutcome = error("JSON preview is unused in CSV edge tests")
    }

    private object UnusedJsonImportRepository : BackupImportRepository {
        override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome =
            error("JSON import is unused in CSV edge tests")

        override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome =
            error("Settings retry is unused in CSV edge tests")
    }

    private class FakeCsvImportRepository : CsvImportRepository {
        val imports = mutableListOf<String>()
        var hold: CompletableDeferred<Unit>? = null

        override suspend fun importCsv(
            sourceUri: String,
            mode: ImportMode,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvImportOutcome {
            imports += sourceUri
            hold?.await()
            return CsvImportOutcome.Completed(
                CsvImportSummary(
                    mode = mode,
                    added = 1,
                    inputDuplicatesSkipped = 0,
                    existingDuplicatesSkipped = 0,
                    skippedInvalidRows = 0,
                    replacedDeleted = 0,
                ),
            )
        }
    }

    private class FakeCsvPreviewRepository : CsvPreviewRepository {
        val requests = mutableListOf<PreviewCall>()
        var nextOutcome: CsvFilePreviewOutcome = CsvFilePreviewOutcome.Parsed(needsUnitOutcome())
        var hold: CompletableDeferred<Unit>? = null

        override suspend fun preview(
            sourceUri: String,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvFilePreviewOutcome {
            requests += PreviewCall(sourceUri, delimiter, columnSelection, valueSelection, validOnly)
            hold?.await()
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
                        totalSourceRows = 1,
                        validCount = 1,
                        invalidCount = 0,
                        duplicateCount = 0,
                        earliestTimestampEpochMillis = 1_704_067_200_000L,
                        latestTimestampEpochMillis = 1_704_067_200_000L,
                        validRows = listOf(CsvParsedMeasurement(2, 1_704_067_200_000L, 84.6)),
                        invalidRows = emptyList(),
                        duplicateRows = emptyList(),
                        validOnly = false,
                        validOnlyAvailable = false,
                        canImport = true,
                    ),
                ),
            )
        }
    }
}
