package com.n0wa.gesundme.presentation.util

import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

class AndroidReminderNotifier(
    private val context: Context
) : ReminderNotifier {
    override fun showReminder() {
        NotificationHelper.showNotification(context)
    }
}

class AndroidNotificationAvailability(
    private val context: Context
) : NotificationAvailability {
    override fun canShowReminder(): Boolean {
        if (!PermissionHelper.hasNotificationPermission(context)) {
            return false
        }
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return notificationManager.areNotificationsEnabled()
    }
}

class SharedPreferencesLastNotifiedLocalDateStore(
    context: Context
) : LastNotifiedLocalDateStore {
    private val preferences: SharedPreferences = context.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    override suspend fun lastNotified(): LocalDate? {
        val stored = preferences.getString(KEY_LAST_NOTIFIED_LOCAL_DATE, null) ?: return null
        return runCatching { LocalDate.parse(stored) }.getOrNull()
    }

    override suspend fun markNotified(date: LocalDate) {
        preferences.edit()
            .putString(KEY_LAST_NOTIFIED_LOCAL_DATE, date.toString())
            .commit()
    }

    companion object {
        const val PREFERENCES_NAME = "weight_reminder_delivery"
        const val KEY_LAST_NOTIFIED_LOCAL_DATE = "last_notified_local_date"
    }
}
