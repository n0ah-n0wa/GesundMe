package com.n0wa.gesundme

import android.app.Application
import com.n0wa.gesundme.presentation.util.NotificationHelper
import com.n0wa.gesundme.presentation.util.ReminderReconciler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class GesundMeApplication : Application() {

    @Inject
    lateinit var reminderReconciler: ReminderReconciler

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
        CoroutineScope(Dispatchers.IO).launch {
            reminderReconciler.reconcile()
        }
    }
}
