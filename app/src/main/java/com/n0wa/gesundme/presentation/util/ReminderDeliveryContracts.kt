package com.n0wa.gesundme.presentation.util

import java.time.LocalDate

interface ReminderNotifier {
    fun showReminder()
}

interface NotificationAvailability {
    fun canShowReminder(): Boolean
}

interface DailyReminderScheduler {
    fun scheduleDailyReminder(hour: Int, minute: Int)
}

interface LastNotifiedLocalDateStore {
    suspend fun lastNotified(): LocalDate?
    suspend fun markNotified(date: LocalDate)
}
