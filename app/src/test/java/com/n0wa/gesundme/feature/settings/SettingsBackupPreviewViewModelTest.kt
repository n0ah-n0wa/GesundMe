package com.n0wa.gesundme.feature.settings

import androidx.lifecycle.ViewModelStore
import com.n0wa.gesundme.domain.backup.BackupExportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportSummary
import com.n0wa.gesundme.domain.backup.BackupPreviewFailure
import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome
import com.n0wa.gesundme.domain.backup.BackupRestorePreview
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvImportOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection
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
class SettingsBackupPreviewViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModelStore = ViewModelStore()
    private lateinit var previewRepository: FakeBackupPreviewRepository
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        previewRepository = FakeBackupPreviewRepository()
        viewModel = SettingsViewModel(
            getUserSettings = GetUserSettingsUseCase(FakeSettingsRepository(TestData.userSettings())),
            updateUserSettings = UpdateUserSettingsUseCase(FakeSettingsRepository(TestData.userSettings())),
            reminderGateway = FakeReminderGateway(),
            backupExportRepository = UnusedExportRepository,
            backupPreviewRepository = previewRepository,
            backupImportRepository = UnusedImportRepository,
            csvPreviewRepository = UnusedCsvPreviewRepository,
            csvImportRepository = UnusedCsvImportRepository,
        )
        viewModelStore.put("settings", viewModel)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `picker cancellation returns idle without preview`() = runTest {
        viewModel.onBackupRestorePickerOpened()
        viewModel.onBackupRestoreCancelled()

        val state = viewModel.uiState.value
        assertEquals(BackupRestoreUiStatus.Idle, state.backupRestoreStatus)
        assertNull(state.backupRestorePreview)
        assertNull(state.backupRestoreErrorMessage)
        assertTrue(previewRepository.previewedUris.isEmpty())
    }

    @Test
    fun `preview starts only after a source uri is provided`() = runTest {
        viewModel.onBackupRestorePickerOpened()

        assertTrue(previewRepository.previewedUris.isEmpty())
        assertEquals(BackupRestoreUiStatus.Selecting, viewModel.uiState.value.backupRestoreStatus)

        viewModel.previewBackup("content://backup/source.json")

        assertEquals(listOf("content://backup/source.json"), previewRepository.previewedUris)
        assertEquals(BackupRestoreUiStatus.PreviewReady, viewModel.uiState.value.backupRestoreStatus)
        assertEquals(2, viewModel.uiState.value.backupRestorePreview?.entryCount)
        assertFalse(viewModel.uiState.value.backupRestorePreview.toString().contains("84.6"))
        assertEquals(com.n0wa.gesundme.domain.backup.ImportMode.Merge, viewModel.uiState.value.backupRestoreMode)
        assertFalse(viewModel.uiState.value.backupRestoreSettings)
        assertFalse(viewModel.uiState.value.backupRestoreReplaceDialogVisible)
    }

    @Test
    fun `replace import cannot proceed without confirmation dialog`() = runTest {
        viewModel.previewBackup("content://backup/source.json")
        viewModel.selectBackupRestoreMode(com.n0wa.gesundme.domain.backup.ImportMode.Replace)

        viewModel.requestBackupRestoreImport()

        assertTrue(viewModel.uiState.value.backupRestoreReplaceDialogVisible)
        assertFalse(viewModel.uiState.value.backupRestoreImportConfirmed)
        assertEquals(BackupRestoreUiStatus.PreviewReady, viewModel.uiState.value.backupRestoreStatus)

        viewModel.confirmBackupRestoreReplace()

        assertFalse(viewModel.uiState.value.backupRestoreReplaceDialogVisible)
        assertTrue(viewModel.uiState.value.backupRestoreImportConfirmed)
        assertEquals(BackupRestoreUiStatus.ImportComplete, viewModel.uiState.value.backupRestoreStatus)
    }

    @Test
    fun `cancelling replace confirmation leaves preview without confirming import`() = runTest {
        viewModel.previewBackup("content://backup/source.json")
        viewModel.selectBackupRestoreMode(com.n0wa.gesundme.domain.backup.ImportMode.Replace)
        viewModel.requestBackupRestoreImport()

        viewModel.dismissBackupRestoreReplaceDialog()

        assertFalse(viewModel.uiState.value.backupRestoreReplaceDialogVisible)
        assertFalse(viewModel.uiState.value.backupRestoreImportConfirmed)
        assertEquals(BackupRestoreUiStatus.PreviewReady, viewModel.uiState.value.backupRestoreStatus)
    }

    @Test
    fun `settings restore stays off unless the user opts in`() = runTest {
        viewModel.previewBackup("content://backup/source.json")

        assertFalse(viewModel.uiState.value.backupRestoreSettings)
        viewModel.setBackupRestoreSettings(true)
        assertTrue(viewModel.uiState.value.backupRestoreSettings)
    }

    @Test
    fun `blocking preview failure is an error without preview`() = runTest {
        previewRepository.nextOutcome = BackupPreviewOutcome.Failed(BackupPreviewFailure.FileTooLarge)

        viewModel.previewBackup("content://backup/source.json")

        assertEquals(BackupRestoreUiStatus.Error, viewModel.uiState.value.backupRestoreStatus)
        assertNull(viewModel.uiState.value.backupRestorePreview)
        assertEquals("This backup file is larger than 10 MiB.", viewModel.uiState.value.backupRestoreErrorMessage)
    }

    @Test
    fun `view model does not persist the source uri`() {
        val fieldNames = SettingsViewModel::class.java.declaredFields.map { it.name.lowercase() }

        assertFalse(fieldNames.any { it.contains("uri") })
    }

    private object UnusedExportRepository : BackupExportRepository {
        override fun suggestedFileName(): String = "gesundme-backup-2026-06-15.json"

        override suspend fun export(destinationUri: String): BackupExportOutcome =
            BackupExportOutcome.Success(suggestedFileName = suggestedFileName(), entryCount = 0)
    }

    private object UnusedImportRepository : BackupImportRepository {
        override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome =
            BackupImportOutcome.Completed(
                BackupImportSummary(
                    mode = mode,
                    added = 2,
                    duplicatesSkipped = 0,
                    replacedDeleted = 0,
                    settingsRestoreAttempted = restoreSettings,
                    settingsRestored = restoreSettings,
                ),
            )

        override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome =
            error("Settings retry is unused in preview tests")
    }

    private object UnusedCsvPreviewRepository : CsvPreviewRepository {
        override suspend fun preview(
            sourceUri: String,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvFilePreviewOutcome = error("CSV preview is unused in preview tests")
    }

    private object UnusedCsvImportRepository : CsvImportRepository {
        override suspend fun importCsv(
            sourceUri: String,
            mode: ImportMode,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvImportOutcome = error("CSV import is unused in preview tests")
    }

    private class FakeBackupPreviewRepository : BackupPreviewRepository {
        val previewedUris = mutableListOf<String>()
        var nextOutcome: BackupPreviewOutcome = BackupPreviewOutcome.Ready(
            BackupRestorePreview(
                formatVersion = 1,
                createdAtEpochMillis = 1_704_067_200_000L,
                entryCount = 2,
                earliestTimestampEpochMillis = 1_704_067_200_000L,
                latestTimestampEpochMillis = 1_704_096_000_000L,
                settingsPresent = true,
                warningCount = 1,
                duplicateCount = 1,
            ),
        )

        override suspend fun preview(sourceUri: String): BackupPreviewOutcome {
            previewedUris += sourceUri
            return nextOutcome
        }
    }
}
