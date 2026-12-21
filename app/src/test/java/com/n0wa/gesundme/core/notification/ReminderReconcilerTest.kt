package com.n0wa.gesundme.core.notification

import com.n0wa.gesundme.testing.FakeReminderGateway
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ReminderReconcilerTest {

    private lateinit var settingsRepository: FakeSettingsRepository
    private lateinit var reminderGateway: FakeReminderGateway
    private lateinit var reconciler: ReminderReconciler

    @Before
    fun setUp() {
        settingsRepository = FakeSettingsRepository(
            TestData.userSettings(
                reminderEnabled = true,
                reminderHour = 21,
                reminderMinute = 45,
            ),
        )
        reminderGateway = FakeReminderGateway()
        reconciler = ReminderReconciler(settingsRepository, reminderGateway)
    }

    @Test
    fun `enabled reminders reschedule from persisted settings after boot or timezone change`() = runTest {
        reconciler.reconcile()

        assertEquals(21, reminderGateway.scheduledHour)
        assertEquals(45, reminderGateway.scheduledMinute)
        assertEquals(1, reminderGateway.scheduleCalls)
        assertEquals(0, reminderGateway.cancelCalls)
    }

    @Test
    fun `disabled reminders do not schedule on system events`() = runTest {
        settingsRepository.updateSettings(
            TestData.userSettings(reminderEnabled = false, reminderHour = 21, reminderMinute = 45),
        )

        reconciler.reconcile()

        assertNull(reminderGateway.scheduledHour)
        assertEquals(0, reminderGateway.scheduleCalls)
        assertEquals(1, reminderGateway.cancelCalls)
    }

    @Test
    fun `repeated app-start reconciliation reuses the same schedule without extra identities`() = runTest {
        reconciler.reconcile()
        reconciler.reconcile()

        assertEquals(2, reminderGateway.scheduleCalls)
        assertEquals(21, reminderGateway.scheduledHour)
        assertEquals(45, reminderGateway.scheduledMinute)
        assertEquals(0, reminderGateway.cancelCalls)
    }
}
