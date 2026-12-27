package com.n0wa.gesundme.feature.settings

import androidx.lifecycle.ViewModelStore
import com.n0wa.gesundme.domain.backup.BackupExportFailure
import com.n0wa.gesundme.domain.backup.BackupExportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome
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
class SettingsBackupExportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModelStore = ViewModelStore()
    private lateinit var exportRepository: FakeBackupExportRepository
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        val settingsRepository = FakeSettingsRepository(TestData.userSettings())
        exportRepository = FakeBackupExportRepository()
        viewModel = SettingsViewModel(
            getUserSettings = GetUserSettingsUseCase(settingsRepository),
            updateUserSettings = UpdateUserSettingsUseCase(settingsRepository),
            reminderGateway = FakeReminderGateway(),
            backupExportRepository = exportRepository,
            backupPreviewRepository = UnusedPreviewRepository,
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
    fun `picker cancellation returns idle without success`() = runTest {
        viewModel.onBackupExportPickerOpened()
        viewModel.onBackupExportCancelled()

        val state = viewModel.uiState.value
        assertEquals(BackupExportUiStatus.Idle, state.backupExportStatus)
        assertNull(state.backupExportSuccessMessage)
        assertNull(state.backupExportErrorMessage)
        assertTrue(exportRepository.exportedUris.isEmpty())
    }

    @Test
    fun `export starts only after a destination uri is provided`() = runTest {
        viewModel.onBackupExportPickerOpened()

        assertTrue(exportRepository.exportedUris.isEmpty())
        assertEquals(BackupExportUiStatus.Selecting, viewModel.uiState.value.backupExportStatus)

        viewModel.exportBackup("content://backup/destination.json")

        assertEquals(listOf("content://backup/destination.json"), exportRepository.exportedUris)
        assertEquals(BackupExportUiStatus.Success, viewModel.uiState.value.backupExportStatus)
        assertEquals("Backup exported", viewModel.uiState.value.backupExportSuccessMessage)
    }

    @Test
    fun `export failure is shown as an error and not success`() = runTest {
        exportRepository.nextOutcome = BackupExportOutcome.Failed(BackupExportFailure.WriteFailed)

        viewModel.exportBackup("content://backup/destination.json")

        assertEquals(BackupExportUiStatus.Error, viewModel.uiState.value.backupExportStatus)
        assertEquals("Could not write the backup file.", viewModel.uiState.value.backupExportErrorMessage)
        assertNull(viewModel.uiState.value.backupExportSuccessMessage)
    }

    @Test
    fun `suggested filename comes from the export repository`() {
        assertEquals("gesundme-backup-2026-12-27.json", viewModel.suggestedBackupFileName())
    }

    @Test
    fun `view model does not store a picker launcher`() {
        val fieldTypes = SettingsViewModel::class.java.declaredFields.map { it.type.name }

        assertFalse(fieldTypes.any { it.contains("ActivityResultLauncher") })
        assertFalse(fieldTypes.any { it.contains("ActivityResultRegistry") })
    }

    private class FakeBackupExportRepository : BackupExportRepository {
        val exportedUris = mutableListOf<String>()
        var nextOutcome: BackupExportOutcome = BackupExportOutcome.Success(
            suggestedFileName = "gesundme-backup-2026-12-27.json",
            entryCount = 1,
        )

        override fun suggestedFileName(): String = "gesundme-backup-2026-12-27.json"

        override suspend fun export(destinationUri: String): BackupExportOutcome {
            exportedUris += destinationUri
            return nextOutcome
        }
    }

    private object UnusedPreviewRepository : BackupPreviewRepository {
        override suspend fun preview(sourceUri: String): BackupPreviewOutcome = error("Preview is unused in export tests")
    }

    private object UnusedImportRepository : BackupImportRepository {
        override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome =
            error("Import is unused in export tests")

        override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome =
            error("Settings retry is unused in export tests")
    }

    private object UnusedCsvPreviewRepository : CsvPreviewRepository {
        override suspend fun preview(
            sourceUri: String,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvFilePreviewOutcome = error("CSV preview is unused in export tests")
    }

    private object UnusedCsvImportRepository : CsvImportRepository {
        override suspend fun importCsv(
            sourceUri: String,
            mode: ImportMode,
            delimiter: CsvDelimiter?,
            columnSelection: CsvColumnSelection,
            valueSelection: CsvValueParseSelection,
            validOnly: Boolean,
        ): CsvImportOutcome = error("CSV import is unused in export tests")
    }
}
