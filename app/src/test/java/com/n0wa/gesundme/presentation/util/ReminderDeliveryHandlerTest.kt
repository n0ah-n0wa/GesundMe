package com.n0wa.gesundme.presentation.util

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FakeWeightRepository
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderDeliveryHandlerTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 6, 15)

    private lateinit var settingsRepository: FakeSettingsRepository
    private lateinit var weightRepository: FakeWeightRepository
    private lateinit var notifier: FakeReminderNotifier
    private lateinit var availability: FakeNotificationAvailability
    private lateinit var lastNotifiedStore: InMemoryLastNotifiedLocalDateStore
    private lateinit var scheduler: FakeDailyReminderScheduler
    private lateinit var clock: MutableFixedClock
    private lateinit var handler: ReminderDeliveryHandler

    @Before
    fun setUp() {
        settingsRepository = FakeSettingsRepository(enabledSettings())
        weightRepository = FakeWeightRepository()
        notifier = FakeReminderNotifier()
        availability = FakeNotificationAvailability(available = true)
        lastNotifiedStore = InMemoryLastNotifiedLocalDateStore()
        scheduler = FakeDailyReminderScheduler()
        clock = MutableFixedClock(
            instant = localInstant(LocalDateTime.of(2026, 6, 15, 9, 0)),
            zoneId = berlin
        )
        handler = ReminderDeliveryHandler(
            settingsRepository = settingsRepository,
            weightRepository = weightRepository,
            clock = clock,
            notificationAvailability = availability,
            notifier = notifier,
            lastNotifiedStore = lastNotifiedStore,
            scheduler = scheduler
        )
    }

    @Test
    fun `disabled reminder does not notify or schedule the next occurrence`() = runTest {
        settingsRepository.updateSettings(enabledSettings().copy(reminderEnabled = false))

        handler.deliver()

        assertEquals(0, notifier.showCalls)
        assertTrue(scheduler.scheduledHours.isEmpty())
    }

    @Test
    fun `denied notification permission skips the alert and still schedules tomorrow`() = runTest {
        availability.available = false

        handler.deliver()

        assertEquals(0, notifier.showCalls)
        assertEquals(listOf(9 to 0), scheduler.scheduledHours)
    }

    @Test
    fun `existing measurement for the current local day suppresses the reminder`() = runTest {
        weightRepository.add(
            TestData.weightEntry(
                timestamp = localInstant(LocalDateTime.of(2026, 6, 15, 7, 30)).toEpochMilli()
            )
        )

        handler.deliver()

        assertEquals(0, notifier.showCalls)
        assertEquals(listOf(9 to 0), scheduler.scheduledHours)
        assertEquals(null, lastNotifiedStore.lastNotified())
    }

    @Test
    fun `missing measurement shows one reminder and records the local date`() = runTest {
        handler.deliver()

        assertEquals(1, notifier.showCalls)
        assertEquals(today, lastNotifiedStore.lastNotified())
        assertEquals(listOf(9 to 0), scheduler.scheduledHours)
    }

    @Test
    fun `duplicate delivery on the same local date does not alert again`() = runTest {
        handler.deliver()
        handler.deliver()

        assertEquals(1, notifier.showCalls)
        assertEquals(2, scheduler.scheduledHours.size)
    }

    @Test
    fun `date rollover allows a reminder on the next local day`() = runTest {
        handler.deliver()
        clock.instant = localInstant(LocalDateTime.of(2026, 6, 16, 9, 0))

        handler.deliver()

        assertEquals(2, notifier.showCalls)
        assertEquals(LocalDate.of(2026, 6, 16), lastNotifiedStore.lastNotified())
    }

    @Test
    fun `suppressed reminder still schedules the next local occurrence`() = runTest {
        weightRepository.add(
            TestData.weightEntry(
                timestamp = localInstant(LocalDateTime.of(2026, 6, 15, 8, 0)).toEpochMilli()
            )
        )

        handler.deliver()

        assertEquals(0, notifier.showCalls)
        assertEquals(listOf(9 to 0), scheduler.scheduledHours)
        assertFalse(notifier.showCalls > 0)
    }

    @Test
    fun `measurement added after scheduling still suppresses delivery`() = runTest {
        handler.deliver()
        assertEquals(1, notifier.showCalls)

        lastNotifiedStore.clear()
        notifier.showCalls = 0
        scheduler.scheduledHours.clear()
        weightRepository.add(
            TestData.weightEntry(
                id = 2L,
                timestamp = localInstant(LocalDateTime.of(2026, 6, 15, 8, 45)).toEpochMilli()
            )
        )

        handler.deliver()

        assertEquals(0, notifier.showCalls)
        assertEquals(listOf(9 to 0), scheduler.scheduledHours)
    }

    private fun enabledSettings(): UserSettings {
        return UserSettings(
            weightUnit = WeightUnit.KG,
            heightCm = 170,
            reminderEnabled = true,
            reminderHour = 9,
            reminderMinute = 0
        )
    }

    private fun localInstant(dateTime: LocalDateTime) = dateTime.atZone(berlin).toInstant()

    private class MutableFixedClock(
        var instant: java.time.Instant,
        private val zoneId: ZoneId
    ) : com.n0wa.gesundme.domain.time.ClockProvider {
        override fun instant() = instant
        override fun zoneId() = zoneId
    }

    private class FakeReminderNotifier : ReminderNotifier {
        var showCalls: Int = 0
        override fun showReminder() {
            showCalls += 1
        }
    }

    private class FakeNotificationAvailability(
        var available: Boolean
    ) : NotificationAvailability {
        override fun canShowReminder(): Boolean = available
    }

    private class FakeDailyReminderScheduler : DailyReminderScheduler {
        val scheduledHours = mutableListOf<Pair<Int, Int>>()
        override fun scheduleDailyReminder(hour: Int, minute: Int) {
            scheduledHours += hour to minute
        }
    }
}
