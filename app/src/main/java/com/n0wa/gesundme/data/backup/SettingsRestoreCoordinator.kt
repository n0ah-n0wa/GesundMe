package com.n0wa.gesundme.data.backup

import com.n0wa.gesundme.core.notification.ReminderGateway
import com.n0wa.gesundme.domain.measurement.MeasurementConversions
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Restores portable backup settings through the existing settings repository.
 *
 * `privacyEnabled` always stays on the current device. Last-notified reminder
 * state is not read or written. Permission is never requested here.
 *
 * Reminder restore follows the current Settings save policy:
 * - enabled plus permission: persist enabled and schedule
 * - enabled, no permission, and reminders were previously off: persist disabled,
 *   cancel, and report the Settings unavailable message
 * - enabled, no permission, and reminders were already on: keep the preference,
 *   cancel, and report that nothing was scheduled
 * - disabled: persist disabled and cancel
 *
 * Room and DataStore are not one transaction. A failed settings write returns
 * [SettingsRestoreResult.Failed] so a caller can report committed measurements
 * and retry settings without repeating a destructive import.
 */
class SettingsRestoreCoordinator @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val reminderGateway: ReminderGateway,
) {
    suspend fun restore(imported: BackupSettingsDto, measurementsCommitted: Boolean = false): SettingsRestoreResult {
        val current = try {
            settingsRepository.getSettings().first()
        } catch (error: Exception) {
            return SettingsRestoreResult.Failed(
                measurementsCommitted = measurementsCommitted,
                settingsRestoreFailed = true,
                message = error.message ?: "Failed to read current settings",
            )
        }
        val merged = merge(current, imported) ?: return SettingsRestoreResult.Failed(
            measurementsCommitted = measurementsCommitted,
            settingsRestoreFailed = true,
            message = "Imported settings are invalid",
        )
        return try {
            settingsRepository.updateSettings(merged.settings)
            reconcileReminders(merged)
        } catch (error: Exception) {
            SettingsRestoreResult.Failed(
                measurementsCommitted = measurementsCommitted,
                settingsRestoreFailed = true,
                message = error.message ?: "Failed to restore settings",
            )
        }
    }

    private fun merge(current: UserSettings, imported: BackupSettingsDto): MergedSettings? {
        val system = imported.measurementSystem.toMeasurementSystemOrNull() ?: return null
        if (imported.heightCm !in MeasurementConversions.MIN_HEIGHT_CM..MeasurementConversions.MAX_HEIGHT_CM) {
            return null
        }
        if (imported.reminderHour !in 0..23 || imported.reminderMinute !in 0..59) {
            return null
        }
        val permissionGranted = reminderGateway.hasNotificationPermission()
        val enablingWithoutPermission =
            imported.reminderEnabled && !permissionGranted && !current.reminderEnabled
        return MergedSettings(
            settings = current.copy(
                weightUnit = system.toWeightUnit(),
                heightCm = imported.heightCm,
                reminderEnabled = if (enablingWithoutPermission) false else imported.reminderEnabled,
                reminderHour = imported.reminderHour,
                reminderMinute = imported.reminderMinute,
                privacyEnabled = current.privacyEnabled,
                measurementSystem = system,
            ),
            enablingWithoutPermission = enablingWithoutPermission,
        )
    }

    private fun reconcileReminders(merged: MergedSettings): SettingsRestoreResult.Restored {
        val settings = merged.settings
        val permissionGranted = reminderGateway.hasNotificationPermission()
        val remindersUnavailable = merged.enablingWithoutPermission || (settings.reminderEnabled && !permissionGranted)
        var reminderScheduled = false
        if (settings.reminderEnabled && permissionGranted) {
            reminderScheduled = try {
                reminderGateway.scheduleDailyReminder(settings.reminderHour, settings.reminderMinute)
                true
            } catch (_: Exception) {
                false
            }
        } else {
            reminderGateway.cancelReminder()
        }
        return SettingsRestoreResult.Restored(
            settings = settings,
            reminderScheduled = reminderScheduled,
            remindersUnavailable = remindersUnavailable,
            message = if (remindersUnavailable) REMINDERS_UNAVAILABLE_MESSAGE else null,
        )
    }

    private data class MergedSettings(val settings: UserSettings, val enablingWithoutPermission: Boolean)

    private fun String.toMeasurementSystemOrNull(): MeasurementSystem? = when (this) {
        "METRIC" -> MeasurementSystem.METRIC
        "IMPERIAL" -> MeasurementSystem.IMPERIAL
        else -> null
    }

    companion object {
        const val REMINDERS_UNAVAILABLE_MESSAGE =
            "Reminders are unavailable until notification permission is granted. Enable notifications for GesundMe in system settings."
    }
}

sealed class SettingsRestoreResult {
    data class Restored(
        val settings: UserSettings,
        val reminderScheduled: Boolean,
        val remindersUnavailable: Boolean,
        val message: String?,
    ) : SettingsRestoreResult()

    data class Failed(val measurementsCommitted: Boolean, val settingsRestoreFailed: Boolean, val message: String) : SettingsRestoreResult()
}
