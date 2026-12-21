package com.n0wa.gesundme.testing

import com.n0wa.gesundme.presentation.util.ReminderGateway

class FakeReminderGateway(
    var permissionGranted: Boolean = true
) : ReminderGateway {
    var scheduledHour: Int? = null
        private set
    var scheduledMinute: Int? = null
        private set
    var scheduleCalls: Int = 0
        private set
    var cancelCalls: Int = 0
        private set

    override fun hasNotificationPermission(): Boolean = permissionGranted

    override fun scheduleDailyReminder(hour: Int, minute: Int) {
        scheduleCalls += 1
        scheduledHour = hour
        scheduledMinute = minute
    }

    override fun cancelReminder() {
        cancelCalls += 1
    }
}
