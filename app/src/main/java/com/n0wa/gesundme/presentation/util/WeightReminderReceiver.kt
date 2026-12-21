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
 * Handles the daily weight-reminder alarm.
 *
 * Work stays in-process and brief: re-read settings, check today's local
 * measurements, optionally notify, then schedule the next local occurrence.
 * The receiver does not launch UI.
 */
@AndroidEntryPoint
class WeightReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var deliveryHandler: ReminderDeliveryHandler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                deliveryHandler.deliver()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
