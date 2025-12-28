package com.n0wa.gesundme.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_settings")

class UserPreferencesDataStore(private val context: Context) {
    companion object {
        private val WEIGHT_UNIT_KEY = stringPreferencesKey("weight_unit")
        private val HEIGHT_CM_KEY = intPreferencesKey("height_cm")
        private val REMINDER_ENABLED_KEY = booleanPreferencesKey("reminder_enabled")
        private val REMINDER_HOUR_KEY = intPreferencesKey("reminder_hour")
        private val REMINDER_MINUTE_KEY = intPreferencesKey("reminder_minute")
        private val PRIVACY_ENABLED_KEY = booleanPreferencesKey("privacy_enabled")
        
        private const val DEFAULT_WEIGHT_UNIT = "KG"
        private const val DEFAULT_HEIGHT_CM = 170
        private const val DEFAULT_REMINDER_ENABLED = false
        private const val DEFAULT_REMINDER_HOUR = 9
        private const val DEFAULT_REMINDER_MINUTE = 0
        private const val DEFAULT_PRIVACY_ENABLED = false
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { preferences ->
        val weightUnitString = preferences[WEIGHT_UNIT_KEY] ?: DEFAULT_WEIGHT_UNIT
        val weightUnit = try {
            WeightUnit.valueOf(weightUnitString)
        } catch (e: IllegalArgumentException) {
            WeightUnit.KG
        }
        
        val heightCm = preferences[HEIGHT_CM_KEY] ?: DEFAULT_HEIGHT_CM
        val reminderEnabled = preferences[REMINDER_ENABLED_KEY] ?: DEFAULT_REMINDER_ENABLED
        val reminderHour = preferences[REMINDER_HOUR_KEY] ?: DEFAULT_REMINDER_HOUR
        val reminderMinute = preferences[REMINDER_MINUTE_KEY] ?: DEFAULT_REMINDER_MINUTE
        val privacyEnabled = preferences[PRIVACY_ENABLED_KEY] ?: DEFAULT_PRIVACY_ENABLED
        
        UserSettings(
            weightUnit = weightUnit,
            heightCm = heightCm,
            reminderEnabled = reminderEnabled,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            privacyEnabled = privacyEnabled
        )
    }

    suspend fun updateSettings(settings: UserSettings) {
        context.dataStore.edit { preferences ->
            preferences[WEIGHT_UNIT_KEY] = settings.weightUnit.name
            preferences[HEIGHT_CM_KEY] = settings.heightCm
            preferences[REMINDER_ENABLED_KEY] = settings.reminderEnabled
            preferences[REMINDER_HOUR_KEY] = settings.reminderHour
            preferences[REMINDER_MINUTE_KEY] = settings.reminderMinute
            preferences[PRIVACY_ENABLED_KEY] = settings.privacyEnabled
        }
    }
}

