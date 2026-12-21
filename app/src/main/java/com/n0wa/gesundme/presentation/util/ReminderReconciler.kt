package com.n0wa.gesundme.presentation.util

import com.n0wa.gesundme.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first

/**
 * Rebuilds the next reminder alarm from persisted settings.
 *
 * Repeated calls reuse the same PendingIntent identity, so launch, resume,
 * boot and timezone events replace the existing alarm instead of stacking
 * duplicates. Disabled reminders cancel any pending alarm.
 */
class ReminderReconciler(
    private val settingsRepository: SettingsRepository,
    private val reminderGateway: ReminderGateway
) {
    suspend fun reconcile() {
        val settings = settingsRepository.getSettings().first()
        if (!settings.reminderEnabled) {
            reminderGateway.cancelReminder()
            return
        }
        if (!reminderGateway.hasNotificationPermission()) {
            reminderGateway.cancelReminder()
            return
        }
        reminderGateway.scheduleDailyReminder(settings.reminderHour, settings.reminderMinute)
    }
}
