package com.n0wa.gesundme.app

import android.app.Application
import com.n0wa.gesundme.core.notification.NotificationHelper
import com.n0wa.gesundme.core.notification.ReminderReconciler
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
