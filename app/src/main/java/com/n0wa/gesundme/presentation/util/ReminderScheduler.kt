package com.n0wa.gesundme.presentation.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.n0wa.gesundme.domain.time.ClockProvider
import com.n0wa.gesundme.domain.time.ReminderOccurrenceCalculator

/**
 * One-shot inexact daily reminder scheduler.
 *
 * Uses [AlarmManager.setWindow] with [AlarmManager.RTC_WAKEUP] and a 15-minute
 * requested window. Android 12+ requires inexact windows of at least 10 minutes,
 * so 15 minutes stays within the platform minimum. This class never calls
 * `setExact()`, `setExactAndAllowWhileIdle()` or `setAlarmClock()`.
 *
 * Delivery is not guaranteed within 15 minutes. Doze, Battery Saver and
 * manufacturer battery policies can delay an inexact alarm beyond the requested
 * window. The window is a request, not a hard maximum.
 */
class ReminderScheduler(
    private val context: Context,
    private val clock: ClockProvider,
    private val alarmScheduler: AlarmWindowScheduler
) : DailyReminderScheduler {
    override fun scheduleDailyReminder(hour: Int, minute: Int) {
        val nextOccurrence = ReminderOccurrenceCalculator.nextOccurrence(
            now = clock.instant(),
            zoneId = clock.zoneId(),
            hour = hour,
            minute = minute
        )
        alarmScheduler.setWindow(
            type = AlarmManager.RTC_WAKEUP,
            windowStartMillis = nextOccurrence.toEpochMilli(),
            windowLengthMillis = DELIVERY_WINDOW_MILLIS,
            operation = reminderPendingIntent(hour, minute)
        )
    }

    fun cancelReminder() {
        alarmScheduler.cancel(reminderPendingIntent(hour = 0, minute = 0))
    }

    private fun reminderPendingIntent(hour: Int, minute: Int): PendingIntent {
        val intent = Intent(context, WeightReminderReceiver::class.java).apply {
            action = ACTION
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION = "com.n0wa.gesundme.action.WEIGHT_REMINDER"
        const val REQUEST_CODE = 4102
        const val EXTRA_HOUR = "reminder_hour"
        const val EXTRA_MINUTE = "reminder_minute"
        const val DELIVERY_WINDOW_MILLIS = 15 * 60 * 1000L
        const val MIN_ALLOWED_WINDOW_MILLIS = 10 * 60 * 1000L
    }
}
