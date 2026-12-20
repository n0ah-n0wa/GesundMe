package com.n0wa.gesundme.presentation.util

import android.content.Context

interface ReminderGateway {
    fun hasNotificationPermission(): Boolean
    fun scheduleDailyReminder(hour: Int, minute: Int)
    fun cancelReminder()
}

class AndroidReminderGateway(
    private val context: Context
) : ReminderGateway {
    override fun hasNotificationPermission(): Boolean {
        return PermissionHelper.hasNotificationPermission(context)
    }

    override fun scheduleDailyReminder(hour: Int, minute: Int) {
        ReminderScheduler.scheduleDailyReminder(context, hour, minute)
    }

    override fun cancelReminder() {
        ReminderScheduler.cancelReminder(context)
    }
}
