package com.n0wa.gesundme.presentation.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Restores the next reminder after reboot, clock/timezone/date changes and
 * app updates. Disabled reminders are left unscheduled.
 */
@AndroidEntryPoint
class ReminderRescheduleReceiver : BroadcastReceiver() {

    @Inject
    lateinit var reminderReconciler: ReminderReconciler

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                reminderReconciler.reconcile()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
