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
class SettingsCsvMappingViewModelTest {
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
            csvImportRepository = UnusedCsvImportRepository,
        )
        viewModelStore.put("settings", viewModel)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `picker cancellation returns idle without mapping or error`() = runTest {
        viewModel.onCsvImportPickerOpened()
        viewModel.onCsvImportCancelled()

        val state = viewModel.uiState.value
        assertEquals(CsvImportUiStatus.Idle, state.csvImportStatus)
        assertNull(state.csvMapping)
        assertNull(state.csvImportErrorMessage)
        assertTrue(csvRepository.requests.isEmpty())
    }

    @Test
    fun `selected csv shows suggested mapping without importing`() = runTest {
        viewModel.previewCsv("content://csv/first.csv")

        val mapping = viewModel.uiState.value.csvMapping
        assertEquals(CsvImportUiStatus.Mapping, viewModel.uiState.value.csvImportStatus)
        assertEquals(listOf("date", "weight"), mapping?.columns)
        assertEquals(0, mapping?.dateColumn)
        assertEquals(1, mapping?.weightColumn)
        assertFalse(mapping!!.canConfirmMapping)
        assertFalse(mapping.mappingConfirmed)
        assertEquals(1, csvRepository.requests.size)
    }

    @Test
    fun `missing unit blocks confirmation until kg or lb is chosen`() = runTest {
        viewModel.previewCsv("content://csv/first.csv")
        viewModel.confirmCsvMapping()

        assertFalse(viewModel.uiState.value.csvMapping!!.mappingConfirmed)
        assertFalse(viewModel.uiState.value.csvMapping!!.canConfirmMapping)

        csvRepository.nextOutcome = FakeCsvPreviewRepository.readyOutcome()
        viewModel.selectCsvDefaultUnit(CsvWeightUnit.KG)

        assertEquals(CsvWeightUnit.KG, viewModel.uiState.value.csvMapping?.defaultUnit)
        assertTrue(viewModel.uiState.value.csvMapping!!.canConfirmMapping)

        viewModel.confirmCsvMapping()
        assertTrue(viewModel.uiState.value.csvMapping!!.mappingConfirmed)
        assertEquals(CsvImportUiStatus.PreviewReady, viewModel.uiState.value.csvImportStatus)
        assertEquals(1, viewModel.uiState.value.csvPreview?.validCount)
    }

    @Test
    fun `required date and weight columns cannot be skipped`() = runTest {
        csvRepository.nextOutcome = CsvFilePreviewOutcome.Parsed(
            CsvPreviewOutcome.NeedsColumnSelection(
                suggestions = CsvColumnSuggestions(
                    dateColumns = listOf(0, 1),
                    weightColumns = listOf(2, 3),
                    unitColumns = emptyList(),
                    timeColumns = emptyList(),
                    unitHint = null,
                ),
                columns = listOf("date", "measurement_date", "weight", "gewicht"),
            ),
        )

        viewModel.previewCsv("content://csv/ambiguous.csv")
        viewModel.confirmCsvMapping()

        val mapping = viewModel.uiState.value.csvMapping!!
        assertNull(mapping.dateColumn)
        assertNull(mapping.weightColumn)
        assertFalse(mapping.canConfirmMapping)
        assertFalse(mapping.mappingConfirmed)
    }

    @Test
    fun `ambiguous date and decimal formats show selectors before confirmation`() = runTest {
        csvRepository.nextOutcome = CsvFilePreviewOutcome.Parsed(
            CsvPreviewOutcome.NeedsFormatSelection(
                dateFormatRequired = true,
                decimalFormatRequired = true,
                dateFormatCandidates = listOf(CsvDateFormat.US, CsvDateFormat.DAY_MONTH),
                decimalFormatCandidates = listOf(CsvDecimalFormat.DOT, CsvDecimalFormat.COMMA),
                columns = listOf("date", "weight"),
                mapping = CsvColumnMapping(0, 1, null, null, CsvWeightUnit.KG),
            ),
        )

        viewModel.previewCsv("content://csv/ambiguous-format.csv")

        val mapping = viewModel.uiState.value.csvMapping!!
        assertTrue(mapping.dateFormatRequired)
        assertTrue(mapping.decimalFormatRequired)
        assertEquals(listOf(CsvDateFormat.US, CsvDateFormat.DAY_MONTH), mapping.dateFormatCandidates)
        assertEquals(listOf(CsvDecimalFormat.DOT, CsvDecimalFormat.COMMA), mapping.decimalFormatCandidates)
        assertFalse(mapping.canConfirmMapping)
    }

    @Test
    fun `new file does not reuse mapping from the previous csv`() = runTest {
        csvRepository.nextOutcome = FakeCsvPreviewRepository.readyOutcome()
        viewModel.previewCsv("content://csv/first.csv")
        viewModel.selectCsvDefaultUnit(CsvWeightUnit.LB)
        viewModel.confirmCsvMapping()
        assertTrue(viewModel.uiState.value.csvMapping!!.mappingConfirmed)

        csvRepository.nextOutcome = CsvFilePreviewOutcome.Parsed(
            FakeCsvPreviewRepository.needsUnitOutcome(columns = listOf("datum", "gewicht")),
        )
        viewModel.onCsvImportPickerOpened()
        viewModel.previewCsv("content://csv/second.csv")

        val mapping = viewModel.uiState.value.csvMapping!!
        assertEquals(listOf("datum", "gewicht"), mapping.columns)
        assertNull(mapping.defaultUnit)
        assertFalse(mapping.mappingConfirmed)
        assertFalse(mapping.canConfirmMapping)
        assertEquals("content://csv/second.csv", csvRepository.requests.last().source)
        assertEquals(CsvColumnSelection(), csvRepository.requests.last().columnSelection)
        assertEquals(CsvValueParseSelection(), csvRepository.requests.last().valueSelection)
    }

    @Test
    fun `oversized csv is an error without mapping`() = runTest {
        csvRepository.nextOutcome = CsvFilePreviewOutcome.Failed(CsvFilePreviewFailure.FileTooLarge)

        viewModel.previewCsv("content://csv/too-large.csv")

        assertEquals(CsvImportUiStatus.Error, viewModel.uiState.value.csvImportStatus)
        assertNull(viewModel.uiState.value.csvMapping)
        assertEquals(
            "This CSV file is larger than 10 MiB. Choose a smaller file.",
            viewModel.uiState.value.csvImportErrorMessage,
        )
    }

    @Test
    fun `view model does not persist the csv source uri`() {
        val fieldNames = SettingsViewModel::class.java.declaredFields.map { it.name.lowercase() }

        assertFalse(fieldNames.any { it.contains("uri") })
    }

    private object UnusedExportRepository : BackupExportRepository {
        override fun suggestedFileName(): String = "gesundme-backup-2026-06-15.json"

        override suspend fun export(destinationUri: String): BackupExportOutcome =
            BackupExportOutcome.Success(suggestedFileName = suggestedFileName(), entryCount = 0)
    }

    private object UnusedPreviewRepository : BackupPreviewRepository {
        override suspend fun preview(sourceUri: String): BackupPreviewOutcome = error("JSON preview is unused in CSV mapping tests")
    }

    private object UnusedImportRepository : BackupImportRepository {
        override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome =
            error("JSON import is unused in CSV mapping tests")

        override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome =
            error("Settings retry is unused in CSV mapping tests")
    }

    private object UnusedCsvImportRepository : CsvImportRepository {
        override suspend fun importCsv(
            sourceUri: String,
            mode: ImportMode,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvImportOutcome = error("CSV import is unused in CSV mapping tests")
    }

    private class FakeCsvPreviewRepository : CsvPreviewRepository {
        val requests = mutableListOf<PreviewCall>()
        var nextOutcome: CsvFilePreviewOutcome = CsvFilePreviewOutcome.Parsed(needsUnitOutcome())

        override suspend fun preview(
            sourceUri: String,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvFilePreviewOutcome {
            requests += PreviewCall(sourceUri, delimiter, columnSelection, valueSelection)
            return nextOutcome
        }

        data class PreviewCall(
            val source: String,
            val delimiter: CsvDelimiter?,
            val columnSelection: CsvColumnSelection,
            val valueSelection: CsvValueParseSelection,
        )

        companion object {
            fun needsUnitOutcome(columns: List<String> = listOf("date", "weight")): CsvPreviewOutcome.NeedsUnitSelection =
                CsvPreviewOutcome.NeedsUnitSelection(
                    mapping = CsvColumnMapping(0, 1, null, null, null),
                    suggestions = CsvColumnSuggestions(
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
                CsvPreviewOutcome.Ready(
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
                        validRows = emptyList(),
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
