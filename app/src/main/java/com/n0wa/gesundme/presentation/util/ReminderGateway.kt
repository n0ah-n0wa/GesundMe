package com.n0wa.gesundme.presentation.util

import android.content.Context

interface ReminderGateway {
    fun hasNotificationPermission(): Boolean
    fun scheduleDailyReminder(hour: Int, minute: Int)
    fun cancelReminder()
}

class AndroidReminderGateway(
    private val context: Context,
    private val reminderScheduler: ReminderScheduler
) : ReminderGateway {
    override fun hasNotificationPermission(): Boolean {
        return PermissionHelper.hasNotificationPermission(context)
    }

    override fun scheduleDailyReminder(hour: Int, minute: Int) {
        reminderScheduler.scheduleDailyReminder(hour, minute)
    }

    override fun cancelReminder() {
        reminderScheduler.cancelReminder()
    }
}
