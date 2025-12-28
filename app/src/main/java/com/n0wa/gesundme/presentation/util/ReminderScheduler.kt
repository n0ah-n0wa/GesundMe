package com.n0wa.gesundme.presentation.util

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.n0wa.gesundme.data.worker.WeightReminderWorker
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val WORK_NAME = "weight_reminder_work"

    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
        val workManager = WorkManager.getInstance(context)
        
        // Cancel existing work
        workManager.cancelUniqueWork(WORK_NAME)
        
        // Get device's default timezone explicitly
        val timeZone = TimeZone.getDefault()
        
        // Get current time in device's timezone
        val now = Calendar.getInstance(timeZone)
        val nowMillis = now.timeInMillis
        
        // Calculate target time for today in the same timezone
        val targetCalendar = Calendar.getInstance(timeZone).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        var targetMillis = targetCalendar.timeInMillis
        
        // If the target time has already passed today, schedule for tomorrow
        if (targetMillis <= nowMillis) {
            targetCalendar.add(Calendar.DAY_OF_MONTH, 1)
            targetMillis = targetCalendar.timeInMillis
        }
        
        // Calculate milliseconds until target time
        var initialDelayMillis = targetMillis - nowMillis
        
        // Ensure minimum delay (WorkManager requires at least 15 minutes for periodic work)
        val minDelay = 15 * 60 * 1000L // 15 minutes in milliseconds
        if (initialDelayMillis < minDelay) {
            // If target is less than 15 minutes away, schedule for tomorrow
            targetCalendar.add(Calendar.DAY_OF_MONTH, 1)
            targetMillis = targetCalendar.timeInMillis
            initialDelayMillis = targetMillis - nowMillis
        }
        
        // Create periodic work request (daily)
        val workRequest = PeriodicWorkRequestBuilder<WeightReminderWorker>(
            1, TimeUnit.DAYS
        )
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .build()
        
        // Enqueue unique work (replaces any existing work with the same name)
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.REPLACE,
            workRequest
        )
    }

    fun cancelReminder(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(WORK_NAME)
    }
}

