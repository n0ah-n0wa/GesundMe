package com.n0wa.gesundme.presentation.util

import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.domain.repository.WeightRepository
import com.n0wa.gesundme.domain.time.ClockProvider
import com.n0wa.gesundme.domain.time.TimeRange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Delivers one daily reminder from persisted state at alarm time.
 *
 * A measurement added after the alarm was scheduled still suppresses today's
 * notification. Duplicate broadcasts for the same local date cannot alert twice.
 * The next local occurrence is scheduled even when today's alert is skipped,
 * unless reminders are disabled.
 */
class ReminderDeliveryHandler(
    private val settingsRepository: SettingsRepository,
    private val weightRepository: WeightRepository,
    private val clock: ClockProvider,
    private val notificationAvailability: NotificationAvailability,
    private val notifier: ReminderNotifier,
    private val lastNotifiedStore: LastNotifiedLocalDateStore,
    private val scheduler: DailyReminderScheduler
) {
    private val mutex = Mutex()

    suspend fun deliver() {
        mutex.withLock {
            val settings = settingsRepository.getSettings().first()
            if (!settings.reminderEnabled) {
                return
            }

            val today = clock.instant().atZone(clock.zoneId()).toLocalDate()
            val todayRange = TimeRange.currentLocalDay(clock)
            val hasMeasurementToday = weightRepository.existsInRange(
                startInclusive = todayRange.startInclusiveEpochMillis,
                endExclusive = todayRange.endExclusiveEpochMillis
            )
            val alreadyNotifiedToday = lastNotifiedStore.lastNotified() == today

            if (!hasMeasurementToday &&
                !alreadyNotifiedToday &&
                notificationAvailability.canShowReminder()
            ) {
                notifier.showReminder()
                lastNotifiedStore.markNotified(today)
            }

            scheduler.scheduleDailyReminder(settings.reminderHour, settings.reminderMinute)
        }
    }
}
