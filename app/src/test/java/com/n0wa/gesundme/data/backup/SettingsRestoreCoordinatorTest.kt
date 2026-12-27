package com.n0wa.gesundme.data.backup

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.feature.settings.SettingsViewModel
import com.n0wa.gesundme.testing.FakeReminderGateway
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRestoreCoordinatorTest {

    @Test
    fun `restore keeps local privacy and writes only portable imported fields`() = runTest {
        val repository = FakeSettingsRepository(
            TestData.userSettings(
                heightCm = 170,
                reminderEnabled = false,
                privacyEnabled = true,
                measurementSystem = MeasurementSystem.METRIC,
            ),
        )
        val coordinator = coordinator(repository, FakeReminderGateway(permissionGranted = true))

        val result = coordinator.restore(
            imported = importedSettings(
                measurementSystem = "IMPERIAL",
                heightCm = 186,
                reminderEnabled = false,
                reminderHour = 7,
                reminderMinute = 30,
            ),
        )
        val stored = repository.snapshot()

        assertTrue(result is SettingsRestoreResult.Restored)
        assertTrue(stored.privacyEnabled)
        assertEquals(MeasurementSystem.IMPERIAL, stored.measurementSystem)
        assertEquals(186, stored.heightCm)
        assertFalse(stored.reminderEnabled)
        assertEquals(7, stored.reminderHour)
        assertEquals(30, stored.reminderMinute)
    }

    @Test
    fun `restore schedules reminders when permission is granted`() = runTest {
        val repository = FakeSettingsRepository(TestData.userSettings(reminderEnabled = false))
        val gateway = FakeReminderGateway(permissionGranted = true)
        val coordinator = coordinator(repository, gateway)

        val result = coordinator.restore(
            imported = importedSettings(reminderEnabled = true, reminderHour = 8, reminderMinute = 15),
        ) as SettingsRestoreResult.Restored

        assertTrue(repository.snapshot().reminderEnabled)
        assertTrue(result.reminderScheduled)
        assertFalse(result.remindersUnavailable)
        assertEquals(8, gateway.scheduledHour)
        assertEquals(15, gateway.scheduledMinute)
        assertEquals(1, gateway.scheduleCalls)
    }

    @Test
    fun `restore without permission does not enable a previously disabled reminder`() = runTest {
        val repository = FakeSettingsRepository(TestData.userSettings(reminderEnabled = false))
        val gateway = FakeReminderGateway(permissionGranted = false)
        val coordinator = coordinator(repository, gateway)

        val result = coordinator.restore(
            imported = importedSettings(reminderEnabled = true, reminderHour = 8, reminderMinute = 15),
        ) as SettingsRestoreResult.Restored

        assertFalse(repository.snapshot().reminderEnabled)
        assertFalse(result.reminderScheduled)
        assertTrue(result.remindersUnavailable)
        assertEquals(SettingsRestoreCoordinator.REMINDERS_UNAVAILABLE_MESSAGE, result.message)
        assertEquals(SettingsViewModel.REMINDERS_UNAVAILABLE_MESSAGE, result.message)
        assertEquals(0, gateway.scheduleCalls)
        assertEquals(1, gateway.cancelCalls)
    }

    @Test
    fun `restore without permission keeps an already enabled preference and does not claim a schedule`() = runTest {
        val repository = FakeSettingsRepository(TestData.userSettings(reminderEnabled = true, reminderHour = 21, reminderMinute = 45))
        val gateway = FakeReminderGateway(permissionGranted = false)
        val coordinator = coordinator(repository, gateway)

        val result = coordinator.restore(
            imported = importedSettings(reminderEnabled = true, reminderHour = 6, reminderMinute = 10),
        ) as SettingsRestoreResult.Restored

        assertTrue(repository.snapshot().reminderEnabled)
        assertEquals(6, repository.snapshot().reminderHour)
        assertFalse(result.reminderScheduled)
        assertTrue(result.remindersUnavailable)
        assertEquals(0, gateway.scheduleCalls)
        assertTrue(gateway.cancelCalls >= 1)
    }

    @Test
    fun `restore cancels reminders when the imported preference is disabled`() = runTest {
        val repository = FakeSettingsRepository(TestData.userSettings(reminderEnabled = true))
        val gateway = FakeReminderGateway(permissionGranted = true)
        val coordinator = coordinator(repository, gateway)

        val result = coordinator.restore(importedSettings(reminderEnabled = false)) as SettingsRestoreResult.Restored

        assertFalse(repository.snapshot().reminderEnabled)
        assertFalse(result.reminderScheduled)
        assertEquals(1, gateway.cancelCalls)
        assertEquals(0, gateway.scheduleCalls)
    }

    @Test
    fun `settings write failure after committed measurements is reported as partial success`() = runTest {
        val repository = FailingSettingsRepository(
            FakeSettingsRepository(TestData.userSettings(privacyEnabled = true, heightCm = 170)),
        )
        val coordinator = coordinator(repository, FakeReminderGateway())

        val result = coordinator.restore(
            imported = importedSettings(heightCm = 186),
            measurementsCommitted = true,
        )

        assertTrue(result is SettingsRestoreResult.Failed)
        val failed = result as SettingsRestoreResult.Failed
        assertTrue(failed.measurementsCommitted)
        assertTrue(failed.settingsRestoreFailed)
        assertEquals(170, repository.snapshot().heightCm)
        assertTrue(repository.snapshot().privacyEnabled)
    }

    @Test
    fun `settings restore can be retried without another measurement import`() = runTest {
        val delegate = FakeSettingsRepository(TestData.userSettings(heightCm = 170, privacyEnabled = true))
        val repository = FailingSettingsRepository(delegate)
        val coordinator = coordinator(repository, FakeReminderGateway())

        coordinator.restore(importedSettings(heightCm = 186), measurementsCommitted = true)
        repository.failUpdates = false
        val retry = coordinator.restore(importedSettings(heightCm = 186), measurementsCommitted = true)

        assertTrue(retry is SettingsRestoreResult.Restored)
        assertEquals(186, delegate.snapshot().heightCm)
        assertTrue(delegate.snapshot().privacyEnabled)
    }

    private fun coordinator(repository: SettingsRepository, gateway: FakeReminderGateway): SettingsRestoreCoordinator =
        SettingsRestoreCoordinator(repository, gateway)

    private fun importedSettings(
        measurementSystem: String = "METRIC",
        heightCm: Int = 180,
        reminderEnabled: Boolean = false,
        reminderHour: Int = 9,
        reminderMinute: Int = 0,
    ): BackupSettingsDto = BackupSettingsDto(
        measurementSystem = measurementSystem,
        heightCm = heightCm,
        reminderEnabled = reminderEnabled,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
    )

    private class FailingSettingsRepository(private val delegate: FakeSettingsRepository) : SettingsRepository {
        var failUpdates: Boolean = true

        override fun getSettings(): Flow<UserSettings> = delegate.getSettings()

        override suspend fun updateSettings(settings: UserSettings) {
            if (failUpdates) {
                error("forced settings write failure")
            }
            delegate.updateSettings(settings)
        }

        fun snapshot(): UserSettings = delegate.snapshot()
    }
}
