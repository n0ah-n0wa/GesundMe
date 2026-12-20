package com.n0wa.gesundme.data.datastore

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings

/**
 * Deterministic Preferences mapping for settings.
 *
 * Read order:
 * 1. Use `measurement_system` when it is METRIC or IMPERIAL.
 * 2. Otherwise infer from legacy `weight_unit`: LBS -> IMPERIAL; KG, missing or invalid -> METRIC.
 *
 * Writes persist `measurement_system` and keep mirroring the legacy `weight_unit` key.
 * The legacy key is retained until the migration is proven. Mirroring preserves a
 * documented downgrade path for older app builds that still read only `weight_unit`.
 *
 * This mapper never converts or rounds `height_cm`.
 */
object UserPreferencesMapper {
    val MEASUREMENT_SYSTEM_KEY = stringPreferencesKey("measurement_system")
    val WEIGHT_UNIT_KEY = stringPreferencesKey("weight_unit")
    val HEIGHT_CM_KEY = intPreferencesKey("height_cm")
    val REMINDER_ENABLED_KEY = booleanPreferencesKey("reminder_enabled")
    val REMINDER_HOUR_KEY = intPreferencesKey("reminder_hour")
    val REMINDER_MINUTE_KEY = intPreferencesKey("reminder_minute")
    val PRIVACY_ENABLED_KEY = booleanPreferencesKey("privacy_enabled")

    const val DEFAULT_HEIGHT_CM = 170
    const val DEFAULT_REMINDER_ENABLED = false
    const val DEFAULT_REMINDER_HOUR = 9
    const val DEFAULT_REMINDER_MINUTE = 0
    const val DEFAULT_PRIVACY_ENABLED = false

    fun read(preferences: Preferences): UserSettings {
        val measurementSystem = resolveMeasurementSystem(preferences)
        return UserSettings(
            weightUnit = measurementSystem.toWeightUnit(),
            heightCm = preferences[HEIGHT_CM_KEY] ?: DEFAULT_HEIGHT_CM,
            reminderEnabled = preferences[REMINDER_ENABLED_KEY] ?: DEFAULT_REMINDER_ENABLED,
            reminderHour = preferences[REMINDER_HOUR_KEY] ?: DEFAULT_REMINDER_HOUR,
            reminderMinute = preferences[REMINDER_MINUTE_KEY] ?: DEFAULT_REMINDER_MINUTE,
            privacyEnabled = preferences[PRIVACY_ENABLED_KEY] ?: DEFAULT_PRIVACY_ENABLED,
            measurementSystem = measurementSystem
        )
    }

    fun write(preferences: MutablePreferences, settings: UserSettings) {
        val measurementSystem = settings.measurementSystem
        preferences[MEASUREMENT_SYSTEM_KEY] = measurementSystem.name
        preferences[WEIGHT_UNIT_KEY] = measurementSystem.toWeightUnit().name
        preferences[HEIGHT_CM_KEY] = settings.heightCm
        preferences[REMINDER_ENABLED_KEY] = settings.reminderEnabled
        preferences[REMINDER_HOUR_KEY] = settings.reminderHour
        preferences[REMINDER_MINUTE_KEY] = settings.reminderMinute
        preferences[PRIVACY_ENABLED_KEY] = settings.privacyEnabled
    }

    fun resolveMeasurementSystem(preferences: Preferences): MeasurementSystem {
        parseMeasurementSystem(preferences[MEASUREMENT_SYSTEM_KEY])?.let { return it }
        return inferFromLegacyWeightUnit(preferences[WEIGHT_UNIT_KEY])
    }

    private fun parseMeasurementSystem(raw: String?): MeasurementSystem? {
        if (raw.isNullOrBlank()) return null
        return try {
            MeasurementSystem.valueOf(raw)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun inferFromLegacyWeightUnit(raw: String?): MeasurementSystem {
        return if (raw == "LBS") {
            MeasurementSystem.IMPERIAL
        } else {
            MeasurementSystem.METRIC
        }
    }
}
