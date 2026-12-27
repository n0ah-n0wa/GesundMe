package com.n0wa.gesundme.feature.settings

import androidx.lifecycle.ViewModelStore
import com.n0wa.gesundme.domain.backup.BackupExportOutcome
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvImportOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParseSelection
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.WeightUnit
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var settingsRepository: FakeSettingsRepository
    private lateinit var reminderGateway: FakeReminderGateway
    private lateinit var viewModel: SettingsViewModel
    private val viewModelStore = ViewModelStore()

    @Before
    fun setup() {
        settingsRepository = FakeSettingsRepository(
            TestData.userSettings(
                heightCm = 170,
                reminderEnabled = true,
                reminderHour = 21,
                reminderMinute = 45,
                privacyEnabled = true,
            ),
        )
        reminderGateway = FakeReminderGateway()
        viewModel = createViewModel()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `switching to imperial and back without height edits preserves canonical height`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        assertEquals(MeasurementSystem.IMPERIAL, viewModel.uiState.value.measurementSystem)
        assertEquals(170, viewModel.uiState.value.heightCm)
        assertTrue(viewModel.uiState.value.heightFeetInput.isNotBlank())
        assertTrue(viewModel.uiState.value.heightInchesInput.isNotBlank())

        viewModel.saveSettings()
        assertEquals(170, settingsRepository.snapshot().heightCm)
        assertEquals(MeasurementSystem.IMPERIAL, settingsRepository.snapshot().measurementSystem)

        viewModel.updateMeasurementSystem(MeasurementSystem.METRIC)
        viewModel.saveSettings()
        val stored = settingsRepository.snapshot()
        assertEquals(170, stored.heightCm)
        assertEquals(MeasurementSystem.METRIC, stored.measurementSystem)
        assertEquals(WeightUnit.KG, stored.weightUnit)
    }

    @Test
    fun `saving changed metric height persists centimetres`() = runTest {
        viewModel.updateHeightInput("182")
        viewModel.saveSettings()

        assertEquals(182, settingsRepository.snapshot().heightCm)
        assertEquals("Settings successfully saved", viewModel.uiState.value.successMessage)
    }

    @Test
    fun `saving changed imperial height converts feet and inches to centimetres`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        viewModel.updateHeightFeetInput("5")
        viewModel.updateHeightInchesInput("10")
        viewModel.saveSettings()

        val stored = settingsRepository.snapshot()
        assertEquals(178, stored.heightCm)
        assertEquals(MeasurementSystem.IMPERIAL, stored.measurementSystem)
        assertEquals(WeightUnit.LBS, stored.weightUnit)
    }

    @Test
    fun `invalid inches block save and keep stored height`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        viewModel.updateHeightInchesInput("nope")
        viewModel.saveSettings()

        assertEquals(170, settingsRepository.snapshot().heightCm)
        assertEquals(HeightSettingsForm.IMPERIAL_INVALID_ERROR, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isSaveEnabled)
    }

    @Test
    fun `boundary metric heights 1 and 300 can be saved`() = runTest {
        viewModel.updateHeightInput("1")
        viewModel.saveSettings()
        assertEquals(1, settingsRepository.snapshot().heightCm)

        viewModel.updateHeightInput("300")
        viewModel.saveSettings()
        assertEquals(300, settingsRepository.snapshot().heightCm)
    }

    @Test
    fun `out of range metric height is rejected`() = runTest {
        viewModel.updateHeightInput("301")
        viewModel.saveSettings()

        assertEquals(170, settingsRepository.snapshot().heightCm)
        assertEquals(HeightSettingsForm.METRIC_SAVE_ERROR, viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `saving measurement system keeps reminder and privacy values`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        viewModel.saveSettings()

        val stored = settingsRepository.snapshot()
        assertTrue(stored.reminderEnabled)
        assertEquals(21, stored.reminderHour)
        assertEquals(45, stored.reminderMinute)
        assertTrue(stored.privacyEnabled)
        assertEquals(170, stored.heightCm)
    }

    @Test
    fun `reloading settings after save restores imperial system and canonical height`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        viewModel.updateHeightFeetInput("5")
        viewModel.updateHeightInchesInput("10")
        viewModel.saveSettings()

        viewModelStore.clear()
        viewModel = createViewModel()

        val state = viewModel.uiState.value
        assertEquals(MeasurementSystem.IMPERIAL, state.measurementSystem)
        assertEquals(178, state.heightCm)
        assertEquals("5", state.heightFeetInput)
        assertTrue(state.reminderEnabled)
        assertTrue(state.privacyEnabled)
    }

    @Test
    fun `enabling reminders and saving schedules the configured local time`() = runTest {
        settingsRepository.updateSettings(
            TestData.userSettings(reminderEnabled = false, reminderHour = 8, reminderMinute = 15),
        )
        viewModelStore.clear()
        viewModel = createViewModel()

        viewModel.updateReminderEnabled(true)
        viewModel.updateReminderTime(8, 15)
        viewModel.saveSettings()

        assertTrue(settingsRepository.snapshot().reminderEnabled)
        assertEquals(8, reminderGateway.scheduledHour)
        assertEquals(15, reminderGateway.scheduledMinute)
        assertEquals(1, reminderGateway.scheduleCalls)
    }

    @Test
    fun `disabling reminders and saving cancels the pending alarm`() = runTest {
        viewModel.updateReminderEnabled(false)
        viewModel.saveSettings()

        assertFalse(settingsRepository.snapshot().reminderEnabled)
        assertEquals(1, reminderGateway.cancelCalls)
        assertEquals(0, reminderGateway.scheduleCalls)
    }

    @Test
    fun `changing reminder time replaces the scheduled alarm`() = runTest {
        viewModel.updateReminderTime(7, 5)
        viewModel.saveSettings()

        assertEquals(7, settingsRepository.snapshot().reminderHour)
        assertEquals(5, settingsRepository.snapshot().reminderMinute)
        assertEquals(7, reminderGateway.scheduledHour)
        assertEquals(5, reminderGateway.scheduledMinute)
        assertEquals(1, reminderGateway.scheduleCalls)
    }

    @Test
    fun `saving unrelated settings does not reschedule or cancel reminders`() = runTest {
        viewModel.updateHeightInput("182")
        viewModel.saveSettings()

        assertEquals(182, settingsRepository.snapshot().heightCm)
        assertTrue(settingsRepository.snapshot().reminderEnabled)
        assertEquals(0, reminderGateway.scheduleCalls)
        assertEquals(0, reminderGateway.cancelCalls)
    }

    @Test
    fun `revoked notification permission keeps the preference and reports reminders unavailable`() = runTest {
        reminderGateway.permissionGranted = false
        viewModel.refreshReminderAvailability()

        val state = viewModel.uiState.value
        assertTrue(state.reminderEnabled)
        assertTrue(state.remindersUnavailable)
        assertEquals(SettingsViewModel.REMINDERS_UNAVAILABLE_MESSAGE, state.reminderStatusMessage)
        assertEquals(0, reminderGateway.scheduleCalls)
    }

    @Test
    fun `denied permission does not persist reminders as actively enabled`() = runTest {
        settingsRepository.updateSettings(TestData.userSettings(reminderEnabled = false))
        reminderGateway.permissionGranted = false
        viewModelStore.clear()
        viewModel = createViewModel()

        viewModel.updateReminderEnabled(true)
        viewModel.saveSettings()

        assertFalse(settingsRepository.snapshot().reminderEnabled)
        assertEquals(0, reminderGateway.scheduleCalls)
        assertEquals(SettingsViewModel.REMINDERS_UNAVAILABLE_MESSAGE, viewModel.uiState.value.errorMessage)
    }

    private fun createViewModel(): SettingsViewModel {
        val viewModel = SettingsViewModel(
            getUserSettings = GetUserSettingsUseCase(settingsRepository),
            updateUserSettings = UpdateUserSettingsUseCase(settingsRepository),
            reminderGateway = reminderGateway,
            backupExportRepository = UnusedBackupExportRepository,
            backupPreviewRepository = UnusedBackupPreviewRepository,
            backupImportRepository = UnusedBackupImportRepository,
            csvPreviewRepository = UnusedCsvPreviewRepository,
            csvImportRepository = UnusedCsvImportRepository,
        )
        viewModelStore.put(viewModel.hashCode().toString(), viewModel)
        return viewModel
    }
}

private object UnusedBackupExportRepository : BackupExportRepository {
    override fun suggestedFileName(): String = "gesundme-backup-2026-06-15.json"

    override suspend fun export(destinationUri: String): BackupExportOutcome =
        BackupExportOutcome.Success(suggestedFileName = suggestedFileName(), entryCount = 0)
}

private object UnusedBackupPreviewRepository : BackupPreviewRepository {
    override suspend fun preview(sourceUri: String): BackupPreviewOutcome = error("Preview is unused in settings form tests")
}

private object UnusedBackupImportRepository : BackupImportRepository {
    override suspend fun importBackup(sourceUri: String, mode: ImportMode, restoreSettings: Boolean): BackupImportOutcome =
        error("Import is unused in settings form tests")

    override suspend fun retrySettingsRestore(sourceUri: String): BackupImportOutcome =
        error("Settings retry is unused in settings form tests")
}

private object UnusedCsvPreviewRepository : CsvPreviewRepository {
    override suspend fun preview(
        sourceUri: String,
        delimiter: CsvDelimiter?,
        columnSelection: CsvColumnSelection,
        valueSelection: CsvValueParseSelection,
        validOnly: Boolean,
    ): CsvFilePreviewOutcome = error("CSV preview is unused in settings form tests")
}

private object UnusedCsvImportRepository : CsvImportRepository {
    override suspend fun importCsv(
        sourceUri: String,
        mode: ImportMode,
        delimiter: CsvDelimiter?,
        columnSelection: CsvColumnSelection,
        valueSelection: CsvValueParseSelection,
        validOnly: Boolean,
    ): CsvImportOutcome = error("CSV import is unused in settings form tests")
}
