package com.n0wa.gesundme.feature.settings

import androidx.lifecycle.ViewModelStore
import com.n0wa.gesundme.domain.backup.BackupExportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportFailure
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportSummary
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
class SettingsBackupImportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModelStore = ViewModelStore()
    private lateinit var previewRepository: FakeBackupPreviewRepository
    private lateinit var importRepository: FakeBackupImportRepository
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        previewRepository = FakeBackupPreviewRepository()
        importRepository = FakeBackupImportRepository()
        viewModel = SettingsViewModel(
            getUserSettings = GetUserSettingsUseCase(FakeSettingsRepository(TestData.userSettings())),
            updateUserSettings = UpdateUserSettingsUseCase(FakeSettingsRepository(TestData.userSettings())),
            reminderGateway = FakeReminderGateway(),
            backupExportRepository = UnusedExportRepository,
            backupPreviewRepository = previewRepository,
            backupImportRepository = importRepository,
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
    fun `opening preview does not start an import`() = runTest {
        viewModel.previewBackup("content://backup/source.json")

        assertTrue(importRepository.imports.isEmpty())
        assertEquals(BackupRestoreUiStatus.PreviewReady, viewModel.uiState.value.backupRestoreStatus)
    }

    @Test
    fun `merge import uses the selected mode and keeps settings restore off`() = runTest {
        viewModel.previewBackup("content://backup/source.json")

        viewModel.requestBackupRestoreImport()

        assertEquals(
            listOf(FakeBackupImportRepository.ImportCall("content://backup/source.json", ImportMode.Merge, false)),
            importRepository.imports,
        )
        assertEquals(BackupRestoreUiStatus.ImportComplete, viewModel.uiState.value.backupRestoreStatus)
        assertEquals(2, viewModel.uiState.value.backupRestoreSummary?.added)
        assertEquals(1, viewModel.uiState.value.backupRestoreSummary?.duplicatesSkipped)
        assertEquals(0, viewModel.uiState.value.backupRestoreSummary?.replacedDeleted)
        assertFalse(viewModel.uiState.value.backupRestoreSummary?.settingsRestored == true)
    }

    @Test
    fun `replace import cannot start until the confirmation dialog is accepted`() = runTest {
        viewModel.previewBackup("content://backup/source.json")
        viewModel.selectBackupRestoreMode(ImportMode.Replace)

        viewModel.requestBackupRestoreImport()

        assertTrue(importRepository.imports.isEmpty())
        assertTrue(viewModel.uiState.value.backupRestoreReplaceDialogVisible)

        viewModel.confirmBackupRestoreReplace()

        assertEquals(
            listOf(FakeBackupImportRepository.ImportCall("content://backup/source.json", ImportMode.Replace, false)),
            importRepository.imports,
        )
        assertEquals(BackupRestoreUiStatus.ImportComplete, viewModel.uiState.value.backupRestoreStatus)
    }

    @Test
    fun `settings restore is passed through when the user opts in`() = runTest {
        viewModel.previewBackup("content://backup/source.json")
        viewModel.setBackupRestoreSettings(true)

        viewModel.requestBackupRestoreImport()

        assertEquals(true, importRepository.imports.single().restoreSettings)
        assertTrue(viewModel.uiState.value.backupRestoreSummary?.settingsRestored == true)
    }

    @Test
    fun `import in progress ignores duplicate taps`() = runTest {
        importRepository.hold = CompletableDeferred()
        viewModel.previewBackup("content://backup/source.json")

        viewModel.requestBackupRestoreImport()
        viewModel.requestBackupRestoreImport()

        assertEquals(BackupRestoreUiStatus.Importing, viewModel.uiState.value.backupRestoreStatus)
        assertEquals(1, importRepository.imports.size)

        importRepository.hold?.complete(Unit)
        assertEquals(BackupRestoreUiStatus.ImportComplete, viewModel.uiState.value.backupRestoreStatus)
    }

    @Test
    fun `partial settings failure is shown without claiming full success`() = runTest {
        importRepository.nextOutcome = BackupImportOutcome.PartialSettingsFailure(
            summary = importSummary(settingsRestoreAttempted = true, settingsRestored = false),
            message = "Weight history was imported, but settings were not restored.",
        )
        viewModel.previewBackup("content://backup/source.json")
        viewModel.setBackupRestoreSettings(true)

        viewModel.requestBackupRestoreImport()

        assertEquals(BackupRestoreUiStatus.PartialSettingsFailure, viewModel.uiState.value.backupRestoreStatus)
        assertEquals(
            "Weight history was imported, but settings were not restored.",
            viewModel.uiState.value.backupRestoreErrorMessage,
        )
        assertEquals(2, viewModel.uiState.value.backupRestoreSummary?.added)
        assertFalse(viewModel.uiState.value.backupRestoreSummary?.settingsRestored == true)
    }

    @Test
    fun `database failure is shown as an import error`() = runTest {
        importRepository.nextOutcome = BackupImportOutcome.Failed(BackupImportFailure.DatabaseFailed)
        viewModel.previewBackup("content://backup/source.json")

        viewModel.requestBackupRestoreImport()

        assertEquals(BackupRestoreUiStatus.Error, viewModel.uiState.value.backupRestoreStatus)
        assertEquals("Could not import the backup. Local data was not changed.", viewModel.uiState.value.backupRestoreErrorMessage)
    }

    @Test
    fun `settings retry restores settings without another measurement import`() = runTest {
        importRepository.nextOutcome = BackupImportOutcome.PartialSettingsFailure(
            summary = importSummary(settingsRestoreAttempted = true, settingsRestored = false),
            message = "Weight history was imported, but settings were not restored.",
        )
        viewModel.previewBackup("content://backup/source.json")
        viewModel.setBackupRestoreSettings(true)
        viewModel.requestBackupRestoreImport()
        importRepository.nextRetryOutcome = BackupImportOutcome.Completed(
            importSummary(settingsRestoreAttempted = true, settingsRestored = true),
        )

        viewModel.retryBackupSettingsRestore()

        assertEquals(listOf("content://backup/source.json"), importRepository.settingsRetries)
        assertEquals(1, importRepository.imports.size)
        assertEquals(BackupRestoreUiStatus.ImportComplete, viewModel.uiState.value.backupRestoreStatus)
        assertTrue(viewModel.uiState.value.backupRestoreSummary?.settingsRestored == true)
    }

    @Test
    fun `partial replace settings failure does not re-run destructive import`() = runTest {
        importRepository.nextOutcome = BackupImportOutcome.PartialSettingsFailure(
            summary = BackupImportSummary(
                mode = ImportMode.Replace,
                added = 2,
                duplicatesSkipped = 0,
                replacedDeleted = 3,
                settingsRestoreAttempted = true,
                settingsRestored = false,
            ),
            message = "Weight history was imported, but settings were not restored.",
        )
        viewModel.previewBackup("content://backup/source.json")
        viewModel.selectBackupRestoreMode(ImportMode.Replace)
        viewModel.setBackupRestoreSettings(true)
        viewModel.requestBackupRestoreImport()
        viewModel.confirmBackupRestoreReplace()

        assertEquals(BackupRestoreUiStatus.PartialSettingsFailure, viewModel.uiState.value.backupRestoreStatus)
        assertEquals(ImportMode.Replace, viewModel.uiState.value.backupRestoreSummary?.mode)
        assertEquals(3, viewModel.uiState.value.backupRestoreSummary?.replacedDeleted)
        assertEquals(null, viewModel.uiState.value.backupRestorePreview)
        assertFalse(viewModel.uiState.value.backupRestoreReplaceDialogVisible)
        assertEquals(
            "Weight history was imported, but settings were not restored.",
            viewModel.uiState.value.backupRestoreErrorMessage,
        )

        viewModel.requestBackupRestoreImport()
        viewModel.confirmBackupRestoreReplace()
        viewModel.selectBackupRestoreMode(ImportMode.Replace)

        assertEquals(1, importRepository.imports.size)
        assertEquals(ImportMode.Replace, importRepository.imports.single().mode)
        assertEquals(BackupRestoreUiStatus.PartialSettingsFailure, viewModel.uiState.value.backupRestoreStatus)
    }

    private fun importSummary(settingsRestoreAttempted: Boolean = false, settingsRestored: Boolean = false): BackupImportSummary =
        BackupImportSummary(
            mode = ImportMode.Merge,
            added = 2,
            duplicatesSkipped = 1,
            replacedDeleted = 0,
            settingsRestoreAttempted = settingsRestoreAttempted,
            settingsRestored = settingsRestored,
        )

    private object UnusedExportRepository : BackupExportRepository {
        override fun suggestedFileName(): String = "gesundme-backup-2026-06-15.json"

        override suspend fun export(destinationUri: String): BackupExportOutcome =
            BackupExportOutcome.Success(suggestedFileName = suggestedFileName(), entryCount = 0)
    }

    private class FakeBackupPreviewRepository : BackupPreviewRepository {
        override suspend fun preview(sourceUri: String): BackupPreviewOutcome = BackupPreviewOutcome.Ready(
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
    }

    private class FakeBackupImportRepository : BackupImportRepository {
        data class ImportCall(val sourceUri: String, val mode: ImportMode, val restoreSettings: Boolean)

        val imports = mutableListOf<ImportCall>()
        val settingsRetries = mutableListOf<String>()
        var hold: CompletableDeferred<Unit>? = null
        var nextOutcome: BackupImportOutcome = BackupImportOutcome.Completed(
            BackupImportSummary(
                mode = ImportMode.Merge,
                added = 2,
                duplicatesSkipped = 1,
                replacedDeleted = 0,
                settingsRestoreAttempted = false,
                settingsRestored = false,
            ),
        )
        var nextRetryOutcome: BackupImportOutcome = nextOutcome

        override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome {
            imports += ImportCall(sourceUri, mode, restoreSettings)
            hold?.await()
            return if (restoreSettings && nextOutcome is BackupImportOutcome.Completed) {
                BackupImportOutcome.Completed(
                    (nextOutcome as BackupImportOutcome.Completed).summary.copy(
                        settingsRestoreAttempted = true,
                        settingsRestored = true,
                    ),
                )
            } else {
                nextOutcome
            }
        }

        override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome {
            settingsRetries += sourceUri
            return nextRetryOutcome
        }
    }

    private object UnusedCsvPreviewRepository : CsvPreviewRepository {
        override suspend fun preview(
            sourceUri: String,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvFilePreviewOutcome = error("CSV preview is unused in import tests")
    }

    private object UnusedCsvImportRepository : CsvImportRepository {
        override suspend fun importCsv(
            sourceUri: String,
            mode: ImportMode,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvImportOutcome = error("CSV import is unused in import tests")
    }
}
