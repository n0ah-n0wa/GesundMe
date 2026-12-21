package com.n0wa.gesundme.presentation.util

import android.app.AlarmManager
import android.app.PendingIntent

/**
 * Thin wrapper around inexact [AlarmManager.setWindow] scheduling.
 *
 * Production code must not call exact-alarm APIs through this type.
 */
interface AlarmWindowScheduler {
    fun setWindow(
        type: Int,
        windowStartMillis: Long,
        windowLengthMillis: Long,
        operation: PendingIntent
    )

    fun cancel(operation: PendingIntent)
}

class AndroidAlarmWindowScheduler(
    private val alarmManager: AlarmManager
) : AlarmWindowScheduler {
    override fun setWindow(
        type: Int,
        windowStartMillis: Long,
        windowLengthMillis: Long,
        operation: PendingIntent
    ) {
        alarmManager.setWindow(type, windowStartMillis, windowLengthMillis, operation)
    }

    override fun cancel(operation: PendingIntent) {
        alarmManager.cancel(operation)
    }
}
