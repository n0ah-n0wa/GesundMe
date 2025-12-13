package com.n0wa.gesundme

import android.app.Application
import com.n0wa.gesundme.presentation.util.NotificationHelper
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class GesundMeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
    }
}

